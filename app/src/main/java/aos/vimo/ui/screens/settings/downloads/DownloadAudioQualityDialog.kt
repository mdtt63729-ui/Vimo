package aos.vimo.ui.screens.settings.downloads

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import aos.vimo.data.local.MusicAudioQuality
import aos.vimo.ui.components.shared.VimoChoice
import aos.vimo.ui.components.shared.VimoChoiceDialog
import aos.vimo.ui.screens.settings.quality.MusicQualities
import aos.vimo.ui.screens.settings.quality.musicQualityLabel

/** The sound a download takes. Auto is left out: a file keeps its quality whatever the network was. */
@Composable
internal fun DownloadAudioQualityDialog(
    @StringRes title: Int,
    selected: MusicAudioQuality,
    onSelect: (MusicAudioQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    VimoChoiceDialog(
        title = stringResource(title),
        options = MusicQualities.filter { it != MusicAudioQuality.AUTO }.map { VimoChoice(it, stringResource(musicQualityLabel(it))) },
        selected = selected,
        onSelect = onSelect,
        onDismiss = onDismiss,
    )
}
