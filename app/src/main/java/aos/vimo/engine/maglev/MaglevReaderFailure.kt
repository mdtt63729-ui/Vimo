package aos.vimo.engine.maglev

import com.yausername.youtubedl_android.YoutubeDLException
import java.io.IOException

/**
 * Classifies yt-dlp launch and extraction failures cleanly.
 * Ported from Maglev's `com.maglev.engine.videosites.ReaderFailure` and `VideoSites.classify`.
 */
enum class MaglevErrorCode {
    NOT_SUPPORTED,
    NEEDS_LOGIN,
    RATE_LIMITED,
    NO_VIDEO,
    BLOCKS_READER,
    JS_ENGINE_FAILED,
    READER_FAILED,
    NETWORK,
    CANCELLED,
    FAILED,
}

class MaglevException(
    val code: MaglevErrorCode,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

object MaglevReaderFailure {
    /** True when youtubedl-android wrapped a `ProcessBuilder.start` IOException (e.g. app on SD card / noexec). */
    fun readerLaunchFailed(error: Throwable): Boolean =
        error is YoutubeDLException && error.cause is IOException

    /** Classifies a yt-dlp error message + throwable into a user-friendly [MaglevException]. */
    fun classify(error: Throwable, url: String, jsWorks: () -> Boolean = { true }): MaglevException {
        val raw = (error.message ?: error.javaClass.simpleName).trim()
        val lower = raw.lowercase()
        val isYouTube = lower.contains("youtube") || url.contains("youtube.com", true) || url.contains("youtu.be", true)

        if (readerLaunchFailed(error)) {
            return MaglevException(
                MaglevErrorCode.READER_FAILED,
                "The video reader couldn't start. Move the app to internal storage and try again.",
                error,
            )
        }
        if (isYouTube && !jsWorks()) {
            return MaglevException(
                MaglevErrorCode.JS_ENGINE_FAILED,
                "YouTube helper (QuickJS) failed its check on this device.",
                error,
            )
        }
        if (lower.contains("unsupported url")) {
            return MaglevException(MaglevErrorCode.NOT_SUPPORTED, "This site or link isn't supported yet.", error)
        }
        if (lower.contains("sign in") || lower.contains("login required") || lower.contains("cookies-from-browser") ||
            lower.contains("use --cookies") || lower.contains("private video") || lower.contains("members-only")
        ) {
            return MaglevException(MaglevErrorCode.NEEDS_LOGIN, "This video requires signing in to the site.", error)
        }
        if (lower.contains("http error 429") || lower.contains("too many requests") || lower.contains("rate limit")) {
            return MaglevException(MaglevErrorCode.RATE_LIMITED, "Rate limited by the site. Please wait and try again.", error)
        }
        if (lower.contains("client challenge") || lower.contains("cloudflare") || lower.contains("impersonat")) {
            return MaglevException(MaglevErrorCode.BLOCKS_READER, "This site is blocking automated reads right now.", error)
        }
        if (lower.contains("no video formats") || lower.contains("video unavailable") || lower.contains("this video is not available") ||
            lower.contains("does not exist") || lower.contains("has been removed")
        ) {
            return MaglevException(MaglevErrorCode.NO_VIDEO, "No downloadable video found at this link.", error)
        }
        if (lower.contains("unable to download") || lower.contains("name or service not known") ||
            lower.contains("timed out") || lower.contains("network is unreachable") || lower.contains("connection reset") ||
            lower.contains("ssl:") || lower.contains("eof occurred")
        ) {
            return MaglevException(MaglevErrorCode.NETWORK, "Network error while reading this link. Check your connection.", error)
        }
        val short = raw.lineSequence()
            .lastOrNull { it.contains("ERROR:", ignoreCase = true) }
            ?.substringAfter("ERROR:")
            ?.trim()
            ?.take(220)
            ?: raw.take(220)
        return MaglevException(MaglevErrorCode.FAILED, short.ifBlank { "Could not read this link." }, error)
    }
}
