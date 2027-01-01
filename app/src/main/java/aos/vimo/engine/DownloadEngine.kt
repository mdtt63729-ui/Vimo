// language: Kotlin, file: DownloadEngine.kt, target: Android (minSdk 26), Kotlin 2.x
package aos.vimo.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import aos.vimo.engine.core.DownloadState
import aos.vimo.engine.core.MediaKind
import aos.vimo.engine.core.Net
import aos.vimo.engine.core.Transport
import aos.vimo.engine.core.UrlKit
import aos.vimo.engine.core.UrlResolver
import aos.vimo.engine.core.VideoFormat
import aos.vimo.engine.core.VideoInfo
import aos.vimo.engine.download.SegmentDownloader
import aos.vimo.engine.hls.HlsDownloader
import aos.vimo.engine.maglev.MaglevReadCookies
import aos.vimo.engine.maglev.MaglevVideoEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

/**
 * Entry point for the app layer.
 *
 * Uses the integrated **Maglev download engine** ([MaglevVideoEngine]) as the primary resolver
 * (with Vimo's built-in [UrlResolver] extractors as fallback), attaches scoped session cookies
 * from [MaglevReadCookies], downloads via multi-connection HTTP Range or parallel AES-128 HLS,
 * and publishes atomically to `Movies/Vimo/` (API 29+ MediaStore `IS_PENDING`).
 */
class DownloadEngine(
    private val context: Context,
    val net: Net = Net(),
) {
    val resolver = UrlResolver(net)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<DownloadState>(DownloadState.Cancelled)
    val state: StateFlow<DownloadState> = _state.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    suspend fun resolve(url: String): VideoInfo {
        val normalized = resolver.normalize(url)
        var maglevError: Throwable? = null
        val maglevInfo = try {
            MaglevVideoEngine.resolve(context, normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            maglevError = t
            null
        }
        if (maglevInfo != null && maglevInfo.formats.isNotEmpty()) {
            return maglevInfo
        }
        return try {
            resolver.resolve(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (fallbackError: Throwable) {
            throw maglevError ?: fallbackError
        }
    }

    /** Picks a sensible default: best muxed video+audio rendition. */
    fun defaultFormat(info: VideoInfo): VideoFormat? =
        info.formats.filter { it.hasVideo && it.hasAudio }
            .maxByOrNull { it.height * 1000L + it.bitrate / 10000 }
            ?: info.formats.filter { it.kind == MediaKind.VIDEO_ONLY }
                .maxByOrNull { it.height * 1000L + it.bitrate / 10000 }
            ?: info.formats.firstOrNull()

    fun download(info: VideoInfo, format: VideoFormat): StateFlow<DownloadState> {
        activeJob?.cancel()
        activeJob = scope.launch { runDownload(info, format) }
        return state
    }

    fun cancel() {
        MaglevVideoEngine.cancel()
        activeJob?.cancel()
    }

    fun release() {
        cancel()
        runCatching { scope.cancel() }
    }

    private suspend fun runDownload(info: VideoInfo, format: VideoFormat) {
        val title = info.title.ifBlank { "video_${info.id.ifBlank { System.currentTimeMillis().toString() }}" }
        val ext = if (format.transport == Transport.HLS) "ts" else format.container.ifBlank {
            UrlKit.extensionFor(format.mime, format.url)
        }
        val safeName = UrlKit.sanitizeFileName(title)
        val workDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            "vimo-engine",
        ).apply { mkdirs() }
        val dest = File(workDir, "$safeName.$ext")

        val mergedHeaders = LinkedHashMap<String, String>(format.headers)
        if (mergedHeaders.keys.none { it.equals("Cookie", ignoreCase = true) }) {
            MaglevReadCookies.cookieHeaderFor(format.url)?.let { cookie ->
                mergedHeaders["Cookie"] = cookie
            }
        }
        val ua = mergedHeaders.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
            ?: Net.MOBILE_UA
        mergedHeaders.entries.removeAll { it.key.equals("User-Agent", ignoreCase = true) }

        _state.value = DownloadState.Preparing(title)
        try {
            val file: File = if (format.transport == Transport.HLS || format.kind == MediaKind.HLS) {
                HlsDownloader(net).download(
                    playlistUrl = format.url,
                    dest = dest,
                    headers = mergedHeaders,
                    userAgent = ua,
                    onProgress = { bytesDone, bytesTotal, segDone, segTotal ->
                        _state.value = DownloadState.Running(bytesDone, bytesTotal, segDone, segTotal)
                    },
                )
            } else {
                SegmentDownloader(net).download(
                    url = format.url,
                    dest = dest,
                    headers = mergedHeaders,
                    userAgent = ua,
                    onProgress = { done, total, speed ->
                        _state.value = DownloadState.Running(done, total, 0, 0, speed)
                    },
                )
            }
            val size = file.length()
            val publicUri = withContext(Dispatchers.IO) { publishToGallery(file, safeName, ext, format.mime) }
            _state.value = DownloadState.Done(publicUri?.toString() ?: file.absolutePath, size)
        } catch (_: CancellationException) {
            _state.value = DownloadState.Cancelled
        } catch (t: Throwable) {
            _state.value = DownloadState.Failed(t.message ?: t.javaClass.simpleName, t)
        }
    }

    private fun publishToGallery(source: File, displayName: String, ext: String, mime: String): Uri? {
        val mimeType = when (ext.lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "ts" -> "video/mp2t"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            else -> mime.substringBefore(';').ifBlank { "video/mp4" }
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "$displayName.$ext")
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Vimo")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            try {
                val outStream = resolver.openOutputStream(uri) ?: error("Could not open MediaStore output stream")
                outStream.use { out -> FileInputStream(source).use { it.copyTo(out) } }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                source.delete()
                uri
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            val pubDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Vimo")
            pubDir.mkdirs()
            val target = File(pubDir, "$displayName.$ext")
            source.copyTo(target, overwrite = true)
            source.delete()
            Uri.fromFile(target)
        }
    }
}
