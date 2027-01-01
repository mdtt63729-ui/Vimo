package aos.vimo.ui.components.shared

import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.core.content.ContextCompat
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import aos.vimo.R
import aos.vimo.data.local.entity.DownloadFileType
import aos.vimo.data.model.Video
import aos.vimo.data.video.DownloadStreamPolicy
import aos.vimo.data.video.VideoDownloadManager
import aos.vimo.data.video.downloader.request.DownloadRequest
import aos.vimo.data.video.downloader.request.DownloadSubtitle
import aos.vimo.data.video.downloader.request.toDownloadRequest
import aos.vimo.data.video.downloader.work.DownloadController
import aos.vimo.data.video.downloader.work.EnqueueOutcome
import aos.vimo.data.video.storage.DownloadFiles
import aos.vimo.innertube.models.response.PlayerResponse
import aos.vimo.utils.PerformanceDispatcher
import kotlinx.coroutines.withContext

internal data class DownloadSaveFolder(
    val path: String,
    val freeBytes: Long,
)

/** Starts the downloads both download dialogs offer. */
internal object DownloadLauncher {
    /**
     * Queues the video stream and AAC audio the dialog picked. The queue re-extracts when a slot is
     * free and keeps these itags when they are still offered, so the choice survives a long wait.
     */
    fun startVideoDownload(
        context: Context,
        video: Video,
        videoFormat: PlayerResponse.StreamingData.Format,
        audioFormat: PlayerResponse.StreamingData.Format,
        threads: Int? = null,
        subtitle: DownloadSubtitle? = null,
    ) {
        submit(
            context,
            video.toDownloadRequest(
                targetHeight = DownloadStreamPolicy.videoHeight(videoFormat),
                videoCodec = DownloadStreamPolicy.videoCodecKey(videoFormat),
                videoItag = videoFormat.itag,
                audioItag = audioFormat.itag,
                audioTrackId = audioFormat.audioTrack?.id,
                audioLanguage = audioFormat.audioLanguageTag,
                threads = threads,
                subtitle = subtitle,
            ),
            startedMessage = context.getString(R.string.ui_started_download, video.title),
        )
    }

    /** Queues an audio-only download of [format]'s track, saved as an M4A. */
    fun startAudioOnlyDownload(
        context: Context,
        video: Video,
        format: PlayerResponse.StreamingData.Format,
        startedMessage: String,
        threads: Int? = null,
    ): Boolean {
        submit(
            context,
            video.toDownloadRequest(
                audioOnly = true,
                audioItag = format.itag,
                audioTrackId = format.audioTrack?.id,
                audioLanguage = format.audioLanguageTag,
                threads = threads,
            ),
            startedMessage = startedMessage,
        )
        return true
    }

    /**
     * The dialog's last resort when it was offered no stream: the queue extracts again when the
     * download starts, and falls back to SABR itself when every direct URL is refused.
     */
    fun startDefaultDownload(
        context: Context,
        video: Video,
    ) {
        submit(context, video.toDownloadRequest(targetHeight = 0), context.getString(R.string.ui_started_download, video.title))
    }

    /** The toast waits for the queue's answer, because the queue can decline the request. */
    private fun submit(
        context: Context,
        request: DownloadRequest,
        startedMessage: String,
    ) {
        val appContext = context.applicationContext
        EntryPointAccessors
            .fromApplication(appContext, Dependencies::class.java)
            .downloadController()
            .submit(request, replaceExisting = true) { outcome ->
                val message =
                    when (outcome) {
                        EnqueueOutcome.QUEUED -> startedMessage
                        EnqueueOutcome.ALREADY_QUEUED -> appContext.getString(R.string.download_already_running)
                        EnqueueOutcome.ALREADY_DOWNLOADED -> appContext.getString(R.string.already_downloaded_toast)
                    }
                ContextCompat.getMainExecutor(appContext).execute {
                    Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
                }
            }
    }

    suspend fun isDownloaded(
        context: Context,
        videoId: String,
    ): Boolean =
        withContext(PerformanceDispatcher.diskIO) {
            runCatching {
                EntryPointAccessors
                    .fromApplication(context.applicationContext, Dependencies::class.java)
                    .videoDownloadManager()
                    .isDownloaded(videoId)
            }.getOrDefault(false)
        }

    /** Where an [audio] or a video download is saved and the space left there, or null when it can't be read. */
    suspend fun saveFolder(
        context: Context,
        audio: Boolean,
    ): DownloadSaveFolder? =
        withContext(PerformanceDispatcher.diskIO) {
            runCatching {
                val downloads =
                    EntryPointAccessors
                        .fromApplication(context.applicationContext, Dependencies::class.java)
                        .videoDownloadManager()
                val destination =
                    downloads.resolveDestination(
                        if (audio) DownloadFileType.AUDIO else DownloadFileType.VIDEO,
                        downloads.savedLocation(isAudio = audio),
                    )
                val path =
                    destination.exportTreeUri?.let { DownloadFiles.treePath(it) }
                        ?: destination.directory.path
                            .removePrefix(Environment.getExternalStorageDirectory().path)
                            .trimStart('/')
                DownloadSaveFolder(path = path, freeBytes = StatFs(destination.directory.path).availableBytes)
            }.getOrNull()
        }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun downloadController(): DownloadController

        fun videoDownloadManager(): VideoDownloadManager
    }
}
