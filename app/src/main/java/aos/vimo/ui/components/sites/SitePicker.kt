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

private val Tile = 68.dp

internal fun webUrl(raw: String) = raw.trim().let { if ("://" in it) it else "https://$it" }

internal fun openSite(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl(url)))) }
}

private fun iconFile(context: Context, url: String) = File(context.filesDir, "site_icon_${url.hashCode()}")

/** A picked picture if there is one, else the site's own favicon. */
@Composable
internal fun SiteIcon(url: String, modifier: Modifier = Modifier) {
    val file = iconFile(LocalContext.current, url)
    AsyncImage(
        model = if (file.exists()) file else "https://www.google.com/s2/favicons?sz=128&domain_url=$url",
        contentDescription = null,
        modifier = modifier.clip(RoundedCornerShape(16.dp)),
    )
}

@Composable
fun SitePickerAction(modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { open = true }, modifier = modifier) {
        Icon(painterResource(R.drawable.ic_site_grid), stringResource(R.string.sites_title))
    }
    if (open) SitesPopup(onDismiss = { open = false })
}

/** Glass box that grows out of the top right corner, and stretches further into the add form. */
@Composable
internal fun SitesPopup(onDismiss: () -> Unit, startAdding: Boolean = false) {
    val context = LocalContext.current
    val preferences = remember(context) { PlayerPreferences(context) }
    val scope = rememberCoroutineScope()
    val sites by preferences.sites.collectAsStateWithLifecycle(initialValue = emptyList())
    var adding by rememberSaveable { mutableStateOf(startAdding) }
    var closing by remember { mutableStateOf(false) }
    val wide = remember { Animatable(0.18f) }
    val tall = remember { Animatable(0.1f) }
    LaunchedEffect(closing) {
        launch { wide.animateTo(if (closing) 0.18f else 1f, spring(0.72f, 420f)) }
        tall.animateTo(if (closing) 0.1f else 1f, spring(if (closing) 1f else 0.62f, 300f))
        if (closing) onDismiss()
    }

    Dialog(
        onDismissRequest = { closing = true },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setLayout(-1, -1)
            window?.setDimAmount(0.25f)
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window?.let { it.attributes = it.attributes.apply { blurBehindRadius = 60 } }
            }
        }
        Box(
            Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { closing = true }
                .statusBarsPadding().padding(top = 56.dp, end = 16.dp, start = 16.dp),
            contentAlignment = Alignment.TopEnd,
        ) {
            val colors = MaterialTheme.colorScheme
            val shape = RoundedCornerShape(30.dp)
            Box(
                Modifier
                    .graphicsLayer {
                        scaleX = wide.value
                        scaleY = tall.value
                        alpha = (tall.value * 2.5f).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(1f, 0f)
                    }
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(colors.surface.copy(alpha = 0.86f), colors.surfaceVariant.copy(alpha = 0.72f))))
                    .border(1.dp, colors.onSurface.copy(alpha = 0.18f), shape)
                    .clickable(interactionSource = null, indication = null) {}
                    .animateContentSize(spring(0.7f, 320f))
                    .padding(16.dp),
            ) {
                if (adding) {
                    AddSiteForm(onBack = { adding = false }) { name, url, image ->
                        scope.launch {
                            if (image != null) {
                                runCatching {
                                    context.contentResolver.openInputStream(image)?.use { input ->
                                        iconFile(context, url).outputStream().use { input.copyTo(it) }
                                    }
                                }
                            }
                            preferences.setSites(sites.filterNot { it.url == url } + SiteEntry(name.ifBlank { url }, url))
                            adding = false
                        }
                    }
                } else {
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        (sites.map<SiteEntry, SiteEntry?> { it } + null).chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { site ->
                                    Box(
                                        Modifier.size(Tile).clip(RoundedCornerShape(18.dp))
                                            .background(colors.onSurface.copy(alpha = 0.08f))
                                            .clickable {
                                                if (site == null) {
                                                    adding = true
                                                } else {
                                                    scope.launch { preferences.setSelectedSiteUrl(site.url) }
                                                    openSite(context, site.url)
                                                    closing = true
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (site == null) {
                                            Icon(Icons.Filled.Add, stringResource(R.string.site_add_title), tint = colors.onSurface)
                                        } else {
                                            SiteIcon(site.url, Modifier.size(48.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSiteForm(onBack: () -> Unit, onSave: (String, String, Uri?) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var image by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { image = it }
    Column(Modifier.width(260.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(Tile).clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            contentAlignment = Alignment.Center,
        ) {
            if (image == null) Text("Image") else AsyncImage(image, null, Modifier.fillMaxSize())
        }
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.site_name)) }, singleLine = true)
        OutlinedTextField(url, { url = it }, label = { Text(stringResource(R.string.site_url)) }, singleLine = true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.cancel)) }
            Button(enabled = url.isNotBlank(), onClick = { onSave(name.trim(), webUrl(url), image) }) {
                Text(stringResource(R.string.site_add_action))
            }
        }
    }
}
