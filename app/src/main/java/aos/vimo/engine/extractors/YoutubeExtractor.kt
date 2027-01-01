// language: Kotlin, file: YoutubeExtractor.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.extractors

import aos.vimo.engine.core.ExtractException
import aos.vimo.engine.core.Extractor
import aos.vimo.engine.core.MediaKind
import aos.vimo.engine.core.Net
import aos.vimo.engine.core.Transport
import aos.vimo.engine.core.UrlKit
import aos.vimo.engine.core.VideoFormat
import aos.vimo.engine.core.VideoInfo
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * YouTube extractor, modelled on the one shipped inside VidMate's extractor dex:
 * InnerTube `player` calls with a small pool of Android/iOS client profiles
 * (the same trick that avoids the WEB client's PO-token requirement).
 *
 * Clients tried in order; the first one that returns streamingData wins.
 * Direct URLs are used as-is; `signatureCipher` formats are solved with
 * [SignatureSolver] (reverse / splice / swap ops extracted from player JS).
 */
class YoutubeExtractor : Extractor {

    override val name = "youtube"

    private data class ClientProfile(
        val clientName: String,
        val clientVersion: String,
        val userAgent: String,
        val extra: Map<String, Any> = emptyMap(),
    )

    private val clients = listOf(
        ClientProfile(
            clientName = "ANDROID_VR",
            clientVersion = "1.73.24",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.73.24 (Linux; U; Android 12; en_US; Quest 3; Build/SQ3A.220605.009.A1) gzip",
            extra = mapOf(
                "androidSdkVersion" to 32, "osName" to "Android", "osVersion" to "12",
                "deviceMake" to "Oculus", "deviceModel" to "Quest 3",
            ),
        ),
        ClientProfile(
            clientName = "IOS",
            clientVersion = "21.09.3",
            userAgent = "com.google.ios.youtube/21.09.3 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)",
            extra = mapOf(
                "deviceMake" to "Apple", "deviceModel" to "iPhone16,2",
                "osName" to "iPhone", "osVersion" to "18.1.0.0",
            ),
        ),
        ClientProfile(
            clientName = "ANDROID_TESTSUITE",
            clientVersion = "1.9",
            userAgent = "com.google.android.apps.youtube.embeddedplayer.service/1.9 (Linux; U; Android 12; en_US)",
            extra = mapOf("androidSdkVersion" to 31, "osName" to "Android", "osVersion" to "12"),
        ),
    )

    override fun canHandle(url: String): Boolean {
        val h = UrlKit.hostOf(url)
        return h == "youtu.be" || h.endsWith("youtube.com") || h.endsWith("youtube-nocookie.com")
    }

    override suspend fun extract(url: String, net: Net): VideoInfo {
        val id = videoId(url) ?: throw ExtractException("No YouTube video id in $url")
        var lastError: String? = null
        for (client in clients) {
            try {
                val body = JSONObject().apply {
                    put("videoId", id)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                    put("context", JSONObject().apply {
                        put("client", JSONObject().apply {
                            put("clientName", client.clientName)
                            put("clientVersion", client.clientVersion)
                            put("hl", "en")
                            put("gl", "US")
                            put("utcOffsetMinutes", 0)
                            client.extra.forEach { (k, v) -> put(k, v) }
                        })
                    })
                }.toString()

                val page = net.postJson(
                    "https://youtubei.googleapis.com/youtubei/v1/player?key=$API_KEY&prettyPrint=false",
                    body,
                    headers = mapOf(
                        "User-Agent" to client.userAgent,
                        "X-YouTube-Client-Name" to clientNameToId(client.clientName).toString(),
                        "X-YouTube-Client-Version" to client.clientVersion,
                        "Origin" to "https://www.youtube.com",
                    ),
                    userAgent = client.userAgent,
                )
                val json = JSONObject(page.body)
                val status = json.optJSONObject("playabilityStatus")?.optString("status") ?: ""
                if (status != "OK") {
                    lastError = "playability=$status ${json.optJSONObject("playabilityStatus")?.optString("reason").orEmpty()}"
                    continue
                }
                val streaming = json.optJSONObject("streamingData") ?: continue
                val formats = parseFormats(streaming, json)
                if (formats.isEmpty()) { lastError = "empty streamingData"; continue }

                val details = json.optJSONObject("videoDetails")
                return VideoInfo(
                    pageUrl = url,
                    source = name,
                    id = id,
                    title = details?.optString("title").orEmpty(),
                    author = details?.optString("author").orEmpty(),
                    thumbnailUrl = details?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")?.let { arr ->
                        if (arr.length() > 0) arr.getJSONObject(arr.length() - 1).optString("url") else ""
                    }.orEmpty(),
                    durationMs = (details?.optLong("lengthSeconds") ?: 0L) * 1000L,
                    formats = formats,
                )
            } catch (t: Throwable) {
                lastError = t.message
            }
        }
        throw ExtractException("YouTube resolve failed for $id: ${lastError ?: "unknown"}")
    }

    private fun parseFormats(streaming: JSONObject, root: JSONObject): List<VideoFormat> {
        val playerJs = resolvePlayerJs(root)
        val out = mutableListOf<VideoFormat>()
        val arrays = listOf("formats", "adaptiveFormats")
        for (key in arrays) {
            val arr: JSONArray = streaming.optJSONArray(key) ?: continue
            for (i in 0 until arr.length()) {
                val f = arr.getJSONObject(i)
                val mime = f.optString("mimeType")
                val url = directUrl(f, playerJs)
                if (url.isNullOrBlank()) continue
                val hasVideo = mime.startsWith("video/")
                val hasAudio = mime.startsWith("audio/") || f.has("audioQuality") || f.optInt("audioChannels", 0) > 0
                val itag = f.optInt("itag")
                out += VideoFormat(
                    id = itag.toString(),
                    url = url,
                    mime = mime.substringBefore(";"),
                    container = mime.substringAfter(";").substringAfter("codecs=\"").substringAfter(".").substringBefore("\"").ifBlank { "mp4" },
                    qualityLabel = f.optString("qualityLabel").ifBlank { f.optString("quality") },
                    width = f.optInt("width"),
                    height = f.optInt("height"),
                    fps = f.optInt("fps"),
                    bitrate = f.optLong("bitrate"),
                    contentLength = f.optLong("contentLength", -1L),
                    hasVideo = hasVideo,
                    hasAudio = hasAudio,
                    kind = when {
                        hasVideo && hasAudio -> MediaKind.MUXED
                        hasVideo -> MediaKind.VIDEO_ONLY
                        else -> MediaKind.AUDIO_ONLY
                    },
                    transport = Transport.HTTP_RANGE,
                )
            }
        }
        // muxed first, then video-only highest quality first, audio last
        return out.sortedWith(
            compareBy<VideoFormat> { if (it.kind == MediaKind.MUXED) 0 else if (it.kind == MediaKind.VIDEO_ONLY) 1 else 2 }
                .thenByDescending { it.height * 1000 + it.bitrate / 10000 },
        )
    }

    private fun directUrl(f: JSONObject, playerJsUrl: String?): String? {
        f.optString("url").takeIf { it.isNotBlank() }?.let { return it }
        val cipher = f.optString("signatureCipher").ifBlank { f.optString("cipher") }
        if (cipher.isBlank()) return null
        val params = cipher.split("&").mapNotNull {
            val idx = it.indexOf('='); if (idx <= 0) null else it.substring(0, idx) to it.substring(idx + 1)
        }.toMap()
        val base = params["url"]?.let { java.net.URLDecoder.decode(it, "UTF-8") } ?: return null
        val s = params["s"]?.let { java.net.URLDecoder.decode(it, "UTF-8") }
        val sp = params["sp"] ?: "sig"
        if (s.isNullOrBlank() || playerJsUrl == null) return null
        val solved = SignatureSolver(playerJsUrl).solve(s) ?: return null
        return "$base&$sp=${java.net.URLEncoder.encode(solved, "UTF-8")}"
    }

    private fun resolvePlayerJs(root: JSONObject): String? {
        val path = root.optJSONObject("assets")?.optString("js")?.takeIf { it.isNotBlank() } ?: return null
        return if (path.startsWith("http")) path else "https://www.youtube.com$path"
    }

    private fun clientNameToId(name: String): Int = when (name) {
        "IOS" -> 5
        "ANDROID_VR" -> 28
        "ANDROID_TESTSUITE" -> 30
        "ANDROID" -> 3
        "WEB" -> 1
        "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> 85
        else -> 1
    }

    companion object {
        const val API_KEY = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w"
        private val ID_REGEX = Regex("""(?:v=|/shorts/|/embed/|/live/|/reel/|youtu\.be/)([A-Za-z0-9_-]{11})""")

        fun videoId(url: String): String? =
            ID_REGEX.find(url)?.groupValues?.get(1)
                ?: Regex("""^[A-Za-z0-9_-]{11}$""").takeIf { it.matches(url) }?.let { url }
    }
}

/**
 * Deciphers YouTube's `signatureCipher` by extracting the transform operations from
 * the player's base.js. Handles the classic three ops: reverse, splice and swap.
 * The URL is fetched once and cached per player JS path.
 */
class SignatureSolver(private val playerJsUrl: String) {

    private data class Op(val kind: String, val index: Int)

    private val ops: List<Op> by lazy { parseOps() }

    fun solve(signature: String): String? {
        if (ops.isEmpty()) return null
        val arr = signature.toMutableList()
        for (op in ops) {
            when (op.kind) {
                "reverse" -> arr.reverse()
                "splice" -> if (op.index in 0..arr.size) repeat(op.index) { arr.removeAt(0) }
                "swap" -> if (arr.isNotEmpty() && op.index < arr.size) {
                    val b = arr[0]; arr[0] = arr[op.index]; arr[op.index] = b
                }
                "unknown" -> return null
            }
        }
        return arr.joinToString("")
    }

    private fun parseOps(): List<Op> {
        val js = fetchPlayerJs() ?: return emptyList()
        // Find the decipher function body: contains split("") and a sequence of helper calls.
        val fnRegex = Regex("""(?:function\([A-Za-z0-9_$]+\)|\([A-Za-z0-9_$]+\)=>)\{([^{}]*split\(""\)[^{}]*)\}""")
        val body = fnRegex.find(js)?.groupValues?.get(1) ?: return emptyList()

        // Helper definitions: "reverse":function(a){a.reverse()} etc.
        val helperDefs = Regex(""""([A-Za-z0-9_$]+)":function\([^)]*\)\{([^}]*)\}""")
        val helperKinds = mutableMapOf<String, String>()
        for (m in helperDefs.findAll(js)) {
            val name = m.groupValues[1]
            val b = m.groupValues[2]
            helperKinds[name] = when {
                b.contains(".reverse()") -> "reverse"
                b.contains(".splice(") -> "splice"
                b.contains("var ") && b.contains("%") -> "swap"
                else -> "unknown"
            }
        }
        // Object literal that maps short var names to helpers: a.X=helperName; and calls a.X(a,...)
        val aliasToHelper = mutableMapOf<String, String>()
        Regex("""([A-Za-z0-9_$]+)\.([A-Za-z0-9_$]+)=([A-Za-z0-9_$]+)""").findAll(js).forEach { m ->
            val helper = m.groupValues[3]
            if (helperKinds.containsKey(helper)) aliasToHelper["${m.groupValues[1]}.${m.groupValues[2]}"] = helperKinds[helper]!!
        }
        val callRegex = Regex("""([A-Za-z0-9_$]+)\.([A-Za-z0-9_$]+)\([A-Za-z0-9_$]+(?:,(\d+))?\)""")
        val out = mutableListOf<Op>()
        for (m in callRegex.findAll(body)) {
            val key = "${m.groupValues[1]}.${m.groupValues[2]}"
            val kind = aliasToHelper[key] ?: continue
            val idx = m.groupValues.getOrNull(3)?.toIntOrNull() ?: 0
            out += Op(kind, idx)
        }
        if (out.isNotEmpty()) return out

        // Fallback: direct helper function names in body (pattern: helper(a,idx) or a.helper(a,idx)).
        val direct = Regex("""(?:[A-Za-z0-9_$]+\.)?([A-Za-z0-9_$]+)\([A-Za-z0-9_$]+(?:,(\d+))?\)""")
        for (m in direct.findAll(body)) {
            val kind = helperKinds[m.groupValues[1]] ?: continue
            out += Op(kind, m.groupValues.getOrNull(2)?.toIntOrNull() ?: 0)
        }
        return out
    }

    private fun fetchPlayerJs(): String? = cache[playerJsUrl] ?: try {
        val req = okhttp3.Request.Builder().url(playerJsUrl)
            .header("User-Agent", Net.DESKTOP_UA)
            .build()
        val fresh = Net().client
        fresh.newCall(req).execute().use { r -> r.body?.string() }
            ?.also { cache[playerJsUrl] = it }
    } catch (_: Throwable) {
        null
    }

    companion object {
        private val cache = ConcurrentHashMap<String, String>()
    }
}
