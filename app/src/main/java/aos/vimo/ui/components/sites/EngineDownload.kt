package aos.vimo.ui.components.sites

import aos.vimo.engine.DownloadEngine
import aos.vimo.engine.core.DownloadState
import kotlinx.coroutines.flow.first

/**
 * Resolves [url] with the VidForge download engine, picks its default format and downloads it,
 * reporting every state to [onState]. Returns the last state once the download settles.
 */
internal suspend fun runEngineDownload(
    engine: DownloadEngine,
    url: String,
    onState: (DownloadState) -> Unit,
): DownloadState {
    onState(DownloadState.Preparing(url))
    val info =
        try {
            engine.resolve(url)
        } catch (t: Throwable) {
            val failed = DownloadState.Failed(t.message ?: "Could not resolve this link", t)
            onState(failed)
            return failed
        }
    val format = engine.defaultFormat(info)
    if (format == null) {
        val failed = DownloadState.Failed("No downloadable format found for this link")
        onState(failed)
        return failed
    }
    val settled =
        engine.download(info, format).first {
            it is DownloadState.Done || it is DownloadState.Failed || it is DownloadState.Cancelled
        }
    onState(settled)
    return settled
}
