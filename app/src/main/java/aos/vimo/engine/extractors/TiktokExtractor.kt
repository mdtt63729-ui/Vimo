// language: Kotlin, file: TiktokExtractor.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.extractors

import aos.vimo.engine.core.ExtractException
import aos.vimo.engine.core.Extractor
import aos.vimo.engine.core.MediaKind
import aos.vimo.engine.core.Net
import aos.vimo.engine.core.UrlKit
import aos.vimo.engine.core.VideoFormat
import aos.vimo.engine.core.VideoInfo
import org.json.JSONObject

/**
 * TikTok / Douyin-family extractor.
 * Strategy: short links -> resolveRedirects, then the public web item-detail endpoint.
 * Falls back to scraping the mobile page's embedded JSON.
 */
class TiktokExtractor : Extractor {

    override val name = "tiktok"

    override fun canHandle(url: String): Boolean {
        val h = UrlKit.hostOf(url)
        return h.endsWith("tiktok.com") || h.endsWith("douyin.com") || h.endsWith("iesdouyin.com")
    }

    override suspend fun extract(url: String, net: Net): VideoInfo {
        val finalUrl = if (url.contains("vm.tiktok") || url.contains("vt.tiktok")) net.resolveRedirects(url) else url
        val id = Regex("""/(?:video|photo|note)/(\d+)""").find(finalUrl)?.groupValues?.get(1)
            ?: Regex("""(?:item_id|modal_id|vid)=(\d{6,})""").find(finalUrl)?.groupValues?.get(1)
            ?: throw ExtractException("No TikTok video id in $finalUrl")

        val headers = mapOf(
            "Referer" to "https://www.tiktok.com/",
            "Accept" to "application/json, text/plain, */*",
            "Accept-Language" to "en-US,en;q=0.9",
        )

        // 1) public item detail JSON
        try {
            val page = net.get(
                "https://www.tiktok.com/api/item/detail/?itemId=$id&aid=1988&app_language=en&region=US&web_did=7000000000000000000",
                headers, Net.MOBILE_UA,
            )
            val json = JSONObject(page.body)
            val item = json.optJSONObject("itemInfo")?.optJSONObject("itemStruct")
            if (item != null) return parseItem(item, finalUrl)
        } catch (_: Throwable) { /* fall through */ }

        // 2) page scrape
        val page = net.get(finalUrl, headers, Net.MOBILE_UA)
        val ub = Regex("""<script[^>]+id="__UNIVERSAL_DATA_FOR_REHYDRATION__"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(page.body)?.groupValues?.get(1)
        if (ub != null) {
            val item = JSONObject(ub)
                .optJSONObject("__DEFAULT_SCOPE__")
                ?.optJSONObject("webapp.video-detail")
                ?.optJSONObject("itemInfo")
                ?.optJSONObject("itemStruct")
            if (item != null) return parseItem(item, finalUrl)
        }
        // 3) last-resort regex for playAddr
        val play = Regex(""""playAddr":"([^"]+)"""").find(page.body)?.groupValues?.get(1)
            ?: throw ExtractException("TikTok: could not locate play address")
        val clean = UrlKit.unescapeJsonUrl(play)
        return VideoInfo(
            pageUrl = finalUrl, source = name, id = id,
            title = extractTitle(page.body),
            formats = listOf(VideoFormat(id = "play", url = clean, kind = MediaKind.MUXED)),
        )
    }

    private fun parseItem(item: JSONObject, pageUrl: String): VideoInfo {
        val video = item.optJSONObject("video") ?: throw ExtractException("TikTok: no video object")
        val formats = mutableListOf<VideoFormat>()

        // bitrateInfo -> playAddr list (newer schema)
        val bitrateInfo = video.optJSONArray("bitrateInfo")
        if (bitrateInfo != null) {
            for (i in 0 until bitrateInfo.length()) {
                val b = bitrateInfo.getJSONObject(i)
                val addr = b.optJSONObject("PlayAddr") ?: continue
                val url = addr.optString("UrlList") // not iterable as array directly; usually nested
                val urlList = addr.optJSONArray("UrlList")
                val direct = if (urlList != null && urlList.length() > 0) urlList.getString(0) else url
                if (direct.isNullOrBlank()) continue
                formats += VideoFormat(
                    id = "br$i",
                    url = UrlKit.unescapeJsonUrl(direct),
                    qualityLabel = b.optString("QualityType").ifBlank { "${(addr.optInt("DataSize", 0))}" },
                    width = addr.optInt("Width"), height = addr.optInt("Height"),
                    bitrate = b.optLong("Bitrate"),
                    contentLength = addr.optLong("DataSize", -1L),
                    mime = addr.optString("mime_type", "video/mp4"),
                    kind = MediaKind.MUXED,
                )
            }
        }

        // playAddr / downloadAddr direct strings
        for (key in listOf("playAddr", "downloadAddr")) {
            val u = video.optString(key)
            if (u.isNotBlank() && formats.none { it.url == UrlKit.unescapeJsonUrl(u) }) {
                formats += VideoFormat(
                    id = key,
                    url = UrlKit.unescapeJsonUrl(u),
                    width = video.optInt("width"), height = video.optInt("height"),
                    qualityLabel = if (key == "downloadAddr") "download" else "play",
                    kind = MediaKind.MUXED,
                )
            }
        }
        if (formats.isEmpty()) throw ExtractException("TikTok: no playable formats in item")

        formats.sortByDescending { it.bitrate + it.height * 1000L }
        return VideoInfo(
            pageUrl = pageUrl,
            source = name,
            id = item.optString("id").ifBlank { pageUrl.hashCode().toString() },
            title = item.optString("desc"),
            author = item.optJSONObject("author")?.optString("uniqueId").orEmpty(),
            thumbnailUrl = video.optString("cover"),
            durationMs = video.optLong("duration") / 1000L * 1000L,
            formats = formats,
        )
    }

    private fun extractTitle(html: String): String =
        Regex("""<title[^>]*>(.*?)</title>""").find(html)?.groupValues?.get(1)?.trim().orEmpty()
}
