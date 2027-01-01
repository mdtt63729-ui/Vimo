// language: Kotlin, file: Network.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.core

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Per-thread-free, in-memory cookie jar. Good enough for one resolve session. */
class MemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val list = store.getOrPut(url.host) { mutableListOf() }
        synchronized(list) {
            cookies.forEach { c -> list.removeAll { it.name == c.name && it.path == c.path }; list.add(c) }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        store[url.host]?.filter { it.matches(url) } ?: emptyList()
}

/**
 * Thin OkHttp facade shared by every extractor and downloader.
 * OkHttp transparently decodes gzip/br bodies, so extractors always see plain bytes/text.
 */
class Net(
    val client: OkHttpClient = defaultClient(),
) {
    companion object {
        const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        const val IOS_UA =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.6 Mobile/15E148 Safari/604.1"

        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .cookieJar(MemoryCookieJar())
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    data class Page(val body: String, val finalUrl: String, val code: Int)

    fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = MOBILE_UA,
        maxBytes: Long = 12L * 1024 * 1024,
    ): Page {
        val req = Request.Builder().url(url).header("User-Agent", userAgent).apply {
            headers.forEach { (k, v) -> header(k, v) }
        }.build()
        client.newCall(req).execute().use { r ->
            val body = r.peekBody(maxBytes).string()
            return Page(body, r.request.url.toString(), r.code)
        }
    }

    fun postJson(
        url: String,
        json: String,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = MOBILE_UA,
        maxBytes: Long = 12L * 1024 * 1024,
    ): Page {
        val req = Request.Builder().url(url)
            .header("User-Agent", userAgent)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .post(json.toRequestBody(JSON))
            .build()
        client.newCall(req).execute().use { r ->
            val body = r.peekBody(maxBytes).string()
            return Page(body, r.request.url.toString(), r.code)
        }
    }

    fun postForm(
        url: String,
        fields: Map<String, String>,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = MOBILE_UA,
    ): Page {
        val form = FormBody.Builder().apply { fields.forEach { (k, v) -> add(k, v) } }.build()
        val req = Request.Builder().url(url).header("User-Agent", userAgent)
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .post(form).build()
        client.newCall(req).execute().use { r ->
            return Page(r.peekBody(12L * 1024 * 1024).string(), r.request.url.toString(), r.code)
        }
    }

    /** Follows short links (vm.tiktok.com, youtu.be, fb.watch, t.co) and returns the final URL. */
    fun resolveRedirects(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", MOBILE_UA).head().build()
        return try {
            client.newCall(req).execute().use { it.request.url.toString() }
        } catch (_: Exception) {
            url
        }
    }

    /** Probes a direct media URL with a 1-byte range request. Returns (length, supportsRanges, mime). */
    fun probe(url: String, headers: Map<String, String> = emptyMap(), userAgent: String = MOBILE_UA): Probe {
        val req = Request.Builder().url(url).header("User-Agent", userAgent)
            .header("Range", "bytes=0-0")
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .get().build()
        client.newCall(req).execute().use { r ->
            val cr = r.header("Content-Range") ?: ""
            val total = when {
                cr.contains("/") -> cr.substringAfter("/").toLongOrNull() ?: -1L
                else -> r.header("Content-Length")?.toLongOrNull() ?: -1L
            }
            val mime = r.body?.contentType()?.toString() ?: r.header("Content-Type") ?: "application/octet-stream"
            val ranges = r.code == 206 || r.header("Accept-Ranges")?.contains("bytes", true) == true
            return Probe(total, ranges, mime)
        }
    }

    data class Probe(val contentLength: Long, val acceptsRanges: Boolean, val mime: String)
}

/** Small helpers used by the HTML-based extractors. */
object UrlKit {
    private val jsonEscapedSlash = Regex("\\\\/")
    private val unicodeEscape = Regex("\\\\u([0-9a-fA-F]{4})")

    /** Turns a URL found inside JSON (\\/ escapes, \\uXXXX) into a usable URL. */
    fun unescapeJsonUrl(raw: String): String {
        var s = jsonEscapedSlash.replace(raw, "/")
        s = unicodeEscape.replace(s) { m -> m.groupValues[1].toInt(16).toChar().toString() }
        return s.replace("\\/", "/")
    }

    fun isPlaylist(url: String): Boolean =
        url.contains(".m3u8", true) || url.contains("m3u8", true) && !url.contains(".mp4", true)

    fun isDirectMedia(url: String): Boolean {
        val path = url.substringBefore('?').lowercase()
        return listOf(".mp4", ".m4v", ".webm", ".mkv", ".mov", ".ts", ".m4s", ".mp3", ".m4a", ".aac", ".flv", ".3gp")
            .any { path.endsWith(it) }
    }

    fun extensionFor(mime: String, url: String): String {
        val path = url.substringBefore('?').substringAfterLast('/')
        val ext = path.substringAfterLast('.', "")
        if (ext.length in 2..5 && ext.all { it.isLetterOrDigit() }) return ext.lowercase()
        return when {
            mime.contains("mpegurl", true) -> "m3u8"
            mime.contains("webm", true) -> "webm"
            mime.contains("matroska", true) -> "mkv"
            mime.contains("mp4", true) || mime.contains("m4v", true) -> "mp4"
            mime.contains("mpeg", true) -> "mp3"
            mime.contains("aac", true) -> "aac"
            else -> "mp4"
        }
    }

    fun hostOf(url: String): String = url.toHttpUrlOrNull()?.host?.lowercase() ?: ""

    fun sanitizeFileName(name: String): String {
        val cleaned = name.replace(Regex("""[\\/:*?"<>|\r\n]+"""), " ").trim().trimEnd('.').take(120)
        return cleaned.ifBlank { "video_${System.currentTimeMillis()}" }
    }
}
