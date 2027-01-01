package aos.vimo.ui.components.musicplayer.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import aos.vimo.R
import aos.vimo.data.local.DEFAULT_MUSIC_LOUDNESS_NORMALIZATION
import aos.vimo.data.local.PlayerPreferences
import aos.vimo.player.EnhancedMusicPlayerManager
import aos.vimo.ui.components.equalizer.EqQuickPanel
import aos.vimo.ui.components.equalizer.TempoPitchPanel
import aos.vimo.ui.components.layout.navigation.LocalMediaNavigator
import aos.vimo.ui.components.shared.VimoModalSheetDefaults
import aos.vimo.ui.components.shared.FlowRowGroup
import aos.vimo.ui.components.shared.VimoSectionHeader
import aos.vimo.ui.components.shared.VimoSheetHeader
import aos.vimo.ui.components.shared.VimoSwitchRow
import aos.vimo.ui.components.shared.flowRowGroupShape
import aos.vimo.ui.components.shared.rememberVimoSheetState
import kotlinx.coroutines.launch

private const val OUTPUT_ROWS = 2

/** The music player's audio settings: the equalizer panel, tempo and pitch, loudness normalisation and offload. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSettingsSheet(onDismiss: () -> Unit) {
    val speed by EnhancedMusicPlayerManager.playbackSpeed.collectAsState()
    val pitch by EnhancedMusicPlayerManager.playbackPitch.collectAsState()
    val navigator = LocalMediaNavigator.current
    val context = LocalContext.current
    val preferences = remember { PlayerPreferences(context) }
    val normalizationEnabled by preferences.musicLoudnessNormalizationEnabled.collectAsState(initial = DEFAULT_MUSIC_LOUDNESS_NORMALIZATION)
    val offloadEnabled by preferences.musicAudioOffloadEnabled.collectAsState(initial = false)
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberVimoSheetState(),
        modifier = VimoModalSheetDefaults.modifier,
        contentWindowInsets = VimoModalSheetDefaults.contentWindowInsets,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
        ) {
            VimoSheetHeader(title = stringResource(R.string.audio_settings_title), onClose = onDismiss, showDragHandle = false)

            VimoSectionHeader(stringResource(R.string.equalizer))
            EqQuickPanel(
                onEdit = {
                    onDismiss()
                    navigator.openEqualizer()
                },
            )

            TempoPitchPanel(
                speed = speed,
                pitch = pitch,
                onSpeedChange = { EnhancedMusicPlayerManager.setPlaybackSpeed(it, persist = false) },
                onSpeedChangeFinished = { EnhancedMusicPlayerManager.setPlaybackSpeed(it) },
                onPitchChange = { EnhancedMusicPlayerManager.setPlaybackPitch(it, persist = false) },
                onPitchChangeFinished = { EnhancedMusicPlayerManager.setPlaybackPitch(EnhancedMusicPlayerManager.playbackPitch.value) },
                onReset = {
                    EnhancedMusicPlayerManager.setPlaybackSpeed(1f)
                    EnhancedMusicPlayerManager.setPlaybackPitch(0f)
                },
            )

            FlowRowGroup(modifier = Modifier.padding(top = 16.dp)) {
                VimoSwitchRow(
                    title = stringResource(R.string.music_normalize_volume_title),
                    supportingText = stringResource(R.string.music_normalize_volume_desc),
                    checked = normalizationEnabled,
                    onCheckedChange = { enabled -> scope.launch { preferences.setMusicLoudnessNormalizationEnabled(enabled) } },
                    leadingIcon = Icons.Filled.GraphicEq,
                    shape = flowRowGroupShape(0, OUTPUT_ROWS),
                )
                VimoSwitchRow(
                    title = stringResource(R.string.music_audio_offload_title),
                    supportingText = stringResource(R.string.music_audio_offload_desc),
                    checked = offloadEnabled,
                    onCheckedChange = { enabled -> scope.launch { preferences.setMusicAudioOffloadEnabled(enabled) } },
                    leadingIcon = Icons.Filled.BatterySaver,
                    shape = flowRowGroupShape(1, OUTPUT_ROWS),
                )
            }
        }
    }
}
