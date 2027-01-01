// language: Kotlin, file: SegmentDownloader.kt, target: Android (minSdk 26), Kotlin 2.x
package aos.vimo.engine.download

import aos.vimo.engine.core.Net
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

/**
 * Multi-connection HTTP downloader with Range splitting and per-part resume.
 *
 * Each connection owns a `.partN` file named after its byte range. On restart, the part
 * file length tells us where to resume from. If a server ignores `Range` and replies `200`,
 * we safely fail back to single-stream download rather than corrupting the part file.
 */
class SegmentDownloader(
    private val net: Net,
    private val maxConnections: Int = 8,
    private val minBytesForSegmentation: Long = 4L * 1024 * 1024,
) {
    /**
     * @param onProgress (bytesDone, bytesTotal, speedBytesPerSec)
     */
    suspend fun download(
        url: String,
        dest: File,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = Net.MOBILE_UA,
        onProgress: (Long, Long, Long) -> Unit = { _, _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        dest.parentFile?.mkdirs()
        val probe = try {
            net.probe(url, headers, userAgent)
        } catch (_: Throwable) {
            Net.Probe(-1L, false, "")
        }
        val total = probe.contentLength

        if (!probe.acceptsRanges || total < minBytesForSegmentation) {
            singleStream(url, dest, headers, userAgent, total, onProgress)
            return@withContext dest
        }

        val connections = maxConnections.coerceIn(1, 16)
        val chunk = total / connections
        val done = AtomicLong(0L)
        val partFiles = ArrayList<File>(connections)
        val partStarts = LongArray(connections)
        val partEnds = LongArray(connections)
        val partHave = LongArray(connections)

        for (i in 0 until connections) {
            val start = i * chunk
            val end = if (i == connections - 1) total - 1 else (i + 1) * chunk - 1
            partStarts[i] = start
            partEnds[i] = end
            val f = File(dest.parentFile, "${dest.name}.part$i")
            partFiles.add(f)
            val maxLen = end - start + 1
            val have = if (f.exists()) f.length().coerceAtMost(maxLen) else 0L
            partHave[i] = have
            done.addAndGet(have)
        }

        val startedAt = System.currentTimeMillis()
        val ticker: Job = launch {
            while (isActive) {
                val d = done.get().coerceAtMost(total)
                onProgress(d, total, speedOf(d, startedAt))
                delay(250)
            }
        }

        var fellBackToSingle = false
        try {
            coroutineScope {
                for (i in 0 until connections) {
                    launch(Dispatchers.IO) {
                        val start = partStarts[i]
                        val end = partEnds[i]
                        if (start + partHave[i] > end) return@launch
                        downloadRange(url, partFiles[i], start, end, headers, userAgent) { delta ->
                            done.addAndGet(delta)
                        }
                    }
                }
            }
        } catch (e: RangeIgnoredException) {
            // Server answered 200 instead of 206 during segmented download — clean parts & stream once.
            partFiles.forEach { it.delete() }
            fellBackToSingle = true
        } finally {
            ticker.cancel()
        }

        if (fellBackToSingle) {
            singleStream(url, dest, headers, userAgent, total, onProgress)
            return@withContext dest
        }

        val tmp = File(dest.parentFile, "${dest.name}.merge")
        try {
            FileOutputStream(tmp).use { out ->
                val buf = ByteArray(1 shl 16)
                for (f in partFiles) {
                    coroutineContext.ensureActive()
                    f.inputStream().use { input ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                        }
                    }
                }
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            partFiles.forEach { it.delete() }
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
        onProgress(total, total, speedOf(total, startedAt))
        dest
    }

    private class RangeIgnoredException : Exception("Server ignored Range header (HTTP 200)")

    private fun speedOf(done: Long, startedAt: Long): Long {
        val sec = ((System.currentTimeMillis() - startedAt) / 1000.0).coerceAtLeast(0.2)
        return (done / sec).toLong()
    }

    private suspend fun downloadRange(
        url: String,
        partFile: File,
        start: Long,
        end: Long,
        headers: Map<String, String>,
        userAgent: String,
        onDelta: (Long) -> Unit,
    ) {
        val expectedLen = end - start + 1
        var attempt = 0
        while (true) {
            coroutineContext.ensureActive()
            val already = if (partFile.exists()) partFile.length() else 0L
            if (already > expectedLen) {
                partFile.delete()
                onDelta(-already)
            }
            val current = if (partFile.exists()) partFile.length() else 0L
            val from = start + current
            if (from > end) return
            try {
                val req = Request.Builder().url(url)
                    .header("User-Agent", userAgent)
                    .header("Range", "bytes=$from-$end")
                    .apply { headers.forEach { (k, v) -> header(k, v) } }
                    .build()
                net.client.newCall(req).execute().use { resp ->
                    if (resp.code == 200) throw RangeIgnoredException()
                    if (resp.code != 206) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("empty body")
                    partFile.parentFile?.mkdirs()
                    FileOutputStream(partFile, current > 0L).use { out ->
                        val buf = ByteArray(1 shl 16)
                        body.byteStream().use { input ->
                            while (true) {
                                coroutineContext.ensureActive()
                                val n = input.read(buf)
                                if (n <= 0) break
                                out.write(buf, 0, n)
                                onDelta(n.toLong())
                            }
                        }
                    }
                }
                if (partFile.length() >= expectedLen) return
                error("short part: ${partFile.length()} < $expectedLen")
            } catch (e: CancellationException) {
                throw e
            } catch (e: RangeIgnoredException) {
                throw e
            } catch (t: Throwable) {
                attempt++
                if (attempt >= 5 || !coroutineContext.isActive) throw t
                delay(500L * attempt)
            }
        }
    }

    private suspend fun singleStream(
        url: String,
        dest: File,
        headers: Map<String, String>,
        userAgent: String,
        knownTotal: Long,
        onProgress: (Long, Long, Long) -> Unit,
    ) {
        val req = Request.Builder().url(url).header("User-Agent", userAgent)
            .apply { headers.forEach { (k, v) -> header(k, v) } }.build()
        net.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} for $url")
            val body = resp.body ?: error("empty body")
            val total = if (knownTotal > 0) knownTotal else body.contentLength()
            val startedAt = System.currentTimeMillis()
            var lastTick = 0L
            var done = 0L
            FileOutputStream(dest, false).use { out ->
                body.byteStream().use { input ->
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        done += n
                        val now = System.currentTimeMillis()
                        if (now - lastTick > 200) {
                            lastTick = now
                            onProgress(done, total, speedOf(done, startedAt))
                        }
                    }
                }
            }
            onProgress(done, if (total > 0) total else done, 0L)
        }
    }
}
