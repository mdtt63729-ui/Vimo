package aos.vimo.auth.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import aos.vimo.R
import aos.vimo.ui.components.shared.VimoAlertDialog

/** Shown before Google's page, every time: the account, not Vimo, carries the risk. */
@Composable
internal fun SignInRiskDialog(
    onContinue: () -> Unit,
    onCancel: () -> Unit,
) {
    VimoAlertDialog(
        onDismissRequest = onCancel,
        icon = { Icon(Icons.Outlined.Shield, contentDescription = null) },
        title = { Text(stringResource(R.string.auth_risk_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ParagraphGap)) {
                Text(stringResource(R.string.auth_risk_body))
                Text(stringResource(R.string.auth_risk_storage), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onContinue) { Text(stringResource(R.string.auth_risk_continue)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

private val ParagraphGap = 12.dp
