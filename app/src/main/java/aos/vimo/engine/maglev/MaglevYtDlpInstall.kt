package aos.vimo.engine.maglev

import android.content.Context
import android.system.Os
import android.util.Log
import com.yausername.youtubedl_android.YoutubeDL
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.locks.ReentrantReadWriteLock
import java.util.zip.ZipInputStream

/**
 * Manages the `yt-dlp` binary on disk: atomic swap with backup/rollback, read/write lock
 * protecting active reads from mid-zipimport replacement, TLS plugin extraction, and
 * streaming version detection straight from `yt_dlp/version.py`.
 * Ported from Maglev's `com.maglev.engine.videosites.YtDlpInstall`.
 */
object MaglevYtDlpInstall {
    private const val TAG = "VimoMaglevInstall"
    private const val NEW = ".new"
    private const val PREV = ".prev"
    private const val PLUGIN_ASSET = "yt-dlp-plugins"
    private const val PLUGIN_DIR = "maglev-ytdlp-plugins"
    private const val STATUS_FILE = "maglev-ytdlp-status.json"
    private val FIRST_WITH_PLUGIN_DIRS = listOf(2025, 1, 1)

    private val lock = ReentrantReadWriteLock()
    private val pluginLock = Any()

    @Volatile
    private var versionCache: Triple<Long, Long, String?>? = null

    fun dir(context: Context): File =
        File(File(context.noBackupFilesDir, YoutubeDL.baseName), YoutubeDL.ytdlpDirName)

    fun file(context: Context): File = File(dir(context), YoutubeDL.ytdlpBin)
    fun downloadFile(context: Context): File = File(dir(context), YoutubeDL.ytdlpBin + NEW)
    private fun prevFile(context: Context): File = File(dir(context), YoutubeDL.ytdlpBin + PREV)
    private fun statusFile(context: Context): File = File(context.noBackupFilesDir, STATUS_FILE)

    /** Runs [block] holding the shared read lock so a binary swap cannot corrupt Python zipimport. */
    fun <T> reading(block: () -> T): T {
        val r = lock.readLock()
        r.lock()
        return try {
            block()
        } finally {
            r.unlock()
        }
    }

    /** Restores `.prev` if a previous update swap was interrupted, and cleans leftover `.new`. */
    fun recover(context: Context) {
        val w = lock.writeLock()
        w.lock()
        try {
            val newF = downloadFile(context)
            if (newF.exists()) newF.delete()
            val prev = prevFile(context)
            val live = file(context)
            if (prev.exists()) {
                try {
                    Os.rename(prev.absolutePath, live.absolutePath)
                    versionCache = null
                    Log.w(TAG, "Recovered previous yt-dlp binary after interrupted swap")
                } catch (t: Throwable) {
                    Log.w(TAG, "Could not restore previous yt-dlp: ${t.javaClass.simpleName}")
                }
            }
        } finally {
            w.unlock()
        }
    }

    /**
     * Atomically replaces the installed yt-dlp binary with [downloadFile].
     * Caller MUST have verified the SHA-256 checksum first.
     */
    fun swapVerified(context: Context, expectedSha256: String): Boolean {
        val w = lock.writeLock()
        if (!w.tryLock()) return false
        try {
            val newF = downloadFile(context)
            val live = file(context)
            val prev = prevFile(context)
            if (!newF.isFile) return false
            val got = sha256(newF)
            if (!got.equals(expectedSha256, ignoreCase = true)) {
                newF.delete()
                return false
            }
            newF.setReadable(true, false)
            newF.setExecutable(true, false)
            if (prev.exists()) prev.delete()
            if (live.exists()) {
                Os.rename(live.absolutePath, prev.absolutePath)
            }
            return try {
                Os.rename(newF.absolutePath, live.absolutePath)
                if (prev.exists()) prev.delete()
                versionCache = null
                writeLastSha(context, expectedSha256.lowercase())
                true
            } catch (t: Throwable) {
                Log.w(TAG, "Atomic swap failed, rolling back: ${t.javaClass.simpleName}")
                if (prev.exists()) {
                    runCatching { Os.rename(prev.absolutePath, live.absolutePath) }
                }
                newF.delete()
                false
            }
        } catch (t: Throwable) {
            Log.w(TAG, "swapVerified error: ${t.javaClass.simpleName}")
            return false
        } finally {
            w.unlock()
        }
    }

    /** Returns the installed yt-dlp `__version__` string, or null if absent/unreadable. */
    fun installedVersion(context: Context): String? = try {
        val f = file(context)
        if (!f.isFile) {
            null
        } else {
            val len = f.length()
            val mod = f.lastModified()
            val hit = versionCache
            if (hit != null && hit.first == len && hit.second == mod) {
                hit.third
            } else {
                val v = runCatching { f.inputStream().use { zipVersion(it) } }.getOrNull()
                versionCache = Triple(len, mod, v)
                v
            }
        }
    } catch (_: Throwable) {
        null
    }

    /** Reads `__version__` from `yt_dlp/version.py` inside a shebang-prefixed yt-dlp zip. */
    internal fun zipVersion(raw: InputStream): String? {
        val input = BufferedInputStream(raw, 8192)
        input.mark(4096)
        val head = ByteArray(4096)
        val n = input.read(head).coerceAtLeast(0)
        input.reset()
        var start = -1
        for (i in 0 until n - 3) {
            if (head[i] == 'P'.code.toByte() && head[i + 1] == 'K'.code.toByte() &&
                head[i + 2] == 3.toByte() && head[i + 3] == 4.toByte()
            ) {
                start = i
                break
            }
        }
        if (start < 0) return null
        var skipped = 0L
        while (skipped < start) {
            val s = input.skip(start - skipped)
            if (s <= 0) return null
            skipped += s
        }
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: return null
                if (entry.name == "yt_dlp/version.py") {
                    val text = zip.readBytes().toString(Charsets.UTF_8)
                    return Regex("""__version__\s*=\s*['"]([^'"]+)['"]""").find(text)?.groupValues?.get(1)
                }
            }
        }
    }

    /**
     * Copies Maglev's `maglev_tls.py` plugin from assets into `noBackupFilesDir` if changed
     * and returns the `--plugin-dirs` folder, or null if [version] is older than `2025.1.1`.
     */
    fun pluginDir(context: Context, version: String?): File? {
        val nums = version?.trim()?.split('.')?.take(3)
            ?.map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: return null }
            ?: return null
        if (nums.size < 3) return null
        for (i in 0 until 3) {
            if (nums[i] != FIRST_WITH_PLUGIN_DIRS[i]) {
                if (nums[i] < FIRST_WITH_PLUGIN_DIRS[i]) return null
                break
            }
        }
        return try {
            synchronized(pluginLock) {
                val root = File(context.noBackupFilesDir, PLUGIN_DIR)
                val rel = "maglev/yt_dlp_plugins/extractor/maglev_tls.py"
                val bytes = context.assets.open("$PLUGIN_ASSET/$rel").use { it.readBytes() }
                val target = File(root, rel)
                if (!target.isFile || !target.readBytes().contentEquals(bytes)) {
                    target.parentFile?.mkdirs()
                    target.writeBytes(bytes)
                }
                root
            }
        } catch (t: Throwable) {
            Log.w(TAG, "TLS plugin not placed: ${t.javaClass.simpleName}")
            null
        }
    }

    fun runningSha256(context: Context): String? = try {
        val f = file(context)
        if (f.isFile) sha256(f) else null
    } catch (_: Throwable) {
        null
    }

    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return hex(md.digest())
    }

    internal fun hex(bytes: ByteArray): String {
        val digits = "0123456789abcdef"
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = digits[v ushr 4]
            out[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(out)
    }

    private fun writeLastSha(context: Context, sha: String) {
        runCatching {
            statusFile(context).writeText("""{"installedSha":"$sha","updatedAt":${System.currentTimeMillis()}}""")
        }
    }
}
