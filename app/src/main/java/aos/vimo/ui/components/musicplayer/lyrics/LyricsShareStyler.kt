package aos.vimo.ui.components.musicplayer.lyrics

import android.os.Build
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CropDin
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.FilterFrames
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignLeft
import androidx.compose.material.icons.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Interests
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import aos.vimo.R
import aos.vimo.ui.components.shared.FittedShareCard
import aos.vimo.ui.components.shared.VimoActionButtonPair
import aos.vimo.ui.components.shared.VimoColorSwatch
import aos.vimo.ui.components.shared.VimoConnectedToggleGroup
import aos.vimo.ui.components.shared.VimoPairAction
import aos.vimo.ui.components.shared.VimoToggleOption
import aos.vimo.ui.components.shared.rememberMediaPalette
import aos.vimo.ui.utils.captureInto
import aos.vimo.ui.utils.rememberPickerLauncher
import aos.vimo.utils.copyPlainText
import kotlinx.coroutines.launch

private val EdgePadding = 16.dp
private val ControlSpacing = 12.dp
private const val PNG_MIME = "image/png"

/** The card preview with its look controls, and the buttons that share or save it as an image. */
@Composable
internal fun ColumnScope.LyricsShareStyler(
    title: String,
    artist: String,
    artworkUrl: String,
    lines: List<String>,
    style: LyricsCardStyle,
    onStyleChange: (LyricsCardStyle) -> Unit,
    align: TextAlign,
    onAlignChange: (TextAlign) -> Unit,
    frame: LyricsCardFrame,
    onFrameChange: (LyricsCardFrame) -> Unit,
    aspect: LyricsCardAspect,
    onAspectChange: (LyricsCardAspect) -> Unit,
    layout: LyricsCardLayout,
    onLayoutChange: (LyricsCardLayout) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val palette = rememberMediaPalette(artworkUrl, animated = false, cacheOnly = true)
    val cover = rememberLyricsCover(artworkUrl, enabled = true)
    val colorsByStyle = LyricsCardStyle.entries.associateWith { lyricsCardColors(it, palette, cover) }
    val styles = remember(colorsByStyle, cover) { distinctCardStyles(cover != null) { colorsByStyle.getValue(it).ground } }
    val colors = colorsByStyle.getValue(style)
    val scheme = MaterialTheme.colorScheme
    val backdrop = lyricsBackdropColor(colors.ground, listOf(palette.accent, scheme.inverseSurface, scheme.surfaceContainerHighest))
    val layer = rememberGraphicsLayer()
    var pendingSave by remember { mutableStateOf<ImageBitmap?>(null) }

    fun report(message: Int) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    val saveLauncher =
        rememberPickerLauncher(ActivityResultContracts.CreateDocument(PNG_MIME)) { uri ->
            val image = pendingSave
            pendingSave = null
            if (uri != null) {
                if (image == null) {
                    // The card held for the picker is gone when Vimo was recreated behind it.
                    report(R.string.lyrics_share_image_failed)
                } else {
                    scope.launch {
                        val saved = saveLyricsCard(context, image, uri)
                        report(if (saved) R.string.lyrics_share_image_saved else R.string.lyrics_share_image_failed)
                    }
                }
            }
        }
    val chooserTitle = stringResource(R.string.lyrics_share)

    val cardHeight = aspect.height(LyricsCardWidth)
    Box(
        modifier =
            Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .padding(EdgePadding),
        contentAlignment = Alignment.Center,
    ) {
        FittedShareCard(Modifier.widthIn(max = LyricsCardWidth)) {
            CompositionLocalProvider(LocalDensity provides LyricsCardExportDensity) {
                LyricsFramedCard(
                    frame = frame,
                    backdrop = backdrop,
                    modifier = Modifier.width(LyricsCardWidth).then(cardHeight?.let { Modifier.height(it) } ?: Modifier).captureInto(layer),
                ) { shape ->
                    LyricsShareCard(
                        title = title,
                        artist = artist,
                        artworkUrl = artworkUrl,
                        lines = lines,
                        colors = colors,
                        textAlign = align,
                        shape = shape,
                        modifier = if (cardHeight != null) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                        layout = layout,
                        fill = cardHeight != null,
                        cover = cover.takeIf { style == LyricsCardStyle.COLORFUL },
                    )
                }
            }
        }
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = EdgePadding),
        horizontalArrangement = Arrangement.spacedBy(ControlSpacing),
    ) {
        items(styles) { option ->
            VimoColorSwatch(
                color = colorsByStyle.getValue(option).ground,
                selected = option == style,
                onClick = { onStyleChange(option) },
                fill =
                    cover?.takeIf { option == LyricsCardStyle.COLORFUL }?.let { field ->
                        { LyricsCoverLayer(cover = field, moving = false, running = false) }
                    },
            )
        }
    }
    VimoConnectedToggleGroup(
        options =
            listOf(
                VimoToggleOption(
                    LyricsCardLayout.CLASSIC,
                    stringResource(R.string.lyrics_share_layout_classic),
                    Icons.AutoMirrored.Outlined.Notes,
                ),
                VimoToggleOption(LyricsCardLayout.POSTER, stringResource(R.string.lyrics_share_layout_poster), Icons.Outlined.FormatQuote),
                VimoToggleOption(LyricsCardLayout.SHAPE, stringResource(R.string.lyrics_share_layout_shape), Icons.Outlined.Interests),
            ),
        selected = layout,
        onSelected = onLayoutChange,
        modifier = Modifier.padding(start = EdgePadding, end = EdgePadding, top = ControlSpacing),
    )
    VimoConnectedToggleGroup(
        options =
            listOf(
                VimoToggleOption(LyricsCardAspect.FIT, stringResource(R.string.lyrics_share_size_fit), Icons.Outlined.CropFree),
                VimoToggleOption(LyricsCardAspect.SQUARE, stringResource(R.string.lyrics_share_size_square), Icons.Outlined.CropDin),
                VimoToggleOption(LyricsCardAspect.STORY, stringResource(R.string.lyrics_share_size_story), Icons.Outlined.CropPortrait),
            ),
        selected = aspect,
        onSelected = onAspectChange,
        modifier = Modifier.padding(start = EdgePadding, end = EdgePadding, top = ControlSpacing),
    )
    VimoConnectedToggleGroup(
        options =
            listOf(
                VimoToggleOption(LyricsCardFrame.SQUARE, stringResource(R.string.lyrics_share_frame_square), Icons.Outlined.BorderOuter),
                VimoToggleOption(
                    LyricsCardFrame.BACKDROP,
                    stringResource(R.string.lyrics_share_frame_backdrop),
                    Icons.Outlined.FilterFrames,
                ),
                VimoToggleOption(LyricsCardFrame.TRANSPARENT, stringResource(R.string.lyrics_share_frame_clear), Icons.Outlined.Opacity),
            ),
        selected = frame,
        onSelected = onFrameChange,
        modifier = Modifier.padding(start = EdgePadding, end = EdgePadding, top = ControlSpacing),
    )
    VimoConnectedToggleGroup(
        options =
            listOf(
                VimoToggleOption(TextAlign.Left, stringResource(R.string.lyrics_share_align_left), Icons.Outlined.FormatAlignLeft),
                VimoToggleOption(TextAlign.Center, stringResource(R.string.lyrics_share_align_center), Icons.Outlined.FormatAlignCenter),
                VimoToggleOption(TextAlign.Right, stringResource(R.string.lyrics_share_align_right), Icons.Outlined.FormatAlignRight),
            ),
        selected = align,
        onSelected = onAlignChange,
        modifier = Modifier.padding(horizontal = EdgePadding, vertical = ControlSpacing),
    )
    VimoActionButtonPair(
        primary =
            VimoPairAction(Icons.Outlined.Share, stringResource(R.string.share)) {
                scope.launch {
                    val image = runCatching { layer.toImageBitmap() }.getOrNull()
                    if (image == null || !shareLyricsCard(context, image, chooserTitle)) report(R.string.lyrics_share_image_failed)
                }
            },
        secondary =
            VimoPairAction(Icons.Outlined.SaveAlt, stringResource(R.string.lyrics_share_save_image)) {
                scope.launch {
                    val image = runCatching { layer.toImageBitmap() }.getOrNull()
                    if (image == null) {
                        report(R.string.lyrics_share_image_failed)
                    } else {
                        pendingSave = image
                        saveLauncher.launch(lyricsFileName(title, artist, "png"))
                    }
                }
            },
        modifier = Modifier.padding(start = EdgePadding, end = EdgePadding, bottom = ControlSpacing),
        tertiary =
            VimoPairAction(Icons.Outlined.ContentCopy, stringResource(R.string.btn_copy)) {
                scope.launch {
                    clipboard.copyPlainText(title, lyricsCopyText(lines, title, artist))
                    // Android 13 and later confirm a copy themselves.
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) report(R.string.toast_copied_to_clipboard)
                }
            },
    )
}
