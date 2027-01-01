package aos.vimo.ui.components.sites

import android.content.Context
import aos.vimo.engine.core.DownloadState
import aos.vimo.engine.maglev.MaglevVideoEngine

/**
 * Cancels the active Maglev download (native HTTP/HLS coroutine or yt-dlp subprocess).
 */
internal fun cancelYtDlp() {
    MaglevVideoEngine.cancel()
}

/**
 * Downloads [url] using the integrated Maglev download engine (yt-dlp resolve +
 * fast native HTTP Range / HLS downloader + yt-dlp/FFmpeg fallback) into `Download/Vimo`,
 * reporting every state transition to [onState].
 */
internal suspend fun runYtDlp(context: Context, url: String, onState: (DownloadState) -> Unit) {
    MaglevVideoEngine.download(context = context, rawUrl = url, onState = onState)
}
