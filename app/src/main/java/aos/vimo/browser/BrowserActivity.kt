package aos.vimo.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import aos.vimo.data.local.AppFontPreferences
import aos.vimo.data.local.LocalDataManager
import aos.vimo.ui.startup.VimoTheme
import aos.vimo.ui.startup.themeSettings
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import javax.inject.Inject

/** Opens [url] in the in-app browser. Anything that is not a web address goes to the system. */
fun openInBrowser(
    context: Context,
    url: String,
) {
    val target = normalizeBrowserUrl(url)
    val intent = Intent(context, BrowserActivity::class.java).putExtra(BrowserActivity.EXTRA_URL, target)
    if (context !is ComponentActivity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

internal fun normalizeBrowserUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "https://www.google.com/"
    return if ("://" in trimmed) trimmed else "https://$trimmed"
}

/** The in-app browser: one WebView with EasyList ad blocking, the URL bar and back/forward. */
@AndroidEntryPoint
class BrowserActivity : ComponentActivity() {
    @Inject
    lateinit var appFontPreferences: AppFontPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startUrl = intent?.getStringExtra(EXTRA_URL) ?: intent?.dataString.orEmpty()
        val theme = LocalDataManager(applicationContext).themeSettings(appFontPreferences)
        setContent {
            var settings by remember { mutableStateOf<aos.vimo.ui.startup.ThemeSettings?>(null) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                theme.collectLatest { settings = it }
            }
            val current = settings
            if (current != null) {
                VimoTheme(current) {
                    BrowserScreen(
                        startUrl = normalizeBrowserUrl(startUrl),
                        onClose = { finish() },
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_URL = "browser_url"
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserScreen(
    startUrl: String,
    onClose: () -> Unit,
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    val appContext = LocalContext.current.applicationContext
    var engine by remember { mutableStateOf<AdBlockEngine?>(null) }
    LaunchedEffect(Unit) { engine = withContext(Dispatchers.IO) { AdBlockEngine.get(appContext) } }
    var pageTitle by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf(startUrl) }
    // shouldInterceptRequest runs on a WebView thread pool: WebView.getUrl() there throws
    // "A WebView method was called on thread ...". Keep the page URL in a plain field instead.
    val pageUrl = remember { java.util.concurrent.atomic.AtomicReference(startUrl) }

    BackHandler(enabled = canGoBack) {
        webView?.takeIf { it.canGoBack() }?.goBack()
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { webView?.takeIf { it.canGoBack() }?.goBack() }, enabled = canGoBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = { Text("Search or type URL") },
            )
            IconButton(onClick = { webView?.loadUrl(normalizeBrowserUrl(address)) }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Go")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close")
            }
        }
        if (pageTitle.isNotBlank()) {
            Text(
                pageTitle,
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (progress in 1..99) {
            LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        }
        Box(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    val view =
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            webViewClient =
                                object : WebViewClient() {
                                    override fun shouldInterceptRequest(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): WebResourceResponse? {
                                        val url = request?.url?.toString() ?: return null
                                        val accept = request?.requestHeaders?.get("Accept")
                                        if (engine?.shouldBlock(url, pageUrl.get(), accept) == true) {
                                            return WebResourceResponse(
                                                "text/plain",
                                                "utf-8",
                                                ByteArrayInputStream(ByteArray(0)),
                                            )
                                        }
                                        return null
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val uri = request?.url ?: return false
                                        val scheme = uri.scheme?.lowercase() ?: ""
                                        if (scheme == "http" || scheme == "https") return false
                                        runCatching {
                                            view?.context?.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                        }
                                        return true
                                    }

                                    override fun onPageStarted(
                                        view: WebView?,
                                        url: String?,
                                        favicon: android.graphics.Bitmap?,
                                    ) {
                                        pageUrl.set(url.orEmpty())
                                        address = url.orEmpty()
                                        canGoBack = view?.canGoBack() == true
                                    }

                                    override fun onPageFinished(
                                        view: WebView?,
                                        url: String?,
                                    ) {
                                        pageUrl.set(url.orEmpty())
                                        address = url.orEmpty()
                                        canGoBack = view?.canGoBack() == true
                                        val cosmetic = engine?.cosmetic(url.orEmpty()) ?: return
                                        val css = cosmetic.css()
                                        if (css.isNotEmpty()) {
                                            val script =
                                                "(function(){var s=document.createElement('style');" +
                                                    "s.textContent=" + jsString(css) + ";" +
                                                    "document.documentElement.appendChild(s);})()"
                                            view?.evaluateJavascript(script, null)
                                        }
                                        if (cosmetic.js.isNotBlank()) {
                                            view?.evaluateJavascript(cosmetic.js, null)
                                        }
                                    }
                                }
                            webChromeClient =
                                object : WebChromeClient() {
                                    override fun onProgressChanged(
                                        view: WebView?,
                                        newProgress: Int,
                                    ) {
                                        progress = newProgress
                                    }

                                    override fun onReceivedTitle(
                                        view: WebView?,
                                        title: String?,
                                    ) {
                                        pageTitle = title.orEmpty()
                                    }
                                }
                            setDownloadListener(
                                DownloadListener { url, _, _, _, _ ->
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                },
                            )
                            loadUrl(startUrl)
                        }
                    webView = view
                    view
                },
                update = { view -> webView = view },
            )
        }
    }
}

private fun jsString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "") + "\""
