// language: Kotlin, file: WebViewSniffer.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.sniffer

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import aos.vimo.engine.core.SniffedRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArrayList

/**
 * VidMate-style browser sniffer for sites with no dedicated extractor.
 *
 * It injects [PageHookScript] into every frame, collects the page's own POST/XHR calls and
 * media URLs through the `JHK` JavaScript bridge, and exposes them as [requests].
 * The caller can either pick a media URL directly or replay a captured POST (url/headers/body)
 * to obtain the real play URL — the same flow VidMate uses when a site mints links in JS.
 *
 * Usage:
 *   val sniffer = WebViewSniffer(webView)
 *   webView.webViewClient = sniffer.client
 *   sniffer.attach()
 *   webView.loadUrl(pageUrl)
 */
class WebViewSniffer(private val webView: WebView) {

    private val _requests = MutableStateFlow<List<SniffedRequest>>(emptyList())
    val requests: StateFlow<List<SniffedRequest>> = _requests.asStateFlow()

    private val _mediaUrls = MutableStateFlow<List<String>>(emptyList())
    val mediaUrls: StateFlow<List<String>> = _mediaUrls.asStateFlow()

    private val seen = CopyOnWriteArrayList<String>()
    private var attached = false

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    fun attach() {
        if (attached) return
        attached = true
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            userAgentString = webView.settings.userAgentString // keep stock UA
        }
        webView.addJavascriptInterface(Bridge(), PageHookScript.BRIDGE_NAME)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                inject()
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                inject()
            }
        }
    }

    fun inject() {
        webView.evaluateJavascript(PageHookScript.JS, null)
    }

    /** Replays a captured request in the page context (for JWT/CSRF-bound endpoints). */
    fun replayInPage(request: SniffedRequest, onResult: (String) -> Unit) {
        val js = buildString {
            append("(function(){try{")
            append("var x=new XMLHttpRequest();x.open(")
            append(JSONObject.quote(request.method)).append(",")
            append(JSONObject.quote(request.url)).append(",true);")
            request.headers.forEach { (k, v) ->
                if (k.equals("content-length", true) || k.equals("host", true)) return@forEach
                append("x.setRequestHeader(").append(JSONObject.quote(k)).append(",").append(JSONObject.quote(v)).append(");")
            }
            append("x.onreadystatechange=function(){if(x.readyState===4){JHK.onReplay(x.status,x.responseText);}};")
            append("x.send(").append(JSONObject.quote(request.body.orEmpty())).append(");")
            append("}catch(e){JHK.onReplay(-1,'' + e);}})();")
        }
        webView.evaluateJavascript(js, null)
        replayHandler = onResult
    }

    private var replayHandler: ((String) -> Unit)? = null

    fun clear() {
        seen.clear()
        _requests.value = emptyList()
        _mediaUrls.value = emptyList()
    }

    private fun record(request: SniffedRequest) {
        if (request.url.isBlank()) return
        // de-dupe on method + url + body prefix
        val key = request.method + "|" + request.url + "|" + request.body.orEmpty().take(64)
        if (seen.contains(key)) return
        if (seen.size > 200) seen.removeAt(0)
        seen.add(key)
        _requests.update { (it + request).takeLast(200) }
        if (request.looksLikeMedia) {
            _mediaUrls.update { old -> if (old.contains(request.url)) old else old + request.url }
        }
    }

    private inner class Bridge {
        @JavascriptInterface
        fun onRequest(url: String?, method: String?, body: String?, headersJson: String?) {
            val h = try {
                val o = JSONObject(headersJson ?: "{}")
                o.keys().asSequence().associateWith { o.optString(it) }
            } catch (_: Throwable) { emptyMap() }
            record(
                SniffedRequest(
                    url = url.orEmpty(), method = method ?: "GET", body = body,
                    headers = h,
                    looksLikeMedia = false,
                ),
            )
        }

        @JavascriptInterface
        fun onMedia(url: String?, source: String?) {
            val u = url.orEmpty()
            if (!u.startsWith("http")) return
            record(SniffedRequest(u, "GET", source, emptyMap(), looksLikeMedia = true))
        }

        @JavascriptInterface
        fun onReplay(status: Int, responseText: String?) {
            replayHandler?.invoke(responseText.orEmpty())
            replayHandler = null
        }
    }
}
