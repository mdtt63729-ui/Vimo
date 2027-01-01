// language: Kotlin, file: Extractor.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.core

import aos.vimo.engine.extractors.FacebookExtractor
import aos.vimo.engine.extractors.GenericHtmlExtractor
import aos.vimo.engine.extractors.InstagramExtractor
import aos.vimo.engine.extractors.TiktokExtractor
import aos.vimo.engine.extractors.TwitterExtractor
import aos.vimo.engine.extractors.YoutubeExtractor

/**
 * A site extractor. Stateless; [extract] is safe to call from any dispatcher.
 *
 * Order of preference for a URL: dedicated extractor first, [GenericHtmlExtractor] last,
 * mirroring how VidMate pairs per-site handlers with a WebView/HTML fallback sniffer.
 */
interface Extractor {
    val name: String

    /** Cheap host + path check, no network. */
    fun canHandle(url: String): Boolean

    /** Resolve a page/media URL into a list of downloadable formats. */
    suspend fun extract(url: String, net: Net): VideoInfo
}

/** Site registry + URL normalization. */
class UrlResolver(
    private val net: Net,
    extractors: List<Extractor> = defaultExtractors(),
) {
    private val extractors: List<Extractor> = extractors

    companion object {
        private val shortHosts = setOf(
            "vm.tiktok.com", "vt.tiktok.com", "youtu.be", "fb.watch", "t.co", "bit.ly", "tinyurl.com",
            "vimeo.com", // vimeo short paths still resolve cleanly
        )

        fun defaultExtractors(): List<Extractor> = listOf(
            YoutubeExtractor(),
            TiktokExtractor(),
            InstagramExtractor(),
            FacebookExtractor(),
            TwitterExtractor(),
            GenericHtmlExtractor(),
        )
    }

    /**
     * Resolves redirects for known short-link hosts, normalizes mobile hosts, then runs the
     * first extractor that claims the URL.
     */
    suspend fun resolve(rawUrl: String): VideoInfo {
        val normalized = normalize(rawUrl)
        val candidate = if (isShortLink(normalized)) net.resolveRedirects(normalized) else normalized
        val target = normalize(candidate)

        var lastError: Throwable? = null
        for (ex in extractors) {
            if (!ex.canHandle(target)) continue
            try {
                val info = ex.extract(target, net)
                if (info.formats.isNotEmpty()) return info
                lastError = ExtractException("${ex.name}: no formats returned")
            } catch (t: Throwable) {
                lastError = t
            }
        }
        // Generic fallback even if canHandle was false (e.g. unknown shortener target).
        try {
            val info = GenericHtmlExtractor().extract(target, net)
            if (info.formats.isNotEmpty()) return info
        } catch (t: Throwable) {
            if (lastError == null) lastError = t
        }
        throw ExtractException("Could not resolve media from $target (${lastError?.message ?: "no extractor matched"})", lastError)
    }

    fun normalize(url: String): String {
        var u = url.trim()
        if (u.isEmpty()) return u
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        return u
    }

    private fun isShortLink(url: String): Boolean {
        val host = UrlKit.hostOf(url)
        return shortHosts.any { host == it || host.endsWith(".$it") }
    }
}
