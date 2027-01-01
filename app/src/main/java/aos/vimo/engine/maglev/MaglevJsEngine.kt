package aos.vimo.engine.maglev

import android.content.Context
import android.util.Log
import java.io.File

/**
 * Probes the QuickJS JavaScript engine (`libqjs.so`) bundled by `youtubedl-android`
 * so YouTube signature/"n" challenges are diagnosed accurately.
 * Ported from Maglev's `com.maglev.engine.videosites.JsEngine`.
 */
object MaglevJsEngine {
    private const val TAG = "VimoMaglevJsEngine"
    private const val LIB = "libqjs.so"
    private const val PROBE_MS = 3000L
    private const val PROBE_MAX_CHARS = 4096

    /** First yt-dlp release supporting `--js-runtimes`. */
    private val FIRST_WITH_OPTION = listOf(2025, 11, 12)

    private val VERSION_LINE = Regex("""(?m)^QuickJS(?:-ng)?\s+version\s+\S+""")

    @Volatile
    private var cachedAnswer: Boolean? = null
    private val lock = Any()

    /** Returns the executable `libqjs.so` file if present, or null. */
    fun file(context: Context): File? = try {
        val dir = context.applicationInfo.nativeLibraryDir
        if (dir == null) null else File(dir, LIB).takeIf { it.isFile && it.canExecute() }
    } catch (_: Throwable) {
        null
    }

    /**
     * Checks whether `libqjs.so --help` runs and prints a QuickJS version line within [PROBE_MS].
     * Always call off the main thread. If [early] is true, only a positive result is cached.
     */
    fun works(context: Context, early: Boolean = false): Boolean {
        cachedAnswer?.let { return it }
        synchronized(lock) {
            cachedAnswer?.let { return it }
            val f = file(context)
            val ok = f != null && probe(f)
            if (!ok) {
                Log.w(TAG, if (f == null) "libqjs.so missing or not executable" else "libqjs.so --help did not print version line")
            }
            if (ok || !early) {
                cachedAnswer = ok
            }
            return ok
        }
    }

    /** Returns true if yt-dlp [version] supports `--js-runtimes`. */
    fun knowsOption(version: String?): Boolean {
        val parts = version?.trim()?.split('.') ?: return false
        if (parts.size < 3) return false
        val nums = parts.take(3).map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: return false }
        for (i in 0 until 3) {
            if (nums[i] != FIRST_WITH_OPTION[i]) return nums[i] > FIRST_WITH_OPTION[i]
        }
        return true
    }

    fun used(context: Context, ytDlpVersion: String?): Boolean = knowsOption(ytDlpVersion) && works(context)

    internal fun looksLikeQuickJs(help: String?): Boolean = help != null && VERSION_LINE.containsMatchIn(help)

    private fun probe(f: File): Boolean = try {
        // qjs --help exits 1, so only stdout/stderr text matters.
        val p = ProcessBuilder(f.absolutePath, "--help").redirectErrorStream(true).start()
        p.outputStream.close()
        val out = StringBuilder()
        val reader = Thread {
            try {
                p.inputStream.bufferedReader().use { r ->
                    val buf = CharArray(1024)
                    while (true) {
                        val n = r.read(buf)
                        if (n < 0) break
                        synchronized(out) {
                            if (out.length < PROBE_MAX_CHARS) {
                                out.append(buf, 0, minOf(n, PROBE_MAX_CHARS - out.length))
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        reader.isDaemon = true
        reader.start()
        reader.join(PROBE_MS)
        if (reader.isAlive) {
            p.destroy()
            false
        } else {
            looksLikeQuickJs(synchronized(out) { out.toString() })
        }
    } catch (_: Throwable) {
        false
    }
}
