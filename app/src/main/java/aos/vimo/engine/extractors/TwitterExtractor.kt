// language: Kotlin, file: TwitterExtractor.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.extractors

import aos.vimo.engine.core.ExtractException
import aos.vimo.engine.core.Extractor
import aos.vimo.engine.core.MediaKind
import aos.vimo.engine.core.Net
import aos.vimo.engine.core.UrlKit
import aos.vimo.engine.core.VideoFormat
import aos.vimo.engine.core.VideoInfo
import org.json.JSONObject
import kotlin.math.PI

/**
 * X / Twitter video and GIF posts via the public syndication endpoint.
 * The `token` is the well-known base36 of (id / 1e15) * pi — no auth required.
 */
class TwitterExtractor : Extractor {

    override val name = "twitter"

    override fun canHandle(url: String): Boolean {
        val h = UrlKit.hostOf(url)
        return h == "x.com" || h.endsWith(".x.com") || h == "twitter.com" || h.endsWith(".twitter.com") || h == "t.co" || h == "mobile.twitter.com"
    }

    override suspend fun extract(url: String, net: Net): VideoInfo {
        val finalUrl = if (UrlKit.hostOf(url) == "t.co") net.resolveRedirects(url) else url
        val id = Regex("""/status(?:es)?/(\d+)""").find(finalUrl)?.groupValues?.get(1)
            ?: throw ExtractException("No tweet id in $finalUrl")

        val token = (((id.toLong()) / 1e15) * PI).let { String.format("%.10f", it) }
            .replace(".", "").replace("0", "").take(10)
            .ifBlank { "a" }
        val endpoint = "https://cdn.syndication.twimg.com/tweet-result?id=$id&lang=en&token=$token"
        val page = net.get(
            endpoint,
            mapOf("Accept" to "application/json", "Referer" to "https://platform.twitter.com/"),
            Net.MOBILE_UA,
        )
        val json = JSONObject(page.body)
        val media = json.optJSONObject("video") ?: json.optJSONArray("mediaDetails")?.let { arr ->
            (0 until arr.length()).map { arr.optJSONObject(it) }.firstOrNull { it?.optJSONObject("video_info") != null }
        } ?: json.optJSONArray("mediaDetails")?.optJSONObject(0)

        val variants = media?.optJSONObject("video_info")?.optJSONArray("variants")
            ?: throw ExtractException("Tweet $id has no video variants (photo or text post)")

        val formats = mutableListOf<VideoFormat>()
        for (i in 0 until variants.length()) {
            val v = variants.getJSONObject(i)
            val mime = v.optString("content_type")
            if (!mime.contains("mp4") && !mime.contains("webm")) continue
            val bitrate = v.optLong("bitrate", 0L)
            formats += VideoFormat(
                id = "v$i",
                url = v.optString("url"),
                mime = mime,
                bitrate = bitrate,
                qualityLabel = if (bitrate > 0) "${bitrate / 1000} kbps" else "source",
                kind = MediaKind.MUXED,
                container = mime.substringAfter("/"),
            )
        }
        if (formats.isEmpty()) throw ExtractException("Tweet $id: no mp4 variants")
        formats.sortByDescending { it.bitrate }

        val thumb = json.optJSONArray("mediaDetails")?.optJSONObject(0)?.optString("media_url_https")
            ?: json.optString("media_url_https")
        return VideoInfo(
            pageUrl = finalUrl,
            source = name,
            id = id,
            title = json.optString("text").lineSequence().firstOrNull().orEmpty().take(140),
            author = json.optJSONObject("user")?.optString("screen_name").orEmpty(),
            thumbnailUrl = thumb,
            formats = formats,
        )
    }
}
