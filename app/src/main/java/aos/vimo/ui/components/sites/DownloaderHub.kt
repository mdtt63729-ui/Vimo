package aos.vimo.ui.components.sites

import android.content.*
import android.net.Uri
import androidx.activity.compose.*
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.*
import coil3.compose.AsyncImage
import java.io.File
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aos.vimo.R
import aos.vimo.data.local.PlayerPreferences
import aos.vimo.data.local.SiteEntry
import aos.vimo.ui.components.shared.VimoAlertDialog
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction

private val Services = listOf(
    "Instagram" to "instagram.com", "WhatsApp" to "web.whatsapp.com", "Facebook" to "facebook.com",
    "Vimeo" to "vimeo.com", "Dailymotion" to "dailymotion.com", "Tumblr" to "tumblr.com",
    "Snapchat" to "snapchat.com", "X" to "x.com",
)

/** The Download tab: paste a link or jump to a site. Saved files are behind the top right button. */
@Composable
fun DownloaderHub(onOpenDownloads: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var url by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    val glass = colors.onSurface.copy(alpha = 0.06f)
    val edge = colors.onSurface.copy(alpha = 0.12f)
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.16f), colors.background, colors.background)))
            .statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp).padding(bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Download", Modifier.weight(1f), color = colors.onBackground, style = MaterialTheme.typography.headlineLarge)
            FilledTonalButton(onClick = onOpenDownloads) { Text("My files") }
        }
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Enter URL") },
            shape = shape,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { if (url.isNotBlank()) openSite(context, url) }),
        )
        Column(
            Modifier.clip(shape).background(glass).border(1.dp, edge, shape).padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            (Services + ("Add" to "")).chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { (label, domain) ->
                        Column(
                            Modifier.weight(1f).clickable { if (domain.isEmpty()) adding = true else openSite(context, domain) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (domain.isEmpty()) {
                                Box(Modifier.size(56.dp).background(glass, shape), Alignment.Center) {
                                    Icon(Icons.Filled.Add, null, tint = colors.onSurface)
                                }
                            } else {
                                SiteIcon("https://$domain", Modifier.size(56.dp))
                            }
                            Text(label, color = colors.onSurface, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
    if (adding) SitesPopup(onDismiss = { adding = false }, startAdding = true)
}
