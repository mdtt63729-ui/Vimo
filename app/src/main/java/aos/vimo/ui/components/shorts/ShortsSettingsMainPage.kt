package aos.vimo.ui.components.shorts

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.NotInterested
import androidx.compose.material.icons.rounded.SwipeVertical
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import aos.vimo.R
import aos.vimo.ui.components.shared.VimoNavRow
import aos.vimo.ui.components.shared.FlowRowGroup
import aos.vimo.ui.components.shared.VimoSectionHeader
import aos.vimo.ui.components.shared.VimoSwitchRow
import aos.vimo.ui.components.shared.flowRowGroupShape
import aos.vimo.ui.components.shared.playbackSpeedLabel

private const val THIS_SHORT_ROWS = 5
private const val VIDEO_ROWS = 2
private const val PLAYBACK_ROWS = 2

/** The sheet's first page: what to do with this Short, then the player's settings by group. */
@Composable
internal fun ShortsSettingsMainPage(
    settings: ShortsReelSettings,
    onWantMore: () -> Unit,
    onNotInterested: () -> Unit,
    onBlockChannel: () -> Unit,
    onDownload: () -> Unit,
    onDescription: () -> Unit,
    onQuality: () -> Unit,
    onSpeed: () -> Unit,
    onPlaybackMode: () -> Unit,
    onAudio: () -> Unit,
    captionLabel: String,
    onCaptions: () -> Unit,
    onAmbientModeToggle: (Boolean) -> Unit,
) {
    VimoSectionHeader(stringResource(R.string.shorts_settings_this_short))
    FlowRowGroup {
        VimoNavRow(
            leadingIcon = Icons.Rounded.ThumbUp,
            title = stringResource(R.string.action_want_more),
            shape = flowRowGroupShape(0, THIS_SHORT_ROWS),
            onClick = onWantMore,
        )
        VimoNavRow(
            leadingIcon = Icons.Rounded.NotInterested,
            title = stringResource(R.string.action_not_interested),
            shape = flowRowGroupShape(1, THIS_SHORT_ROWS),
            onClick = onNotInterested,
        )
        VimoNavRow(
            leadingIcon = Icons.Rounded.Block,
            title = stringResource(R.string.dont_show_channel),
            supportingText = stringResource(R.string.dont_show_channel_desc),
            shape = flowRowGroupShape(2, THIS_SHORT_ROWS),
            onClick = onBlockChannel,
        )
        VimoNavRow(
            leadingIcon = Icons.Filled.Download,
            title = stringResource(R.string.download_video),
            shape = flowRowGroupShape(3, THIS_SHORT_ROWS),
            onClick = onDownload,
        )
        VimoNavRow(
            leadingIcon = Icons.Rounded.Description,
            title = stringResource(R.string.description),
            shape = flowRowGroupShape(4, THIS_SHORT_ROWS),
            onClick = onDescription,
        )
    }

    VimoSectionHeader(stringResource(R.string.video))
    FlowRowGroup {
        VimoNavRow(
            leadingIcon = Icons.Filled.HighQuality,
            title = stringResource(R.string.shorts_quality),
            shape = flowRowGroupShape(0, VIDEO_ROWS),
            onClick = onQuality,
        )
        VimoNavRow(
            leadingIcon = Icons.Filled.ClosedCaption,
            title = stringResource(R.string.captions),
            trailingText = captionLabel,
            shape = flowRowGroupShape(1, VIDEO_ROWS),
            onClick = onCaptions,
        )
    }

    VimoSectionHeader(stringResource(R.string.playback_header))
    FlowRowGroup {
        VimoNavRow(
            leadingIcon = Icons.Filled.Speed,
            title = stringResource(R.string.shorts_playback_speed),
            trailingText = playbackSpeedLabel(settings.playbackSpeed),
            shape = flowRowGroupShape(0, PLAYBACK_ROWS),
            onClick = onSpeed,
        )
        VimoNavRow(
            leadingIcon = Icons.Rounded.SwipeVertical,
            title = stringResource(R.string.shorts_playback_mode),
            supportingText = shortsModeLabel(settings.playbackMode, settings.autoScrollSeconds),
            shape = flowRowGroupShape(1, PLAYBACK_ROWS),
            onClick = onPlaybackMode,
        )
    }

    VimoSectionHeader(stringResource(R.string.audio_settings_title))
    FlowRowGroup {
        VimoNavRow(
            leadingIcon = Icons.Filled.AudioFile,
            title = stringResource(R.string.shorts_audio_track),
            shape = flowRowGroupShape(0, 1),
            onClick = onAudio,
        )
    }

    VimoSectionHeader(stringResource(R.string.player_settings_display))
    FlowRowGroup {
        VimoSwitchRow(
            leadingIcon = ImageVector.vectorResource(R.drawable.ic_ambient_mode),
            title = stringResource(R.string.player_settings_ambient_mode),
            checked = settings.ambientModeEnabled,
            shape = flowRowGroupShape(0, 1),
            onCheckedChange = onAmbientModeToggle,
        )
    }
}
