// language: Kotlin, file: Models.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.core

/** What kind of stream a [VideoFormat] carries. */
enum class MediaKind { MUXED, VIDEO_ONLY, AUDIO_ONLY, HLS, DIRECT_FILE }

/** How the bytes are laid out on the wire; decides which downloader runs. */
enum class Transport { HTTP_RANGE, HLS }

/**
 * One downloadable rendition of a media item.
 *
 * @param url        direct media URL or HLS playlist URL (already deciphered)
 * @param headers    headers the CDN expects (Referer, Cookie, User-Agent)
 * @param bitrate    bits per second, 0 when unknown
 */
data class VideoFormat(
    val id: String,
    val url: String,
    val mime: String = "video/mp4",
    val container: String = "mp4",
    val qualityLabel: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val fps: Int = 0,
    val bitrate: Long = 0L,
    val contentLength: Long = -1L,
    val hasVideo: Boolean = true,
    val hasAudio: Boolean = true,
    val kind: MediaKind = MediaKind.MUXED,
    val transport: Transport = if (mime.contains("mpegurl", true) || url.contains(".m3u8", true)) Transport.HLS else Transport.HTTP_RANGE,
    val headers: Map<String, String> = emptyMap(),
) {
    val label: String
        get() = qualityLabel.ifBlank {
            buildString {
                if (height > 0) append("${height}p")
                if (bitrate > 0) {
                    if (isNotEmpty()) append(" ")
                    append("${bitrate / 1024} kbps")
                }
                if (isEmpty()) append(mime)
            }
        }
}

/** Everything an extractor learns about a page before download starts. */
data class VideoInfo(
    val pageUrl: String,
    val source: String,
    val id: String = "",
    val title: String = "",
    val author: String = "",
    val thumbnailUrl: String = "",
    val durationMs: Long = 0L,
    val formats: List<VideoFormat> = emptyList(),
)

/** Thrown when a URL is recognized but cannot be resolved. */
class ExtractException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Thrown when a site is not handled by any extractor. */
class UnsupportedUrlException(url: String) : Exception("No extractor handles: $url")

/** Download lifecycle snapshot, emitted on a [kotlinx.coroutines.flow.StateFlow]. */
sealed interface DownloadState {
    data class Preparing(val title: String = "") : DownloadState
    data class Running(
        val bytesDone: Long,
        val bytesTotal: Long,
        val segmentsDone: Int = 0,
        val segmentsTotal: Int = 0,
        val speedBytesPerSec: Long = 0L,
    ) : DownloadState {
        val fraction: Float
            get() = if (bytesTotal > 0L) (bytesDone.toDouble() / bytesTotal.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
    }
    data class Done(val filePath: String, val bytes: Long) : DownloadState
    data class Failed(val reason: String, val cause: Throwable? = null) : DownloadState
    data object Cancelled : DownloadState
}

/** A media URL observed inside a WebView by [aos.vimo.engine.sniffer.WebViewSniffer]. */
data class SniffedRequest(
    val url: String,
    val method: String,
    val body: String?,
    val headers: Map<String, String>,
    val looksLikeMedia: Boolean,
)
