package aos.vimo.ui.components.sites

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aos.vimo.data.local.PlayerPreferences
import aos.vimo.data.local.SiteEntry
import aos.vimo.engine.core.DownloadState
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

private val AppPackages =
    mapOf(
        "vimeo.com" to listOf("com.vimeo.android.videoapp"),
        "dailymotion.com" to listOf("com.dailymotion.dailymotion"),
        "tumblr.com" to listOf("com.tumblr"),
        "facebook.com" to listOf("com.facebook.katana", "com.facebook.lite"),
        "snapchat.com" to listOf("com.snapchat.android"),
        "instagram.com" to listOf("com.instagram.android", "com.instagram.lite"),
        "x.com" to listOf("com.twitter.android"),
        "whatsapp.com" to listOf("com.whatsapp", "com.whatsapp.w4b"),
    )

private fun installedPackage(context: Context, domain: String): String? =
    AppPackages[domain]?.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

/** Opens the site's own app when it is installed, else the website. */
private fun openApp(context: Context, domain: String) {
    val intent = installedPackage(context, domain)?.let { context.packageManager.getLaunchIntentForPackage(it) }
    if (intent == null || runCatching { context.startActivity(intent) }.isFailure) openSite(context, domain)
}

/** The installed app's icon, else the website's favicon. */
@Composable
private fun AppIcon(domain: String, modifier: Modifier) {
    val context = LocalContext.current
    val icon = remember(domain) { installedPackage(context, domain)?.let { context.packageManager.getApplicationIcon(it) } }
    if (icon == null) {
        SiteIcon(webUrl(domain), modifier)
    } else {
        AsyncImage(icon, null, modifier.clip(RoundedCornerShape(12.dp)))
    }
}

private val Services =
    listOf(
        SiteEntry("Vimeo", "vimeo.com"), SiteEntry("Dailymotion", "dailymotion.com"),
        SiteEntry("Tumblr", "tumblr.com"), SiteEntry("Facebook", "facebook.com"),
        SiteEntry("Snapchat", "snapchat.com"), SiteEntry("Instagram", "instagram.com"),
        SiteEntry("X", "x.com"),
    )

/** The Download tab: paste a link or jump to a site. Saved files are behind the top right button. */
@Composable
fun DownloaderHub(onOpenDownloads: () -> Unit) {
    // Fixed black-and-grey look, whatever the app theme is.
    val colors =
        darkColorScheme(
            background = Color.Black,
            onBackground = Color.White,
            onSurface = Color.White,
            onSurfaceVariant = Color.Gray,
            surfaceContainerHigh = Color(0xFF1F1F1F),
        )
    MaterialTheme(colorScheme = colors) { DownloaderContent(onOpenDownloads) }
}

@Composable
private fun DownloaderContent(onOpenDownloads: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var url by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    var help by rememberSaveable { mutableStateOf(false) }
    val preferences = remember(context) { PlayerPreferences(context) }
    val added by preferences.sites.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val urlFocus = remember { FocusRequester() }
    var engineState by remember { mutableStateOf<DownloadState?>(null) }

    Column(
        Modifier.fillMaxSize().background(colors.background).statusBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp).padding(bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Download", Modifier.weight(1f), color = colors.onBackground, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = onOpenDownloads) {
                Icon(Icons.Outlined.ArrowCircleDown, "My files", Modifier.size(32.dp), tint = colors.onBackground)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard("Browser", "Any link", "google.com", Modifier.weight(1f)) {
                aos.vimo.browser.openInBrowser(context, "https://www.google.com/")
            }
            FeatureCard("IG Downloader", "instagram", "instagram.com", Modifier.weight(1f)) { openApp(context, "instagram.com") }
            FeatureCard("Status Saver", "Whatsapp", "whatsapp.com", Modifier.weight(1f)) {
                openApp(context, "whatsapp.com")
            }
        }
        Text("Download online videos", Modifier.padding(start = 16.dp), color = colors.onBackground, style = type.titleMedium)
        TextField(
            value = url,
            onValueChange = { url = it },
            modifier = Modifier.fillMaxWidth().focusRequester(urlFocus),
            placeholder = { Text("Enter URL") },
            leadingIcon = { Icon(Icons.Outlined.Language, null) },
            shape = CircleShape,
            singleLine = true,
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedContainerColor = colors.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions =
                KeyboardActions(
                    onGo = {
                        val state = engineState
                        if (url.isNotBlank() && state !is DownloadState.Running && state !is DownloadState.Preparing) {
                            val trimmed = url.trim()
                            scope.launch { runYtDlp(context, trimmed) { engineState = it } }
                        }
                    },
                ),
        )
        engineState?.let { state ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val label =
                        when (state) {
                            is DownloadState.Preparing -> "Preparing…"
                            is DownloadState.Running -> when {
                                state.segmentsTotal > 0 -> "Downloading… ${state.segmentsDone}/${state.segmentsTotal} segments"
                                state.bytesTotal > 0L -> "Downloading… ${(state.fraction * 100).toInt()}%"
                                else -> "Downloading… ${state.bytesDone / (1024 * 1024)} MB"
                            }
                            is DownloadState.Done -> "Saved: ${state.filePath}"
                            is DownloadState.Failed -> "Failed: ${state.reason}"
                            DownloadState.Cancelled -> "Cancelled"
                        }
                    Text(label, Modifier.weight(1f), color = colors.onSurface, style = type.bodyMedium)
                    if (state is DownloadState.Running || state is DownloadState.Preparing) {
                        TextButton(onClick = { cancelYtDlp() }) { Text("Cancel") }
                    }
                }
                if (state is DownloadState.Running) {
                    val progress = when {
                        state.segmentsTotal > 0 -> (state.segmentsDone.toFloat() / state.segmentsTotal.toFloat()).coerceIn(0f, 1f)
                        state.bytesTotal > 0L -> state.fraction
                        else -> null
                    }
                    if (progress != null) {
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                } else if (state is DownloadState.Preparing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
        // null is the Add tile: it expands into the add-site form in place.
        if (adding) {
            AddSiteInline(
                onCancel = { adding = false },
                onSave = { name, siteUrl, image ->
                    scope.launch {
                        if (image != null) {
                            runCatching {
                                context.contentResolver.openInputStream(image)?.use { input ->
                                    iconFile(context, siteUrl).outputStream().use { input.copyTo(it) }
                                }
                            }
                        }
                        preferences.setSites(added.filterNot { it.url == siteUrl } + SiteEntry(name.ifBlank { siteUrl }, siteUrl))
                        adding = false
                    }
                },
            )
        }
        (Services + added + null).chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { site ->
                    Column(
                        Modifier.weight(1f).clickable { if (site == null) adding = true else openApp(context, site.url) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (site == null) {
                            Surface(Modifier.size(42.dp), RoundedCornerShape(12.dp), colors.surfaceContainerHigh) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, null) }
                            }
                        } else {
                            AppIcon(site.url, Modifier.size(42.dp))
                        }
                        Text(
                            site?.name ?: "Add",
                            color = colors.onSurface,
                            style = type.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Surface(onClick = { help = true }, shape = RoundedCornerShape(16.dp), color = colors.surfaceContainerHigh) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Download, null, tint = colors.error)
                Text("How to download videos", Modifier.weight(1f).padding(start = 12.dp), style = type.titleMedium)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
            }
        }
    }
    if (help) {
        AlertDialog(
            onDismissRequest = { help = false },
            title = { Text("How to download videos") },
            text = { Text("1. Copy the video link.\n2. Paste it into Enter URL.\n3. Press Go on the keyboard.") },
            confirmButton = { TextButton(onClick = { help = false }) { Text("OK") } },
        )
    }
}

/** The add-site form the plus tile expands into: name, address and an optional picture. */
@Composable
private fun AddSiteInline(
    onCancel: () -> Unit,
    onSave: (String, String, Uri?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var name by rememberSaveable { mutableStateOf("") }
    var siteUrl by rememberSaveable { mutableStateOf("") }
    var image by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { image = it }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainerHigh).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                shape = RoundedCornerShape(12.dp), color = colors.surfaceContainerHigh, modifier = Modifier.size(56.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    if (image == null) {
                        Text("Image", style = MaterialTheme.typography.labelMedium)
                    } else {
                        AsyncImage(image, null, Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)))
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(siteUrl, { siteUrl = it }, label = { Text("URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(enabled = siteUrl.isNotBlank(), onClick = { onSave(name.trim(), webUrl(siteUrl), image) }) { Text("Add") }
        }
    }
}

@Composable
private fun FeatureCard(title: String, subtitle: String, domain: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.dp), color = colors.surfaceContainerHigh) {
        Column(Modifier.padding(16.dp)) {
            AppIcon(domain, Modifier.size(42.dp))
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
