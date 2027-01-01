// language: Kotlin, file: InstagramExtractor.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.extractors

import aos.vimo.engine.core.ExtractException
import aos.vimo.engine.core.Extractor
import aos.vimo.engine.core.MediaKind
import aos.vimo.engine.core.Net
import aos.vimo.engine.core.UrlKit
import aos.vimo.engine.core.VideoFormat
import aos.vimo.engine.core.VideoInfo
import org.json.JSONArray
import org.json.JSONObject

/**
 * Instagram posts / reels / IGTV.
 * Order: web JSON (`?__a=1&__d=dis`) -> page HTML embedded JSON -> oEmbed title.
 */
class InstagramExtractor : Extractor {

    override val name = "instagram"

    override fun canHandle(url: String): Boolean {
        val h = UrlKit.hostOf(url)
        return h.endsWith("instagram.com") || h == "instagr.am" || h.endsWith(".instagr.am")
    }

    override suspend fun extract(url: String, net: Net): VideoInfo {
        val shortcode = Regex("""/(?:p|reel|reels|tv)/([A-Za-z0-9_-]+)""").find(url)?.groupValues?.get(1)
            ?: throw ExtractException("No Instagram shortcode in $url")
        val canonical = "https://www.instagram.com/p/$shortcode/"
        val headers = mapOf(
            "Accept" to "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8",
            "Accept-Language" to "en-US,en;q=0.9",
            "X-IG-App-ID" to "936619743392459",
            "X-Requested-With" to "XMLHttpRequest",
            "Referer" to "https://www.instagram.com/",
        )

        // 1) JSON API
        try {
            val jsonPage = net.get("$canonical?__a=1&__d=dis", headers, Net.DESKTOP_UA)
            if (jsonPage.body.trimStart().startsWith("{")) {
                val root = JSONObject(jsonPage.body)
                val media = root.optJSONObject("graphql")?.optJSONObject("shortcode_media")
                    ?: root.optJSONArray("items")?.optJSONObject(0)
                if (media != null) {
                    val formats = formatsFromMedia(media)
                    if (formats.isNotEmpty()) {
                        return VideoInfo(
                            pageUrl = canonical, source = name, id = shortcode,
                            title = media.optString("edge_media_to_caption") // best effort
                                .ifBlank { shortcode },
                            author = media.optJSONObject("owner")?.optString("username").orEmpty(),
                            thumbnailUrl = media.optString("display_url"),
                            durationMs = (media.optDouble("video_duration", 0.0) * 1000).toLong(),
                            formats = formats,
                        )
                    }
                }
            }
        } catch (_: Throwable) { /* fall through */ }

        // 2) HTML embedded JSON (works without login for public posts)
        val page = net.get(canonical, headers, Net.DESKTOP_UA)
        val videoUrl = Regex(""""video_url":"([^"]+)"""").find(page.body)?.groupValues?.get(1)?.let(UrlKit::unescapeJsonUrl)
            ?: Regex(""""contentUrl":"(https:[^"]+\.mp4[^"]*)"""").find(page.body)?.groupValues?.get(1)?.let(UrlKit::unescapeJsonUrl)
            ?: throw ExtractException("Instagram: video_url not found (post may be private or login-walled)")

        val title = Regex("""<meta[^>]+property="og:title"[^>]+content="([^"]*)"""").find(page.body)?.groupValues?.get(1)
            ?: Regex("""<title[^>]*>(.*?)</title>""").find(page.body)?.groupValues?.get(1)?.trim().orEmpty()
        val thumb = Regex("""<meta[^>]+property="og:image"[^>]+content="([^"]*)"""").find(page.body)?.groupValues?.get(1).orEmpty()

        return VideoInfo(
            pageUrl = canonical, source = name, id = shortcode,
            title = UrlKit.unescapeJsonUrl(title), thumbnailUrl = UrlKit.unescapeJsonUrl(thumb),
            formats = listOf(VideoFormat(id = "hd", url = videoUrl, kind = MediaKind.MUXED, qualityLabel = "source")),
        )
    }

    private fun formatsFromMedia(media: JSONObject): List<VideoFormat> {
        val out = mutableListOf<VideoFormat>()
        val videoVersions: JSONArray? = media.optJSONArray("video_versions")
        if (videoVersions != null) {
            for (i in 0 until videoVersions.length()) {
                val v = videoVersions.getJSONObject(i)
                out += VideoFormat(
                    id = "vv$i",
                    url = v.optString("url"),
                    width = v.optInt("width"), height = v.optInt("height"),
                    qualityLabel = "${v.optInt("height")}p",
                    mime = "video/mp4",
                    kind = MediaKind.MUXED,
                )
            }
        }
        media.optString("video_url").takeIf { it.isNotBlank() && out.none { f -> f.url == it } }?.let {
            out += VideoFormat(id = "video_url", url = it, kind = MediaKind.MUXED, qualityLabel = "source")
        }
        // carousel children
        val children = media.optJSONObject("edge_sidecar_to_children")?.optJSONArray("edges")
        if (children != null) {
            for (i in 0 until children.length()) {
                val node = children.getJSONObject(i).optJSONObject("node") ?: continue
                node.optString("video_url").takeIf { it.isNotBlank() }?.let { u ->
                    out += VideoFormat(id = "child$i", url = u, kind = MediaKind.MUXED)
                }
            }
        }
        return out.filter { it.url.startsWith("http") }.sortedByDescending { it.height }
    }
}
