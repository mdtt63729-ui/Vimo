// language: Kotlin, file: FacebookExtractor.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.extractors

import aos.vimo.engine.core.ExtractException
import aos.vimo.engine.core.Extractor
import aos.vimo.engine.core.MediaKind
import aos.vimo.engine.core.Net
import aos.vimo.engine.core.UrlKit
import aos.vimo.engine.core.VideoFormat
import aos.vimo.engine.core.VideoInfo

/**
 * Facebook watch / reel / permalink videos.
 * Facebook serves the playable URLs inside its own HTML as JSON-escaped fields;
 * we normalize to the mobile site, then try the mbasic HTML, the www HTML and the reel page.
 */
class FacebookExtractor : Extractor {

    override val name = "facebook"

    override fun canHandle(url: String): Boolean {
        val h = UrlKit.hostOf(url)
        return h.endsWith("facebook.com") || h == "fb.watch" || h.endsWith("fb.me")
    }

    override suspend fun extract(url: String, net: Net): VideoInfo {
        val canonical = normalize(url)
        val headers = mapOf(
            "Accept" to "text/html,application/xhtml+xml,*/*;q=0.8",
            "Accept-Language" to "en-US,en;q=0.9",
            "Referer" to "https://www.facebook.com/",
            "Sec-Fetch-Mode" to "navigate",
        )
        var lastHtml = ""
        val candidates = listOf(
            canonical,
            canonical.replace("://www.facebook.com", "://m.facebook.com").replace("://facebook.com", "://m.facebook.com"),
            canonical.replace("://www.facebook.com", "://mbasic.facebook.com").replace("://facebook.com", "://mbasic.facebook.com"),
        ).distinct()

        for (candidate in candidates) {
            val page = try { net.get(candidate, headers, Net.MOBILE_UA) } catch (_: Throwable) { continue }
            lastHtml = page.body
            val found = extractUrls(page.body)
            if (found.isNotEmpty()) {
                return VideoInfo(
                    pageUrl = url,
                    source = name,
                    id = Regex("""(?:videos?/|video_id=|/reel/|v=)(\d+)""").find(url)?.groupValues?.get(1).orEmpty(),
                    title = extractTitle(page.body),
                    thumbnailUrl = Regex(""""thumbnailImage":\{"uri":"([^"]+)"""").find(page.body)?.groupValues?.get(1)?.let(UrlKit::unescapeJsonUrl).orEmpty(),
                    formats = found,
                )
            }
        }
        throw ExtractException("Facebook: no playable video URL found (login wall or unsupported post) in ${lastHtml.length} bytes")
    }

    private fun normalize(url: String): String {
        // fb.watch redirects are resolved by UrlResolver before this extractor runs.
        var u = url
        if (u.startsWith("https://m.facebook.com") || u.startsWith("https://mbasic.facebook.com")) {
            u = u.replace("://m.facebook.com", "://www.facebook.com").replace("://mbasic.facebook.com", "://www.facebook.com")
        }
        return u
    }

    private fun extractUrls(html: String): List<VideoFormat> {
        val unescaped = html.replace("\\/", "/")
        val patterns = listOf(
            "hd" to Regex(""""browser_native_hd_url":"([^"]+)""""),
            "sd" to Regex(""""browser_native_sd_url":"([^"]+)""""),
            "hd" to Regex(""""hd_src(?:_no_ratelimit)?":"([^"]+)""""),
            "sd" to Regex(""""sd_src(?:_no_ratelimit)?":"([^"]+)""""),
            "hd" to Regex(""""playable_url_quality_hd":"([^"]+)""""),
            "sd" to Regex(""""playable_url":"([^"]+)""""),
            "hd" to Regex(""""hd_src":"([^"]+)""""),
        )
        val seen = LinkedHashSet<String>()
        val out = mutableListOf<VideoFormat>()
        for ((label, rx) in patterns) {
            for (m in rx.findAll(unescaped)) {
                val raw = m.groupValues[1]
                if (raw.isBlank() || raw == "null") continue
                val clean = UrlKit.unescapeJsonUrl(raw)
                if (!clean.startsWith("http") || !seen.add(clean)) continue
                out += VideoFormat(
                    id = label + out.size,
                    url = clean,
                    mime = "video/mp4",
                    qualityLabel = if (label == "hd") "HD" else "SD",
                    kind = MediaKind.MUXED,
                )
            }
        }
        // Deduplicate HD/SD duplicates by canonical path
        return out.distinctBy { it.url.substringBefore('?') }.ifEmpty { emptyList() }
    }

    private fun extractTitle(html: String): String =
        Regex("""<meta[^>]+property="og:title"[^>]+content="([^"]*)"""").find(html)?.groupValues?.get(1)
            ?.let(UrlKit::unescapeJsonUrl)
            ?: Regex("""<title[^>]*>(.*?)</title>""").find(html)?.groupValues?.get(1)?.trim().orEmpty()
}
