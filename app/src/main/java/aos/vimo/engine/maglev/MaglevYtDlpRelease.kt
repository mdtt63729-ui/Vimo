package aos.vimo.engine.maglev

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Fetches yt-dlp's latest stable release directly from GitHub release files (no API rate limit)
 * and verifies SHA-256 against `SHA2-256SUMS` before anything executes it.
 * Ported from Maglev's `com.maglev.engine.videosites.YtDlpRelease`.
 */
object MaglevYtDlpRelease {
    private const val LATEST_SUMS = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/SHA2-256SUMS"
    private const val TAG_BASE = "https://github.com/yt-dlp/yt-dlp/releases/download/"
    private const val CONNECT_MS = 15_000
    private const val READ_MS = 30_000
    private const val MAX_SUMS_BYTES = 64 * 1024
    const val MAX_FILE_BYTES = 64L * 1024 * 1024

    private val TAG_OK = Regex("^[0-9A-Za-z._-]{1,64}$")
    private val SUM_LINE = Regex("""^([0-9a-fA-F]{64})\s+\*?yt-dlp$""")

    class ReleaseException(val code: String, message: String) : Exception(message)

    data class Latest(val tag: String, val sha256: String)

    /** Resolves the newest stable tag and SHA-256 of its `yt-dlp` binary. */
    fun latest(): Latest {
        val first = open(LATEST_SUMS, follow = false)
        val location = try {
            val code = first.responseCode
            if (code !in 300..399) throw ReleaseException("HTTP", "GitHub answered $code.")
            first.getHeaderField("Location") ?: throw ReleaseException("HTTP", "GitHub didn't name the newest release.")
        } catch (e: IOException) {
            throw ReleaseException("NETWORK", "Couldn't reach GitHub.")
        } finally {
            first.disconnect()
        }
        val resolved = URL(URL(LATEST_SUMS), location).toString()
        val tag = Regex("""/releases/download/([^/]+)/SHA2-256SUMS$""").find(resolved)?.groupValues?.get(1)
        if (tag == null || !TAG_OK.matches(tag)) throw ReleaseException("HTTP", "GitHub named an unreadable release tag.")
        val text = readText("$TAG_BASE$tag/SHA2-256SUMS", MAX_SUMS_BYTES)
        val sum = text.lineSequence()
            .map { it.trim() }
            .mapNotNull { SUM_LINE.find(it)?.groupValues?.get(1) }
            .firstOrNull()
            ?: throw ReleaseException("NO_FILE", "The newest release has no yt-dlp file.")
        return Latest(tag, sum.lowercase())
    }

    /** Downloads `yt-dlp` for [tag] into [to] (fsynced) and returns its lowercase SHA-256 hex digest. */
    fun download(tag: String, to: File): String {
        if (!TAG_OK.matches(tag)) throw ReleaseException("HTTP", "Invalid release tag.")
        to.parentFile?.mkdirs()
        val conn = open("$TAG_BASE$tag/yt-dlp", follow = true)
        try {
            val code = conn.responseCode
            if (code != 200) throw ReleaseException("HTTP", "GitHub answered $code.")
            val length = conn.contentLengthLong
            if (length > MAX_FILE_BYTES) throw ReleaseException("TOO_BIG", "Download exceeds yt-dlp size limit.")
            val free = to.parentFile?.usableSpace ?: Long.MAX_VALUE
            if (length > 0 && free < length * 3) throw ReleaseException("NO_SPACE", "Storage full.")
            val md = MessageDigest.getInstance("SHA-256")
            var total = 0L
            conn.inputStream.use { input ->
                FileOutputStream(to).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_FILE_BYTES) throw ReleaseException("TOO_BIG", "Download exceeds yt-dlp size limit.")
                        md.update(buf, 0, n)
                        out.write(buf, 0, n)
                    }
                    out.flush()
                    out.fd.sync()
                }
            }
            return MaglevYtDlpInstall.hex(md.digest())
        } catch (e: ReleaseException) {
            to.delete()
            throw e
        } catch (e: IOException) {
            to.delete()
            val full = (e.message ?: "").contains("ENOSPC")
            throw ReleaseException(if (full) "NO_SPACE" else "NETWORK", if (full) "Storage full." else "Couldn't reach GitHub.")
        } finally {
            conn.disconnect()
        }
    }

    private fun readText(url: String, max: Int): String {
        val conn = open(url, follow = true)
        try {
            val code = conn.responseCode
            if (code != 200) throw ReleaseException("HTTP", "GitHub answered $code.")
            val bytes = conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > max) throw ReleaseException("HTTP", "GitHub sent an oversized sums file.")
                }
                out.toByteArray()
            }
            return bytes.toString(Charsets.UTF_8)
        } catch (e: ReleaseException) {
            throw e
        } catch (e: IOException) {
            throw ReleaseException("NETWORK", "Couldn't reach GitHub.")
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String, follow: Boolean): HttpURLConnection {
        val conn = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (_: IOException) {
            throw ReleaseException("NETWORK", "Couldn't reach GitHub.")
        }
        conn.connectTimeout = CONNECT_MS
        conn.readTimeout = READ_MS
        conn.instanceFollowRedirects = follow
        conn.useCaches = false
        conn.setRequestProperty("Accept", "*/*")
        return conn
    }
}
