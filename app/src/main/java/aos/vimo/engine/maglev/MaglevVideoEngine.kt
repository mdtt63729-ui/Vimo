package aos.vimo.engine.maglev

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import aos.vimo.engine.core.DownloadState
import aos.vimo.engine.core.MediaKind
import aos.vimo.engine.core.Net
import aos.vimo.engine.core.Transport
import aos.vimo.engine.core.UrlKit
import aos.vimo.engine.core.VideoFormat
import aos.vimo.engine.core.VideoInfo
import aos.vimo.engine.download.SegmentDownloader
import aos.vimo.engine.hls.HlsDownloader
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

/**
 * Maglev-powered Download Engine integrated into Vimo.
 *
 * Design (ported from Maglev's `VideoSites` architecture):
 * 1. Lazy, thread-safe initialization of `youtubedl-android` (+ API 24/25 recovery fix).
 * 2. Maglev TLS plugin (`maglev_tls.py`) injected automatically via `--plugin-dirs` when supported.
 * 3. `MaglevReadCookies` keeps yt-dlp session cookies in RAM only and attaches them strictly to matching hosts.
 * 4. `MaglevYtDlpRelease` updates yt-dlp directly from GitHub releases with SHA-256 verification and atomic swap.
 * 5. Hybrid download execution:
 *    - Fast native path: multi-connection HTTP Range ([SegmentDownloader]) or parallel AES-128 HLS ([HlsDownloader])
 *      for direct/muxed/HLS formats.
 *    - Full yt-dlp + FFmpeg fallback path: merges separate `bv*+ba` streams or handles exotic formats seamlessly.
 * 6. Atomic MediaStore publishing (`IS_PENDING = 1` -> copy -> `IS_PENDING = 0`, deleting orphan rows on error).
 */
object MaglevVideoEngine {
    private const val TAG = "VimoMaglevEngine"
    private const val RESOLVE_PROCESS_PREFIX = "vimo-maglev-resolve-"
    private const val DOWNLOAD_PROCESS_PREFIX = "vimo-maglev-dl-"
    private const val UPDATE_INTERVAL_MS = 24L * 60 * 60 * 1000L

    private val initLock = Any()
    private val updateLock = Any()

    @Volatile
    private var ready = false

    @Volatile
    private var ffmpegReady = false

    @Volatile
    private var lastUpdateCheckMs = 0L

    private val processSeq = AtomicLong(0L)
    private val cancelEpoch = AtomicLong(0L)
    private val cancelled = AtomicBoolean(false)

    @Volatile
    private var activeProcessId: String? = null

    /** Initializes `youtubedl-android` once per process off the main thread. */
    fun ensureInit(context: Context) {
        if (ready) return
        synchronized(initLock) {
            if (ready) return
            val app = context.applicationContext
            MaglevYtDlpInstall.recover(app)
            try {
                YoutubeDL.getInstance().init(app)
            } catch (_: NoSuchMethodError) {
                // Recovery for older Python directories on API < 26.
                File(File(app.noBackupFilesDir, YoutubeDL.baseName), "packages/python").deleteRecursively()
                YoutubeDL.getInstance().init(app)
            }
            ready = true
        }
    }

    /** Lazily initializes bundled FFmpeg for stream merging fallback. */
    private fun ensureFfmpeg(context: Context) {
        if (ffmpegReady) return
        synchronized(initLock) {
            if (ffmpegReady) return
            runCatching {
                FFmpeg.getInstance().init(context.applicationContext)
                ffmpegReady = true
            }.onFailure {
                Log.w(TAG, "FFmpeg init failed: ${it.javaClass.simpleName}")
            }
        }
    }

    /**
     * Checks GitHub releases for a newer stable yt-dlp at most once per 24h (unless [force] is true),
     * verifies SHA-256 against `SHA2-256SUMS`, and atomically swaps the binary.
     */
    fun updateYtDlpIfNeeded(context: Context, force: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        if (!force && now - lastUpdateCheckMs < UPDATE_INTERVAL_MS) return false
        synchronized(updateLock) {
            if (!force && System.currentTimeMillis() - lastUpdateCheckMs < UPDATE_INTERVAL_MS) return false
            lastUpdateCheckMs = System.currentTimeMillis()
            val app = context.applicationContext
            return try {
                ensureInit(app)
                val latest = MaglevYtDlpRelease.latest()
                val currentSha = MaglevYtDlpInstall.runningSha256(app)
                if (currentSha != null && currentSha.equals(latest.sha256, ignoreCase = true)) {
                    return true
                }
                val tmp = MaglevYtDlpInstall.downloadFile(app)
                val gotSha = MaglevYtDlpRelease.download(latest.tag, tmp)
                if (!gotSha.equals(latest.sha256, ignoreCase = true)) {
                    tmp.delete()
                    Log.w(TAG, "yt-dlp checksum mismatch for ${latest.tag}")
                    return false
                }
                val swapped = MaglevYtDlpInstall.swapVerified(app, latest.sha256)
                if (swapped) Log.i(TAG, "yt-dlp updated cleanly to ${latest.tag}")
                swapped
            } catch (t: Throwable) {
                Log.w(TAG, "yt-dlp self-update skipped: ${t.message}")
                false
            }
        }
    }

    /** Cancels any active resolve or download process started by this engine. */
    fun cancel() {
        cancelEpoch.incrementAndGet()
        cancelled.set(true)
        activeProcessId?.let { id ->
            runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
        }
    }

    /** Normalizes user input URLs consistently. */
    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        return if ("://" in trimmed) trimmed else "https://$trimmed"
    }

    /**
     * Resolves a media URL into Vimo's [VideoInfo] using Maglev's yt-dlp extraction pipeline.
     * Session cookies returned by yt-dlp are stored in [MaglevReadCookies] (RAM only).
     */
    suspend fun resolve(context: Context, rawUrl: String): VideoInfo = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val url = normalizeUrl(rawUrl)
        if (url.isBlank()) throw MaglevException(MaglevErrorCode.NOT_SUPPORTED, "Please enter a valid video link.")

        ensureInit(app)
        // Best-effort non-blocking check so bundled yt-dlp stays fresh without stalling failed networks.
        runCatching { updateYtDlpIfNeeded(app, force = false) }

        val startEpoch = cancelEpoch.get()
        val processId = RESOLVE_PROCESS_PREFIX + processSeq.incrementAndGet()
        activeProcessId = processId
        try {
            val json = MaglevYtDlpInstall.reading {
                val version = MaglevYtDlpInstall.installedVersion(app)
                val pluginDir = MaglevYtDlpInstall.pluginDir(app, version)
                val request = YoutubeDLRequest(url).apply {
                    addOption("-J")
                    addOption("--no-playlist")
                    addOption("--no-warnings")
                    addOption("--no-config")
                    addOption("--no-cache-dir")
                    addOption("--socket-timeout", "20")
                    if (pluginDir != null) {
                        addOption("--plugin-dirs", pluginDir.absolutePath)
                    }
                }
                val response = YoutubeDL.getInstance().execute(request, processId)
                response.out
            }
            if (json.isNullOrBlank()) {
                throw MaglevException(MaglevErrorCode.NO_VIDEO, "No downloadable media found at this link.")
            }
            parseVideoInfo(url, json)
        } catch (e: CancellationException) {
            throw e
        } catch (e: MaglevException) {
            throw e
        } catch (t: Throwable) {
            if (cancelEpoch.get() != startEpoch) {
                throw MaglevException(MaglevErrorCode.CANCELLED, "Cancelled.", t)
            }
            throw MaglevReaderFailure.classify(t, url) { MaglevJsEngine.works(app) }
        } finally {
            if (activeProcessId == processId) activeProcessId = null
        }
    }

    /**
     * Parses yt-dlp `-J` JSON into Vimo's [VideoInfo] while keeping per-format cookies
     * strictly inside [MaglevReadCookies].
     */
    internal fun parseVideoInfo(pageUrl: String, jsonText: String): VideoInfo {
        val root = JSONObject(jsonText)
        val entry = pickEntry(root)
        val id = entry.optString("id", "").trim()
        val title = entry.optString("title", "").trim().ifBlank { "video_${System.currentTimeMillis()}" }
        val author = entry.optString("uploader", "").ifBlank { entry.optString("channel", "") }.trim()
        val thumbnail = entry.optString("thumbnail", "").trim()
        val durationSec = entry.optDouble("duration", 0.0).takeIf { it > 0.0 && !it.isNaN() } ?: 0.0
        val source = entry.optString("extractor_key", "maglev").ifBlank { "maglev" }

        val cookieMap = HashMap<String, String>()
        val formats = ArrayList<VideoFormat>()
        val arr = entry.optJSONArray("formats") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val f = arr.optJSONObject(i) ?: continue
            val mediaUrl = f.optString("url", "").trim()
            if (mediaUrl.isBlank()) continue
            val protocol = f.optString("protocol", "").lowercase()
            // Skip unsupported fragment protocols; yt-dlp fallback can still handle them if needed.
            if (protocol.startsWith("rtmp") || protocol.startsWith("rtsp")) continue

            val ext = f.optString("ext", "mp4").lowercase().ifBlank { "mp4" }
            val vcodec = f.optString("vcodec", "none").trim()
            val acodec = f.optString("acodec", "none").trim()
            val hasVideo = vcodec.isNotBlank() && !vcodec.equals("none", ignoreCase = true)
            val hasAudio = acodec.isNotBlank() && !acodec.equals("none", ignoreCase = true)
            val width = f.optInt("width", 0).coerceAtLeast(0)
            val height = f.optInt("height", 0).coerceAtLeast(0)
            val fps = f.optDouble("fps", 0.0).takeIf { it > 0.0 && !it.isNaN() }?.toInt() ?: 0
            val tbrKbps = f.optDouble("tbr", 0.0).takeIf { it > 0.0 && !it.isNaN() } ?: 0.0
            val contentLength = f.optLong("filesize", -1L).takeIf { it > 0L }
                ?: f.optLong("filesize_approx", -1L).takeIf { it > 0L }
                ?: -1L

            val isHls = protocol.contains("m3u8") || mediaUrl.contains(".m3u8", ignoreCase = true)
            val kind = when {
                isHls -> MediaKind.HLS
                hasVideo && hasAudio -> MediaKind.MUXED
                hasVideo -> MediaKind.VIDEO_ONLY
                hasAudio -> MediaKind.AUDIO_ONLY
                else -> MediaKind.DIRECT_FILE
            }
            val transport = if (isHls) Transport.HLS else Transport.HTTP_RANGE
            val mime = mimeFor(ext, hasVideo, hasAudio, isHls)

            val headers = LinkedHashMap<String, String>()
            f.optJSONObject("http_headers")?.let { hdr ->
                val keys = hdr.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = hdr.optString(k, "")
                    if (k.isNotBlank() && v.isNotBlank()) headers[k] = v
                }
            }
            val cookieField = f.optString("cookies", "")
            if (cookieField.isNotBlank()) {
                cookieMap[mediaUrl] = cookieField
            }
            formats += VideoFormat(
                id = f.optString("format_id", i.toString()),
                url = mediaUrl,
                mime = mime,
                container = ext,
                qualityLabel = f.optString("format_note", ""),
                width = width,
                height = height,
                fps = fps,
                bitrate = (tbrKbps * 1000.0).toLong(),
                contentLength = contentLength,
                hasVideo = hasVideo,
                hasAudio = hasAudio,
                kind = kind,
                transport = transport,
                headers = headers,
            )
        }

        // Single-format fallback when top-level JSON carries a direct `url` without `formats`.
        if (formats.isEmpty()) {
            val directUrl = entry.optString("url", "").trim()
            if (directUrl.isNotBlank()) {
                val ext = entry.optString("ext", "mp4").lowercase().ifBlank { "mp4" }
                val isHls = directUrl.contains(".m3u8", ignoreCase = true)
                val headers = LinkedHashMap<String, String>()
                entry.optJSONObject("http_headers")?.let { hdr ->
                    val keys = hdr.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = hdr.optString(k, "")
                        if (k.isNotBlank() && v.isNotBlank()) headers[k] = v
                    }
                }
                val cookieField = entry.optString("cookies", "")
                if (cookieField.isNotBlank()) cookieMap[directUrl] = cookieField
                formats += VideoFormat(
                    id = "best",
                    url = directUrl,
                    mime = mimeFor(ext, hasVideo = true, hasAudio = true, isHls = isHls),
                    container = ext,
                    height = entry.optInt("height", 0).coerceAtLeast(0),
                    width = entry.optInt("width", 0).coerceAtLeast(0),
                    hasVideo = true,
                    hasAudio = true,
                    kind = if (isHls) MediaKind.HLS else MediaKind.MUXED,
                    transport = if (isHls) Transport.HLS else Transport.HTTP_RANGE,
                    headers = headers,
                )
            }
        }

        if (cookieMap.isNotEmpty()) {
            MaglevReadCookies.noteRead(cookieMap)
        }

        return VideoInfo(
            pageUrl = pageUrl,
            source = source,
            id = id,
            title = title,
            author = author,
            thumbnailUrl = thumbnail,
            durationMs = (durationSec * 1000.0).toLong(),
            formats = formats,
        )
    }

    /** Picks the best single-stream muxed format suitable for fast native download. */
    fun pickBestMuxedFormat(info: VideoInfo): VideoFormat? {
        return info.formats
            .filter { it.hasVideo && it.hasAudio && it.transport == Transport.HTTP_RANGE }
            .maxByOrNull { it.height * 1_000_000L + it.bitrate }
            ?: info.formats
                .filter { it.hasVideo && it.hasAudio && it.transport == Transport.HLS }
                .maxByOrNull { it.height * 1_000_000L + it.bitrate }
            ?: info.formats
                .filter { it.kind == MediaKind.DIRECT_FILE }
                .maxByOrNull { it.contentLength }
    }

    /**
     * Full Maglev download flow for [rawUrl]:
     * 1. Resolves metadata & stream URLs via Maglev yt-dlp pipeline.
     * 2. Downloads via Vimo's fast native HTTP Range / HLS downloader when a clean muxed stream exists
     *    (injecting `MaglevReadCookies` for signed CDN hosts).
     * 3. Falls back seamlessly to `yt-dlp` + bundled `FFmpeg` (merging `bv*+ba`) if only split streams exist
     *    or native fetch fails.
     * 4. Publishes atomically to `Download/Vimo` via MediaStore (`IS_PENDING`).
     */
    suspend fun download(
        context: Context,
        rawUrl: String,
        net: Net = Net(),
        onState: (DownloadState) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val url = normalizeUrl(rawUrl)
        cancelled.set(false)
        onState(DownloadState.Preparing(url))

        val work = File(app.cacheDir, "maglev_dl/${System.nanoTime()}").apply { mkdirs() }
        try {
            // Try Maglev fast resolve -> native SegmentDownloader/HlsDownloader first.
            val info = try {
                resolve(app, url)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            coroutineContext.ensureActive()
            if (cancelled.get()) {
                onState(DownloadState.Cancelled)
                return@withContext
            }

            val bestMuxed = info?.let { pickBestMuxedFormat(it) }
            if (info != null && bestMuxed != null) {
                val safeTitle = UrlKit.sanitizeFileName(info.title)
                val ext = if (bestMuxed.transport == Transport.HLS) "ts" else bestMuxed.container.ifBlank {
                    UrlKit.extensionFor(bestMuxed.mime, bestMuxed.url)
                }
                val dest = File(work, "$safeTitle.$ext")
                val mergedHeaders = LinkedHashMap<String, String>(bestMuxed.headers)
                if (mergedHeaders.keys.none { it.equals("Cookie", ignoreCase = true) }) {
                    MaglevReadCookies.cookieHeaderFor(bestMuxed.url)?.let { cookie ->
                        mergedHeaders["Cookie"] = cookie
                    }
                }
                val ua = mergedHeaders.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
                    ?: Net.MOBILE_UA
                // Remove duplicate User-Agent key so OkHttp doesn't send it twice.
                mergedHeaders.entries.removeAll { it.key.equals("User-Agent", ignoreCase = true) }

                var nativeError: Throwable? = null
                val downloaded = try {
                    if (bestMuxed.transport == Transport.HLS) {
                        HlsDownloader(net).download(
                            playlistUrl = bestMuxed.url,
                            dest = dest,
                            headers = mergedHeaders,
                            userAgent = ua,
                            onProgress = { bytesDone, bytesTotal, segDone, segTotal ->
                                onState(DownloadState.Running(bytesDone, bytesTotal, segDone, segTotal))
                            },
                        )
                    } else {
                        SegmentDownloader(net).download(
                            url = bestMuxed.url,
                            dest = dest,
                            headers = mergedHeaders,
                            userAgent = ua,
                            onProgress = { done, total, speed ->
                                onState(DownloadState.Running(done, total, 0, 0, speed))
                            },
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    nativeError = t
                    null
                }
                if (downloaded != null && downloaded.isFile && downloaded.length() > 0L) {
                    val published = publishToDownloads(app, downloaded, bestMuxed.mime)
                    onState(DownloadState.Done(published, downloaded.length()))
                    return@withContext
                }
                if (cancelled.get()) {
                    onState(DownloadState.Cancelled)
                    return@withContext
                }
                Log.w(TAG, "Native fast path failed (${nativeError?.message}); falling back to yt-dlp+FFmpeg")
            }

            // Fallback: yt-dlp + FFmpeg (handles split bv*+ba merging and exotic protocols).
            ensureInit(app)
            ensureFfmpeg(app)
            if (cancelled.get()) {
                onState(DownloadState.Cancelled)
                return@withContext
            }

            val processId = DOWNLOAD_PROCESS_PREFIX + processSeq.incrementAndGet()
            activeProcessId = processId
            try {
                MaglevYtDlpInstall.reading {
                    val version = MaglevYtDlpInstall.installedVersion(app)
                    val pluginDir = MaglevYtDlpInstall.pluginDir(app, version)
                    val request = YoutubeDLRequest(url).apply {
                        addOption("--no-playlist")
                        addOption("--no-warnings")
                        addOption("--no-config")
                        addOption("--socket-timeout", "20")
                        if (pluginDir != null) {
                            addOption("--plugin-dirs", pluginDir.absolutePath)
                        }
                        addOption("-f", "bv*[ext=mp4]+ba[ext=m4a]/b[ext=mp4]/bv*+ba/b")
                        addOption("--merge-output-format", "mp4")
                        addOption("-o", "${work.absolutePath}/%(title).80B.%(ext)s")
                    }
                    YoutubeDL.getInstance().execute(request, processId) { percent, _, _ ->
                        val scaled = (percent.coerceIn(0f, 100f) * 10f).toLong()
                        onState(DownloadState.Running(scaled, 1000L))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "yt-dlp path failed (${t.message}); trying a direct file download")
            } finally {
                if (activeProcessId == processId) activeProcessId = null
            }

            if (cancelled.get()) {
                onState(DownloadState.Cancelled)
                return@withContext
            }

            // A link that is not a media page — a zip, pdf, apk, image — is fetched as a plain file.
            val file =
                work.listFiles()
                    ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") && it.length() > 0L }
                    ?.maxByOrNull { it.length() }
                    ?: downloadDirect(app, url, work, net, onState)
                    ?: throw MaglevException(MaglevErrorCode.NO_VIDEO, "Download produced no playable file.")

            val size = file.length()
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "video/mp4"
            val published = publishToDownloads(app, file, mime)
            onState(DownloadState.Done(published, size))
        } catch (e: CancellationException) {
            onState(DownloadState.Cancelled)
        } catch (t: Throwable) {
            if (cancelled.get()) {
                onState(DownloadState.Cancelled)
            } else {
                val classified = if (t is MaglevException) t else MaglevReaderFailure.classify(t, url) { MaglevJsEngine.works(app) }
                onState(DownloadState.Failed(classified.message ?: "Download failed", classified))
            }
        } finally {
            work.deleteRecursively()
        }
    }

    /**
     * Downloads [url] as a plain file (no extractor): any link that is not a video page — zip,
     * pdf, apk, image, document — lands in `Download/Vimo` with the name the URL gives it.
     */
    private suspend fun downloadDirect(
        app: Context,
        url: String,
        work: File,
        net: Net,
        onState: (DownloadState) -> Unit,
    ): File? =
        try {
            val dest = File(work, UrlKit.sanitizeFileName(fileNameOf(url)))
            val downloaded =
                SegmentDownloader(net).download(
                    url = url,
                    dest = dest,
                    onProgress = { done, total, speed ->
                        onState(DownloadState.Running(done, total, 0, 0, speed))
                    },
                )
            downloaded.takeIf { it.isFile && it.length() > 0L }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Direct download failed: ${t.message}")
            null
        }

    /** The file name a URL points at, with an extension when the path carries one. */
    private fun fileNameOf(url: String): String {
        val path = url.substringBefore('?').substringBefore('#').trimEnd('/')
        val last = path.substringAfterLast('/').ifBlank { "download" }
        return if ('.' in last) last else "$last.bin"
    }

    /** Atomically publishes [file] into public `Download/Vimo/` (API 29+) or app-scoped Downloads (older). */
    internal fun publishToDownloads(context: Context, file: File, mimeHint: String? = null): String {
        val cleanName = UrlKit.sanitizeFileName(file.nameWithoutExtension) +
            if (file.extension.isNotBlank()) ".${file.extension.lowercase()}" else ".mp4"
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                "Vimo",
            ).apply { mkdirs() }
            return file.copyTo(File(dir, cleanName), overwrite = true).absolutePath
        }
        val mime = mimeHint?.substringBefore(';')?.takeIf { it.isNotBlank() }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
            ?: "video/mp4"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Vimo")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create MediaStore entry")
        return try {
            val stream = resolver.openOutputStream(uri) ?: error("Could not open output stream")
            stream.use { out -> FileInputStream(file).use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Download/Vimo/$cleanName"
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }

    private fun pickEntry(root: JSONObject): JSONObject {
        val entries = root.optJSONArray("entries")
        if (entries != null && entries.length() > 0) {
            for (i in 0 until entries.length()) {
                entries.optJSONObject(i)?.let { return it }
            }
        }
        return root
    }

    private fun mimeFor(ext: String, hasVideo: Boolean, hasAudio: Boolean, isHls: Boolean): String {
        if (isHls) return "application/vnd.apple.mpegurl"
        return when (ext.lowercase()) {
            "mp4", "m4v" -> if (hasVideo) "video/mp4" else "audio/mp4"
            "webm" -> if (hasVideo) "video/webm" else "audio/webm"
            "mkv" -> "video/x-matroska"
            "ts" -> "video/mp2t"
            "m4a", "aac" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "opus", "ogg" -> "audio/ogg"
            else -> if (hasVideo) "video/mp4" else if (hasAudio) "audio/mpeg" else "application/octet-stream"
        }
    }
}
