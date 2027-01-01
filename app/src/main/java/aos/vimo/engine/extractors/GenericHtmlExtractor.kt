// language: Kotlin, file: GenericHtmlExtractor.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.extractors

import aos.vimo.engine.core.ExtractException
import aos.vimo.engine.core.Extractor
import aos.vimo.engine.core.MediaKind
import aos.vimo.engine.core.Net
import aos.vimo.engine.core.Transport
import aos.vimo.engine.core.UrlKit
import aos.vimo.engine.core.VideoFormat
import aos.vimo.engine.core.VideoInfo
import java.net.URI

/**
 * Universal fallback. Mirrors what VidMate does when no site handler matches:
 * load the page, mine every media hint a plain HTTP client can see.
 *
 * Signals, in priority order:
 *  1. <meta property="og:video..."> / twitter:player:stream
 *  2. JSON-LD VideoObject.contentUrl / embedUrl
 *  3. <video src> / <source src> tags
 *  4. Raw URLs in inline JSON/JS ending in .mp4/.m3u8/.webm/... (escaped or not)
 * Also handles being pointed straight at a media URL (HEAD probe / content-type).
 */
class GenericHtmlExtractor : Extractor {

    override val name = "generic"

    override fun canHandle(url: String): Boolean = true

    override suspend fun extract(url: String, net: Net): VideoInfo {
        // Direct media URL?
        val head = try { net.probe(url) } catch (_: Throwable) { null }
        if (head != null && (head.mime.startsWith("video/") || head.mime.contains("mpegurl", true) || head.mime.startsWith("audio/"))) {
            val isHls = head.mime.contains("mpegurl", true) || url.contains(".m3u8", true)
            return VideoInfo(
                pageUrl = url, source = name, id = url.hashCode().toString(), title = "",
                formats = listOf(
                    VideoFormat(
                        id = "direct", url = url, mime = head.mime,
                        contentLength = head.contentLength,
                        qualityLabel = "source",
                        kind = if (isHls) MediaKind.HLS else MediaKind.DIRECT_FILE,
                        transport = if (isHls) Transport.HLS else Transport.HTTP_RANGE,
                    ),
                ),
            )
        }

        val page = net.get(url, mapOf("Accept" to "text/html,application/xhtml+xml,*/*;q=0.8"), Net.MOBILE_UA)
        val base = page.finalUrl.ifBlank { url }
        val html = page.body
        val found = LinkedHashMap<String, VideoFormat>()
        var title = ""
        var thumb = ""

        fun add(raw: String, label: String, mime: String = "") {
            val u = absolutize(base, UrlKit.unescapeJsonUrl(raw.trim()))
            if (!u.startsWith("http")) return
            if (u.contains(".jpg") || u.contains(".jpeg") || u.contains(".png") || u.contains(".webp") || u.contains(".gif") || u.contains(".css") || u.contains(".js")) return
            val isHls = u.contains(".m3u8", true) || mime.contains("mpegurl", true)
            if (!isHls && !UrlKit.isDirectMedia(u) && !mime.startsWith("video/")) return
            if (found.containsKey(u)) return
            found[u] = VideoFormat(
                id = "g${found.size}",
                url = u,
                mime = when {
                    mime.startsWith("video/") -> mime
                    isHls -> "application/vnd.apple.mpegurl"
                    u.contains(".webm", true) -> "video/webm"
                    else -> "video/mp4"
                },
                qualityLabel = label,
                kind = if (isHls) MediaKind.HLS else MediaKind.MUXED,
                transport = if (isHls) Transport.HLS else Transport.HTTP_RANGE,
            )
        }

        // 1) meta tags
        Regex("""<meta[^>]+(?:property|name)=["'](og:video(?::(?:url|secure_url))?|twitter:player:stream|og:image|twitter:image)["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(html).forEach { m ->
                val key = m.groupValues[1].lowercase(); val value = m.groupValues[2]
                if (key.contains("image")) { if (thumb.isBlank()) thumb = UrlKit.unescapeJsonUrl(value) }
                else add(value, "og:video", "video/mp4")
            }
        // reversed attribute order: content before property
        Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["'](og:video(?::(?:url|secure_url))?|og:image)["']""", RegexOption.IGNORE_CASE)
            .findAll(html).forEach { m ->
                val key = m.groupValues[2].lowercase(); val value = m.groupValues[1]
                if (key.contains("image")) { if (thumb.isBlank()) thumb = UrlKit.unescapeJsonUrl(value) } else add(value, "og:video", "video/mp4")
            }

        title = Regex("""<meta[^>]+(?:property|name)=["']og:title["'][^>]+content=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)
            ?: Regex("""<title[^>]*>(.*?)</title>""", RegexOption.DOT_MATCHES_ALL).find(html)?.groupValues?.get(1)?.trim().orEmpty()
        title = decodeEntities(title.trim())
        if (thumb.isBlank()) {
            thumb = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1).orEmpty()
        }

        // 2) JSON-LD VideoObject
        Regex(""""contentUrl"\s*:\s*"([^"]+\.(?:mp4|m3u8|webm)[^"]*)"""", RegexOption.IGNORE_CASE)
            .findAll(html).forEach { add(it.groupValues[1], "json-ld") }

        // 3) <video>/<source> src
        Regex("""<(?:video|source)[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(html).forEach { add(it.groupValues[1], "html5") }

        // 4) raw escaped URLs in scripts/JSON
        Regex("""(https?:(?:\\?/){2}[^"'\\\s<>]+?\.(?:mp4|m3u8|webm|mov|mkv)(?:\?[^"'\\\s<>]*)?)""", RegexOption.IGNORE_CASE)
            .findAll(html).forEach { add(it.groupValues[1], "page") }
        // protocol-relative / root-relative media paths
        Regex("""["']((?:\\?/){1,2}[^"'\s<>]+?\.(?:mp4|m3u8|webm)(?:\?[^"'\s<>]*)?)["']""", RegexOption.IGNORE_CASE)
            .findAll(html).forEach { add(it.groupValues[1], "page") }

        if (found.isEmpty()) throw ExtractException("No media URLs found on page ($base). Try WebViewSniffer for JS-rendered pages.")
        return VideoInfo(
            pageUrl = base, source = name, id = base.hashCode().toString(),
            title = title.ifBlank { base.substringBefore('?').substringAfterLast('/') },
            thumbnailUrl = thumb,
            formats = found.values.toList(),
        )
    }

    private fun absolutize(base: String, raw: String): String {
        if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
        if (raw.startsWith("//")) return "https:" + raw
        return try {
            val b = URI(base)
            val resolved = b.resolve(raw).toString()
            resolved
        } catch (_: Exception) { raw }
    }

    private fun decodeEntities(s: String): String = s
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
}
