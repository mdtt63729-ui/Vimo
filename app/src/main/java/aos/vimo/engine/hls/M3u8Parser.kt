// language: Kotlin, file: M3u8Parser.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.hls

import java.net.URI

/**
 * Minimal HLS playlist model + parser covering the tags YouTube and MP4-hosted HLS use:
 * EXT-X-STREAM-INF (master playlists), EXT-X-KEY (AES-128), EXT-X-MAP (fMP4 init),
 * EXT-X-BYTERANGE (optional), EXTINF (segment duration).
 */
data class HlsKey(
    val method: String, // NONE | AES-128 | SAMPLE-AES (unsupported)
    val uri: String = "",
    val ivHex: String = "",
)

data class HlsMap(val uri: String, val byteRange: String = "")

data class HlsSegment(
    val url: String,
    val duration: Float = 0f,
    val sequence: Int = 0,
    val byteRange: Pair<Long, Long>? = null,
    val key: HlsKey? = null,
    val map: HlsMap? = null,
)

data class HlsVariant(val url: String, val bandwidth: Long, val resolution: String = "", val codecs: String = "")

data class HlsMediaPlaylist(
    val segments: List<HlsSegment>,
    val targetDuration: Int = 0,
    val mediaSequence: Int = 0,
    val endList: Boolean = true,
)

sealed interface HlsPlaylist {
    data class Master(val variants: List<HlsVariant>) : HlsPlaylist
    data class Media(val playlist: HlsMediaPlaylist) : HlsPlaylist
}

object M3u8Parser {

    fun parse(text: String, baseUrl: String): HlsPlaylist {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
            val variants = mutableListOf<HlsVariant>()
            var i = 0
            while (i < lines.size) {
                val line = lines[i]
                if (line.startsWith("#EXT-X-STREAM-INF:")) {
                    val attrs = parseAttrs(line.substringAfter("#EXT-X-STREAM-INF:"))
                    var j = i + 1
                    while (j < lines.size && lines[j].startsWith("#")) j++
                    if (j < lines.size) {
                        variants += HlsVariant(
                            url = resolve(baseUrl, lines[j]),
                            bandwidth = attrs["BANDWIDTH"]?.toLongOrNull() ?: 0L,
                            resolution = attrs["RESOLUTION"].orEmpty(),
                            codecs = attrs["CODECS"].orEmpty(),
                        )
                        i = j
                    }
                }
                i++
            }
            return HlsPlaylist.Master(variants)
        }
        return HlsPlaylist.Media(parseMedia(lines, baseUrl))
    }

    private fun parseMedia(lines: List<String>, baseUrl: String): HlsMediaPlaylist {
        val segments = mutableListOf<HlsSegment>()
        var targetDuration = 0
        var mediaSequence = 0
        var endList = false
        var currentKey: HlsKey? = null
        var currentMap: HlsMap? = null
        var pendingDuration = 0f
        var pendingRange: Pair<Long, Long>? = null
        var seq = 0
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            when {
                line.startsWith("#EXT-X-TARGETDURATION:") -> targetDuration = line.substringAfter(":").toIntOrNull() ?: 0
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSequence = line.substringAfter(":").toIntOrNull() ?: 0
                    seq = mediaSequence
                }
                line == "#EXT-X-ENDLIST" -> endList = true
                line.startsWith("#EXT-X-KEY:") -> {
                    val a = parseAttrs(line.substringAfter("#EXT-X-KEY:"))
                    currentKey = HlsKey(
                        method = a["METHOD"] ?: "NONE",
                        uri = a["URI"]?.let { resolve(baseUrl, it) }.orEmpty(),
                        ivHex = a["IV"]?.removePrefix("0x")?.removePrefix("0X").orEmpty(),
                    )
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val a = parseAttrs(line.substringAfter("#EXT-X-MAP:"))
                    currentMap = a["URI"]?.let { HlsMap(resolve(baseUrl, it), a["BYTERANGE"].orEmpty()) }
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    val v = line.substringAfter(":").split("@")
                    val len = v[0].toLongOrNull() ?: 0L
                    val off = v.getOrNull(1)?.toLongOrNull() ?: 0L
                    pendingRange = off to (off + len - 1)
                }
                line.startsWith("#EXTINF:") -> {
                    pendingDuration = line.substringAfter(":").substringBefore(",").toFloatOrNull() ?: 0f
                }
                line.startsWith("#") -> { /* ignore other tags */ }
                else -> {
                    segments += HlsSegment(
                        url = resolve(baseUrl, line),
                        duration = pendingDuration,
                        sequence = seq++,
                        byteRange = pendingRange,
                        key = currentKey,
                        map = currentMap,
                    )
                    pendingDuration = 0f
                    pendingRange = null
                }
            }
            i++
        }
        return HlsMediaPlaylist(segments, targetDuration, mediaSequence, endList)
    }

    /** Parses KEY=VALUE,KEY="VALUE,WITH,COMMA" attribute lists. */
    fun parseAttrs(s: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        var i = 0
        val n = s.length
        while (i < n) {
            while (i < n && (s[i] == ',' || s[i] == ' ')) i++
            val eq = s.indexOf('=', i)
            if (eq < 0 || eq >= n) break
            val key = s.substring(i, eq).trim().uppercase()
            i = eq + 1
            val value: String
            if (i < n && s[i] == '"') {
                i++
                val start = i
                while (i < n && s[i] != '"') i++
                value = s.substring(start, i)
                if (i < n) i++ // skip closing quote
            } else {
                val start = i
                while (i < n && s[i] != ',') i++
                value = s.substring(start, i).trim()
            }
            out[key] = value
        }
        return out
    }

    fun resolve(baseUrl: String, ref: String): String {
        if (ref.startsWith("http://") || ref.startsWith("https://")) return ref
        return try { URI(baseUrl).resolve(ref).toString() } catch (_: Exception) { ref }
    }
}
