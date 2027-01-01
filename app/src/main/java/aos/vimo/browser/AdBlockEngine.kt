package aos.vimo.browser

import android.content.Context
import java.util.Locale

/**
 * Ad blocking for the in-app browser, built from the same filter lists Cromite ships (EasyList):
 * host anchors (`||ads.example^`), plain substrings and wildcard patterns, plus the cosmetic
 * selectors that hide what the network rules cannot catch. Rules with `$options` are skipped, so
 * nothing is blocked outside the scope the list gave it.
 */
class AdBlockEngine private constructor(
    private val blockHosts: Set<String>,
    private val allowHosts: Set<String>,
    private val blockSubstrings: List<String>,
    private val allowSubstrings: List<String>,
    private val blockPatterns: List<Regex>,
    private val allowPatterns: List<Regex>,
    private val genericSelectors: List<String>,
    private val hostSelectors: Map<String, List<String>>,
) {
    /** True when [url] must not be fetched while [pageHost] is the page being viewed. */
    fun shouldBlock(
        url: String,
        pageHost: String,
    ): Boolean {
        val host = hostOf(url)
        if (host.isNotEmpty() && matchesHost(allowHosts, host)) return false
        if (allowSubstrings.any { url.contains(it, ignoreCase = true) }) return false
        if (allowPatterns.any { it.containsMatchIn(url) }) return false
        if (host.isNotEmpty() && matchesHost(blockHosts, host)) return true
        if (blockSubstrings.any { url.contains(it, ignoreCase = true) }) return true
        return blockPatterns.any { it.containsMatchIn(url) }
    }

    /** CSS that hides every cosmetic selector that applies to [host] (and its parent domains). */
    fun cosmeticCss(host: String): String {
        val selectors = ArrayList<String>(genericSelectors.size + 32)
        selectors.addAll(genericSelectors)
        var current = host.lowercase(Locale.ROOT)
        while (current.isNotEmpty()) {
            hostSelectors[current]?.let { selectors.addAll(it) }
            val dot = current.indexOf('.')
            if (dot < 0) break
            current = current.substring(dot + 1)
        }
        if (selectors.isEmpty()) return ""
        return selectors.joinToString(separator = ",") { "$it{display:none!important}" }
    }

    private fun matchesHost(
        set: Set<String>,
        host: String,
    ): Boolean {
        var current = host
        while (current.isNotEmpty()) {
            if (current in set) return true
            val dot = current.indexOf('.')
            if (dot < 0) break
            current = current.substring(dot + 1)
        }
        return false
    }

    companion object {
        private const val ASSET_DIR = "adblock"

        @Volatile
        private var instance: AdBlockEngine? = null

        fun get(context: Context): AdBlockEngine =
            instance ?: synchronized(this) {
                instance ?: parse(context.applicationContext).also { instance = it }
            }

        fun hostOf(url: String): String {
            val start = url.indexOf("://")
            if (start < 0) return ""
            val rest = url.substring(start + 3)
            val end = rest.indexOfAny(charArrayOf('/', '?', '#', ':'))
            return (if (end < 0) rest else rest.substring(0, end)).lowercase(Locale.ROOT)
        }

        private fun parse(context: Context): AdBlockEngine {
            val blockHosts = HashSet<String>()
            val allowHosts = HashSet<String>()
            val blockSubstrings = ArrayList<String>()
            val allowSubstrings = ArrayList<String>()
            val blockPatterns = ArrayList<Regex>()
            val allowPatterns = ArrayList<Regex>()
            val genericSelectors = ArrayList<String>()
            val hostSelectors = HashMap<String, MutableList<String>>()

            val files = context.assets.list(ASSET_DIR)?.filter { it.endsWith(".txt") }.orEmpty()
            for (file in files) {
                context.assets.open("$ASSET_DIR/$file").bufferedReader().useLines { lines ->
                    lines.forEach { raw ->
                        val line = raw.trim()
                        if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) return@forEach
                        if (line.contains("#@#") || line.contains("#?#") || line.contains("#$#")) return@forEach
                        val cosmetic = line.indexOf("##")
                        if (cosmetic >= 0) {
                            val domains = line.substring(0, cosmetic)
                            val selector = line.substring(cosmetic + 2).trim()
                            if (selector.isEmpty() || selector.contains(":has-text") || selector.contains(":xpath")) return@forEach
                            if (domains.isEmpty()) {
                                genericSelectors.add(selector)
                            } else {
                                domains.split(',').forEach { domain ->
                                    val d = domain.trim().lowercase(Locale.ROOT)
                                    if (d.isNotEmpty() && !d.startsWith("~")) {
                                        hostSelectors.getOrPut(d) { ArrayList() }.add(selector)
                                    }
                                }
                            }
                            return@forEach
                        }
                        if (line.contains('$')) return@forEach
                        val allow = line.startsWith("@@")
                        val pattern = if (allow) line.substring(2) else line
                        if (pattern.isEmpty()) return@forEach
                        when {
                            pattern.startsWith("||") && pattern.endsWith("^") && pattern.none { it == '*' || it == '/' } -> {
                                val host = pattern.substring(2, pattern.length - 1).lowercase(Locale.ROOT)
                                if (allow) allowHosts.add(host) else blockHosts.add(host)
                            }
                            pattern.none { it == '*' || it == '^' || it == '|' } -> {
                                if (allow) allowSubstrings.add(pattern) else blockSubstrings.add(pattern)
                            }
                            else -> {
                                val regex = toRegex(pattern) ?: return@forEach
                                if (allow) allowPatterns.add(regex) else blockPatterns.add(regex)
                            }
                        }
                    }
                }
            }
            return AdBlockEngine(
                blockHosts = blockHosts,
                allowHosts = allowHosts,
                blockSubstrings = blockSubstrings,
                allowSubstrings = allowSubstrings,
                blockPatterns = blockPatterns,
                allowPatterns = allowPatterns,
                genericSelectors = genericSelectors,
                hostSelectors = hostSelectors,
            )
        }

        /** `||a.com^`, `|http://x`, `banner*`, trailing `|` — the Adblock Plus syntax, as a regex. */
        private fun toRegex(pattern: String): Regex? {
            val out = StringBuilder()
            var index = 0
            if (pattern.startsWith("||")) {
                out.append("^[a-z]+://([^/]*\\.)?")
                index = 2
            } else if (pattern.startsWith("|")) {
                out.append('^')
                index = 1
            }
            val end = if (pattern.endsWith("|")) pattern.length - 1 else pattern.length
            while (index < end) {
                when (val ch = pattern[index]) {
                    '*' -> out.append(".*")
                    '^' -> out.append("(?:[^A-Za-z0-9_\\-.%]|$)")
                    else -> out.append(Regex.escape(ch.toString()))
                }
                index++
            }
            if (pattern.endsWith("|")) out.append('$')
            return runCatching { Regex(out.toString(), RegexOption.IGNORE_CASE) }.getOrNull()
        }
    }
}
