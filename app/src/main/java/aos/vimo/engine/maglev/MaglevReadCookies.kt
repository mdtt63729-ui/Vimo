package aos.vimo.engine.maglev

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * In-memory cookie store for cookies yt-dlp collected while reading a media page.
 * Ported from Maglev's `com.maglev.engine.videosites.ReadCookies`.
 *
 * Some CDNs (e.g. TikTok `tt_chain_token`) sign media URLs against the session cookie
 * that resolved the page and answer 403 without it. Cookies stay strictly in RAM (never
 * written to disk, never logged) and are scoped to the exact host / parent domain,
 * respecting `Secure`, `Expires`, and `Max-Age`.
 */
object MaglevReadCookies {
    /** Longer than typical signed CDN links live, short enough to drop stale sessions. */
    private const val TTL_MS = 6L * 60 * 60 * 1000

    /** Reads retained in LRU order so batch/playlist resolves do not evict earlier links. */
    private const val MAX_READS = 64

    /** One `Cookie` header value scoped to [host] (exact host or dotless parent domain). */
    data class HostCookie(val host: String, val cookie: String, val secure: Boolean = false)

    private class Entry(val links: Map<String, List<HostCookie>>, val at: Long)

    private var nextRead = 0L
    private val byRead = object : LinkedHashMap<Long, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Entry>?): Boolean = size > MAX_READS
    }

    /**
     * Records cookies per media link (URL -> yt-dlp `cookies` field).
     * Returns true if at least one usable cookie was stored.
     */
    fun noteRead(fields: Map<String, String>, nowMs: Long = System.currentTimeMillis()): Boolean {
        val links = HashMap<String, List<HostCookie>>()
        for ((link, field) in fields) {
            if (field.isBlank()) continue
            val cookies = parse(field, link, nowMs / 1000)
            if (cookies.isNotEmpty()) links[link] = cookies
        }
        if (links.isEmpty()) return false
        synchronized(byRead) { byRead[nextRead++] = Entry(links, nowMs) }
        return true
    }

    /** Returns the cookies recorded by the newest unexpired read matching [link]. */
    fun forLink(link: String, nowMs: Long = System.currentTimeMillis()): List<HostCookie> {
        synchronized(byRead) {
            byRead.entries.removeAll { nowMs - it.value.at > TTL_MS }
            val key = byRead.entries
                .filter { it.value.links.containsKey(link) }
                .maxOfOrNull { it.key }
                ?: return emptyList()
            return byRead[key]?.links?.get(link) ?: emptyList()
        }
    }

    /**
     * Returns a single RFC 6265 `Cookie` header string for [targetUrl] combining any stored
     * cookies whose host/domain matches [targetUrl] (never sending `Secure` cookies over HTTP).
     */
    fun cookieHeaderFor(targetUrl: String, sourceLink: String = targetUrl, nowMs: Long = System.currentTimeMillis()): String? {
        val host = hostOf(targetUrl) ?: return null
        val isHttps = targetUrl.trim().startsWith("https://", ignoreCase = true)
        val candidates = forLink(sourceLink, nowMs)
            .ifEmpty { if (sourceLink != targetUrl) forLink(targetUrl, nowMs) else emptyList() }
        if (candidates.isEmpty()) return null

        val matching = candidates.filter { c ->
            (host == c.host || host.endsWith(".${c.host}")) && (!c.secure || isHttps)
        }
        if (matching.isEmpty()) return null
        // Longest host match wins on duplicate cookie names.
        val byName = LinkedHashMap<String, String>()
        for (c in matching.sortedByDescending { it.host.length }) {
            for (pair in c.cookie.split("; ")) {
                val eq = pair.indexOf('=')
                if (eq <= 0) continue
                val name = pair.substring(0, eq)
                val value = pair.substring(eq + 1)
                if (!byName.containsKey(name)) byName[name] = value
            }
        }
        return if (byName.isEmpty()) null else byName.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    /** Clears all stored cookies. */
    fun clear() = synchronized(byRead) { byRead.clear() }

    private val ATTRS = setOf("Domain", "Path", "Expires", "Max-Age", "Version")

    private class Parsed(val name: String, val value: String) {
        var domain: String? = null
        var wide = false
        var secure = false
        var expires: Long? = null
        var maxAge: Long? = null
        val attrs = HashSet<String>()
    }

    internal fun parse(field: String, link: String, nowSec: Long): List<HostCookie> {
        val host = hostOf(link) ?: return emptyList()
        val https = link.trim().startsWith("https://", ignoreCase = true)
        val all = ArrayList<Parsed>()
        for (raw in field.split(';')) {
            val part = raw.trim()
            if (part.isEmpty()) continue
            val eq = part.indexOf('=')
            val key = (if (eq < 0) part else part.substring(0, eq)).trim()
            val lower = key.lowercase(Locale.US)
            val cur = all.lastOrNull()
            if (eq < 0) {
                if (lower == "secure") cur?.secure = true
                continue
            }
            val v = part.substring(eq + 1).trim()
            if (cur != null && key in ATTRS && cur.attrs.add(key)) {
                when (key) {
                    "Domain" -> {
                        cur.wide = v.startsWith('.')
                        cur.domain = v.trimStart('.').lowercase(Locale.US).trimEnd('.').ifEmpty { null }
                    }
                    "Expires" -> cur.expires = expiresOf(v)
                    "Max-Age" -> cur.maxAge = v.toLongOrNull()
                }
                continue
            }
            if (key.isEmpty()) continue
            all += Parsed(key, unquote(v))
        }
        val ok = all.filter { c ->
            val d = c.domain ?: host
            val until = c.maxAge?.let { if (it <= 0) Long.MIN_VALUE else nowSec + it } ?: c.expires
            validName(c.name) && validValue(c.value) &&
                (if (c.wide) inDomain(host, d) else host == d) &&
                (until == null || until > nowSec) &&
                (!c.secure || https)
        }
        if (ok.isEmpty()) return emptyList()

        fun header(list: List<Parsed>): String {
            val byName = LinkedHashMap<String, String>()
            for (c in list) byName[c.name] = c.value
            return byName.entries.joinToString("; ") { "${it.key}=${it.value}" }
        }

        val out = ArrayList<HostCookie>()
        out += HostCookie(host, header(ok), ok.any { it.secure })
        val domains = ok.filter { it.wide }.mapNotNull { it.domain }.filter { it != host }.distinct()
        for (d in domains) {
            val forD = ok.filter { c -> c.wide && c.domain?.let { dom -> inDomain(d, dom) } == true }
            if (forD.isNotEmpty()) out += HostCookie(d, header(forD), forD.any { it.secure })
        }
        return out
    }

    internal fun expiresOf(v: String): Long? {
        val s = v.trim().removeSurrounding("\"")
        s.toLongOrNull()?.let { return it }
        s.toDoubleOrNull()?.let { return it.toLong() }
        for (p in DATE_PATTERNS) {
            val f = SimpleDateFormat(p, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("GMT")
                isLenient = false
            }
            val pos = ParsePosition(0)
            val d = f.parse(s, pos) ?: continue
            if (pos.index == s.length) return d.time / 1000
        }
        return null
    }

    private val DATE_PATTERNS = listOf(
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, dd-MMM-yyyy HH:mm:ss zzz",
        "EEEE, dd-MMM-yy HH:mm:ss zzz",
        "EEE, dd-MMM-yy HH:mm:ss zzz",
        "EEE MMM d HH:mm:ss yyyy",
    )

    internal fun unquote(v: String): String {
        if (v.length < 2 || !v.startsWith('"') || !v.endsWith('"')) return v
        val s = v.substring(1, v.length - 1)
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '\\' && i + 1 < s.length) {
                val oct = if (i + 3 < s.length) s.substring(i + 1, i + 4) else ""
                if (oct.length == 3 && oct.all { it in '0'..'7' }) {
                    sb.append(oct.toInt(8).toChar())
                    i += 4
                } else {
                    sb.append(s[i + 1])
                    i += 2
                }
                continue
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }

    private fun validName(n: String) = n.isNotEmpty() && n.all { it.code in 0x21..0x7e && it != '=' && it != ';' && it != ',' }
    private fun validValue(v: String) = v.all { it.code in 0x20..0x7e && it != ';' }

    private fun inDomain(host: String, domain: String): Boolean {
        val d = domain.lowercase(Locale.US)
        return host == d || host.endsWith(".$d")
    }

    private val HOST = Regex("^[A-Za-z][A-Za-z0-9+.-]*://(?:[^/?#@]*@)?([^/?#:]+)")

    internal fun hostOf(link: String): String? =
        HOST.find(link.trim())?.groupValues?.get(1)?.lowercase(Locale.US)?.trimEnd('.')?.ifEmpty { null }
}
