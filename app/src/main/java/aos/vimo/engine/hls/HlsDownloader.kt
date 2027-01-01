// language: Kotlin, file: HlsDownloader.kt, target: Android (minSdk 26), Kotlin 2.x
package aos.vimo.engine.hls

import aos.vimo.engine.core.Net
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.coroutineContext

/**
 * HLS / m3u8 downloader.
 *
 *  - Master playlist -> highest BANDWIDTH variant
 *  - AES-128 segments: key fetched once, CBC decrypt with explicit IV or media-sequence IV
 *  - EXT-X-MAP init segment streamed first (fMP4), then every segment concatenated in order
 *  - Up to [parallelism] segment fetches with cancellation-safe retries
 */
class HlsDownloader(
    private val net: Net,
    private val parallelism: Int = 6,
) {
    suspend fun download(
        playlistUrl: String,
        dest: File,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = Net.MOBILE_UA,
        onProgress: (bytesDone: Long, bytesTotal: Long, segDone: Int, segTotal: Int) -> Unit = { _, _, _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        dest.parentFile?.mkdirs()
        val media = fetchMediaPlaylist(playlistUrl, headers, userAgent)

        if (media.segments.isEmpty()) error("HLS playlist has no segments: $playlistUrl")

        // Resolve keys once per URI.
        val keyCache = HashMap<String, ByteArray>()
        suspend fun keyFor(k: HlsKey): ByteArray {
            if (k.method.equals("NONE", true) || k.uri.isBlank()) return ByteArray(0)
            synchronized(keyCache) { keyCache[k.uri]?.let { return it } }
            val bytes = fetchBytes(k.uri, headers, userAgent)
            synchronized(keyCache) { keyCache[k.uri] = bytes }
            return bytes
        }

        // Pre-fetch keys so segment coroutines don't race.
        media.segments.mapNotNull { it.key }.filter { it.uri.isNotBlank() }.distinctBy { it.uri }.forEach { keyFor(it) }

        val total = media.segments.size
        val done = AtomicLong(0)
        val bytes = AtomicLong(0)
        val sem = Semaphore(parallelism.coerceIn(1, 16))
        val dirId = shortHash("${dest.absolutePath}|$playlistUrl")
        val tmpDir = File(dest.parentFile, ".hls_$dirId")
        tmpDir.mkdirs()

        // Write init map first (same for all segments in a variant).
        val mapSeg = media.segments.firstOrNull { it.map != null }?.map
        val initFile = mapSeg?.let { m ->
            val f = File(tmpDir, "init.mp4")
            fetchBytes(m.uri, headers, userAgent).also { f.writeBytes(it) }
            f
        }

        try {
            coroutineScope {
                media.segments.map { seg ->
                    async(Dispatchers.IO) {
                        sem.withPermit {
                            coroutineContext.ensureActive()
                            val f = File(tmpDir, "seg_${seg.sequence.toString().padStart(6, '0')}.bin")
                            if (!f.exists() || f.length() == 0L) {
                                var raw = fetchBytes(seg.url, headers, userAgent, seg.byteRange)
                                val key = seg.key
                                if (key != null && key.method.equals("AES-128", true) && key.uri.isNotBlank()) {
                                    raw = decryptAes128(raw, keyFor(key), ivFor(key, seg.sequence))
                                }
                                f.writeBytes(raw)
                            }
                            val b = bytes.addAndGet(f.length())
                            val d = done.incrementAndGet()
                            onProgress(b, 0L, d.toInt(), total)
                            f
                        }
                    }
                }.awaitAll()
            }
        } catch (t: Throwable) {
            tmpDir.deleteRecursively()
            throw t
        }

        // Merge in sequence order using streaming copy to avoid OOM.
        val outFile = File(dest.parentFile, "${dest.name}.m3u8merge")
        try {
            FileOutputStream(outFile).use { out ->
                initFile?.let { init ->
                    if (init.exists()) init.inputStream().use { it.copyTo(out, 1 shl 16) }
                }
                for (seg in media.segments.sortedBy { it.sequence }) {
                    coroutineContext.ensureActive()
                    val f = File(tmpDir, "seg_${seg.sequence.toString().padStart(6, '0')}.bin")
                    if (f.exists()) f.inputStream().use { it.copyTo(out, 1 shl 16) }
                }
            }
            if (dest.exists()) dest.delete()
            if (!outFile.renameTo(dest)) {
                outFile.copyTo(dest, overwrite = true)
                outFile.delete()
            }
        } catch (t: Throwable) {
            outFile.delete()
            throw t
        } finally {
            tmpDir.deleteRecursively()
        }
        dest
    }

    private suspend fun fetchMediaPlaylist(url: String, headers: Map<String, String>, ua: String): HlsMediaPlaylist {
        var text = fetchText(url, headers, ua)
        var base = url
        var playlist = M3u8Parser.parse(text, base)
        if (playlist is HlsPlaylist.Master) {
            val best = playlist.variants.maxByOrNull { it.bandwidth } ?: error("Empty master playlist: $url")
            base = best.url
            text = fetchText(base, headers, ua)
            playlist = M3u8Parser.parse(text, base)
        }
        return (playlist as? HlsPlaylist.Media)?.playlist ?: error("Playlist is not a media playlist: $url")
    }

    private suspend fun fetchText(
        url: String,
        headers: Map<String, String>,
        ua: String,
        range: Pair<Long, Long>? = null,
    ): String {
        var attempt = 0
        while (true) {
            coroutineContext.ensureActive()
            try {
                val req = Request.Builder().url(url).header("User-Agent", ua)
                    .apply {
                        headers.forEach { (k, v) -> header(k, v) }
                        if (range != null) header("Range", "bytes=${range.first}-${range.second}")
                    }.build()
                net.client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) error("HTTP ${r.code} $url")
                    return r.body?.string() ?: error("empty body $url")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                attempt++
                if (attempt >= 4) throw t
                delay(300L * attempt)
            }
        }
    }

    private suspend fun fetchBytes(
        url: String,
        headers: Map<String, String>,
        ua: String,
        range: Pair<Long, Long>? = null,
    ): ByteArray {
        var attempt = 0
        while (true) {
            coroutineContext.ensureActive()
            try {
                val req = Request.Builder().url(url).header("User-Agent", ua)
                    .apply {
                        headers.forEach { (k, v) -> header(k, v) }
                        if (range != null) header("Range", "bytes=${range.first}-${range.second}")
                    }.build()
                net.client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) error("HTTP ${r.code} $url")
                    return r.body?.bytes() ?: error("empty body $url")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                attempt++
                if (attempt >= 4) throw t
                delay(300L * attempt)
            }
        }
    }

    private fun ivFor(key: HlsKey, sequence: Int): ByteArray {
        if (key.ivHex.length >= 32) {
            val hex = key.ivHex.padStart(32, '0').take(32)
            return ByteArray(16) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
        }
        val iv = ByteArray(16)
        var seq = sequence.toLong()
        for (i in 15 downTo 12) {
            iv[i] = (seq and 0xFF).toByte()
            seq = seq shr 8
        }
        return iv
    }

    private fun decryptAes128(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(data)
    }

    private fun shortHash(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }
}
