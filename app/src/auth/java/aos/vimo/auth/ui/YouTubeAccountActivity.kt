package aos.vimo.auth.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import aos.vimo.auth.login.GoogleLoginActivity
import aos.vimo.auth.session.SessionState
import aos.vimo.data.local.AppFontPreferences
import aos.vimo.data.local.LocalDataManager
import aos.vimo.ui.startup.VimoTheme
import aos.vimo.ui.startup.themeSettings
import javax.inject.Inject

@AndroidEntryPoint
class YouTubeAccountActivity : ComponentActivity() {
    @Inject lateinit var appFontPreferences: AppFontPreferences

    private val viewModel: YouTubeAccountViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdgeLikeMain()
        val theme = LocalDataManager(applicationContext).themeSettings(appFontPreferences)
        setContent {
            val settings = theme.collectAsState(initial = null).value ?: return@setContent
            VimoTheme(settings) {
                AccountWindow {
                    val state = viewModel.state.collectAsStateWithLifecycle().value
                    LaunchedEffect(state) { if (state == SessionState.SignedOut) finish() }
                    YouTubeAccountScreen(
                        viewModel = viewModel,
                        state = state,
                        onBack = ::finish,
                        onSignInAgain = {
                            startActivity(Intent(this, GoogleLoginActivity::class.java))
                            finish()
                        },
                    )
                }
            }
        }
    }
}
