package aos.vimo.auth.ui

import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aos.vimo.R
import aos.vimo.auth.account.YouTubeAccounts
import aos.vimo.auth.login.GoogleLoginActivity
import aos.vimo.auth.session.SessionState
import aos.vimo.ui.components.profiles.ProfileSheetEntry
import aos.vimo.ui.components.shared.VimoNavRow
import javax.inject.Inject

/** The profile sheet's YouTube row: sign in when signed out, the account page otherwise. */
class YouTubeProfileEntry
    @Inject
    constructor(
        private val accounts: YouTubeAccounts,
    ) : ProfileSheetEntry {
        @Composable
        override fun Row(
            shape: Shape,
            closeSheet: () -> Unit,
        ) {
            LaunchedEffect(Unit) { accounts.awaitRestored() }
            val context = LocalContext.current
            val state by accounts.state.collectAsStateWithLifecycle()
            val signedIn = state as? SessionState.Active
            VimoNavRow(
                title = signedIn?.session?.display?.name ?: stringResource(R.string.auth_sign_in_title),
                supportingText =
                    when (state) {
                        is SessionState.Active -> {
                            signedIn?.session?.display?.handle?.let {
                                stringResource(
                                    R.string.auth_account_handle,
                                    it,
                                )
                            }
                        }

                        is SessionState.Expired -> {
                            stringResource(R.string.auth_account_signed_out_by_youtube)
                        }

                        SessionState.SignedOut -> {
                            stringResource(R.string.auth_sign_in_summary)
                        }
                    },
                leadingIcon =
                    Icons.AutoMirrored.Outlined.Login
                        .takeIf { signedIn == null },
                leadingContent = signedIn?.let { { AccountAvatar(it.session.display.avatarUrl, RowAvatarSize) } },
                showChevron = signedIn != null,
                shape = shape,
                onClick = {
                    closeSheet()
                    val target =
                        if (state ==
                            SessionState.SignedOut
                        ) {
                            GoogleLoginActivity::class.java
                        } else {
                            YouTubeAccountActivity::class.java
                        }
                    context.startActivity(Intent(context, target))
                },
            )
        }

        @Composable
        override fun avatarUrl(): String? {
            LaunchedEffect(Unit) { accounts.awaitRestored() }
            val state by accounts.state.collectAsStateWithLifecycle()
            return (state as? SessionState.Active)?.session?.display?.avatarUrl
        }
    }

private val RowAvatarSize = 24.dp
