package aos.vimo.auth.login

import android.os.Bundle
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import aos.vimo.R
import aos.vimo.auth.account.CapturedLogin
import aos.vimo.auth.account.SignInOutcome
import aos.vimo.auth.account.YouTubeAccounts
import aos.vimo.auth.cookies.CookieJar
import aos.vimo.auth.ui.AccountWindow
import aos.vimo.auth.ui.edgeToEdgeLikeMain
import aos.vimo.data.local.AppFontPreferences
import aos.vimo.data.local.LocalDataManager
import aos.vimo.ui.startup.VimoTheme
import aos.vimo.ui.startup.themeSettings
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Google's own sign-in page in a WebView. Once the account lands on YouTube, the session is read once, confirmed with
 * YouTube, stored encrypted, and wiped from the WebView.
 */
@AndroidEntryPoint
class GoogleLoginActivity : ComponentActivity() {
    @Inject lateinit var accounts: YouTubeAccounts

    @Inject lateinit var appFontPreferences: AppFontPreferences

    private var capturing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        edgeToEdgeLikeMain()
        val theme = LocalDataManager(applicationContext).themeSettings(appFontPreferences)
        setContent {
            val settings = theme.collectAsState(initial = null).value ?: return@setContent
            VimoTheme(settings) {
                AccountWindow {
                    var accepted by rememberSaveable { mutableStateOf(false) }
                    if (accepted) {
                        GoogleLoginPage(onYouTubePage = ::capture, onClose = ::finish)
                    } else {
                        SignInRiskDialog(onContinue = { accepted = true }, onCancel = ::finish)
                    }
                }
            }
        }
    }

    private fun capture(view: WebView) {
        if (capturing) return
        view.evaluateJavascript(LoginCapture.READ_IDENTITY_JS) { result ->
            val identity = LoginCapture.parseIdentity(result) ?: return@evaluateJavascript
            if (!identity.loggedIn || capturing) return@evaluateJavascript
            val cookies = CookieManager.getInstance().getCookie(LoginCapture.COOKIE_URL)?.let(CookieJar::parse)
            val visitorData = identity.visitorData
            if (cookies == null || visitorData == null) return@evaluateJavascript
            capturing = true
            lifecycleScope.launch {
                val outcome = accounts.signIn(CapturedLogin(cookies, identity.sessionIndex, visitorData, identity.dataSyncId))
                accounts.clearLoginWebView()
                if (outcome != SignInOutcome.SIGNED_IN) {
                    val message = if (outcome == SignInOutcome.REJECTED) R.string.auth_login_not_supported else R.string.auth_login_failed
                    Toast.makeText(this@GoogleLoginActivity, message, Toast.LENGTH_LONG).show()
                }
                finish()
            }
        }
    }
}
