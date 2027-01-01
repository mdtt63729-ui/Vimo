package aos.vimo.ui.screens.settings.playback

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aos.vimo.R
import aos.vimo.data.local.AudioBarTap
import aos.vimo.data.local.CommentProfileTap
import aos.vimo.data.local.ControlsShowDelay
import aos.vimo.data.local.CrossfadeCurve
import aos.vimo.data.local.NotificationButtonPair
import aos.vimo.data.local.PinchZoomMode
import aos.vimo.data.local.PlayerSheetSpeed
import aos.vimo.data.local.SPEED_SWIPE_STEPS
import aos.vimo.data.local.SeekBarDrag
import aos.vimo.data.local.SpeedSwipeSide
import aos.vimo.player.crossfade.CrossfadePolicy
import aos.vimo.player.crossfade.PauseFadePolicy
import aos.vimo.player.crossfade.SeekCrossfadePolicy
import aos.vimo.player.crossfade.TrackGapPolicy
import aos.vimo.player.musicvideo.MusicVideoQuality
import aos.vimo.player.stream.CaptionTrackResolver
import aos.vimo.ui.components.shared.VimoChoice
import aos.vimo.ui.components.shared.VimoChoiceDialog
import aos.vimo.ui.components.shorts.ShortsAutoScrollSlider
import aos.vimo.ui.components.shorts.shortsPlaybackModeChoices
import aos.vimo.utils.LanguageCatalog
import aos.vimo.utils.formatMultiplierLabel
import java.text.NumberFormat

private val SliderTopPadding = 8.dp
private const val MS_PER_SECOND = 1_000L

/** Every single-choice picker Player & playback opens, all on the shared choice dialog. */
@Composable
internal fun PlaybackDialogs(
    dialog: PlaybackDialog,
    viewModel: PlaybackSettingsViewModel,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        PlaybackDialog.AUTOPLAY_COUNTDOWN -> {
            val seconds by viewModel.autoplayCountdown.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_settings_autoplay_countdown_title),
                description = stringResource(R.string.player_settings_autoplay_countdown_dialog_body),
                options = AutoplayCountdownOptions.map { VimoChoice(it, countdownLabel(it)) },
                selected = seconds,
                onSelect = viewModel::setAutoplayCountdown,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.MUSIC_VIDEO_QUALITY -> {
            val quality by viewModel.musicVideoQuality.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.settings_music_video_quality_title),
                description = stringResource(R.string.settings_music_video_quality_summary),
                options = MusicVideoQuality.entries.map { VimoChoice(it, musicVideoQualityLabel(it)) },
                selected = quality,
                onSelect = viewModel::setMusicVideoQuality,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.COMMENT_PROFILE_TAP -> {
            val tap by viewModel.commentProfileTap.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.settings_comment_profile_tap_title),
                options = CommentProfileTap.entries.map { VimoChoice(it, commentProfileTapLabel(it)) },
                selected = tap,
                onSelect = viewModel::setCommentProfileTap,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.LONG_PRESS_SPEED -> {
            val speed by viewModel.longPressSpeed.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_appearance_long_press_speed_title),
                options = LongPressSpeedOptions.map { VimoChoice(it, longPressSpeedLabel(it)) },
                selected = if (speed <= 0f) 0f else speed,
                onSelect = viewModel::setLongPressSpeed,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.DOUBLE_TAP_SEEK -> {
            val seconds by viewModel.doubleTapSeek.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_settings_double_tap_seek_dialog_title),
                description = stringResource(R.string.player_settings_double_tap_seek_dialog_body),
                options = DoubleTapSeekOptions.map { VimoChoice(it, doubleTapSeekLabel(it)) },
                selected = seconds,
                onSelect = viewModel::setDoubleTapSeek,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.SPEED_SWIPE_SIDE -> {
            val side by viewModel.speedSwipeSide.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_settings_speed_swipe),
                description = stringResource(R.string.player_settings_speed_swipe_dialog_body),
                options = SpeedSwipeSide.entries.map { VimoChoice(it, speedSwipeSideLabel(it)) },
                selected = side,
                onSelect = viewModel::setSpeedSwipeSide,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.PINCH_ZOOM -> {
            val mode by viewModel.pinchZoomMode.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.settings_pinch_zoom_title),
                description = stringResource(R.string.settings_pinch_zoom_dialog_body),
                options = PinchZoomMode.entries.map { VimoChoice(it, pinchZoomModeLabel(it)) },
                selected = mode,
                onSelect = viewModel::setPinchZoomMode,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.SEEK_BAR_DRAG -> {
            val drag by viewModel.seekBarDrag.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_settings_seek_bar_drag_title),
                options = SeekBarDrag.entries.map { VimoChoice(it, seekBarDragLabel(it), seekBarDragDetail(it)) },
                selected = drag,
                onSelect = viewModel::setSeekBarDrag,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.VIDEO_NOTIFICATION_BUTTONS -> {
            val buttons by viewModel.videoNotificationButtons.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.settings_video_notification_buttons_title),
                description = stringResource(R.string.settings_notification_buttons_dialog_body),
                options = NotificationButtonPair.forVideo.map { VimoChoice(it, notificationButtonsLabel(it)) },
                selected = buttons,
                onSelect = viewModel::setVideoNotificationButtons,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.MUSIC_NOTIFICATION_BUTTONS -> {
            val buttons by viewModel.musicNotificationButtons.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.settings_music_notification_buttons_title),
                description = stringResource(R.string.settings_notification_buttons_dialog_body),
                options = NotificationButtonPair.entries.map { VimoChoice(it, notificationButtonsLabel(it)) },
                selected = buttons,
                onSelect = viewModel::setMusicNotificationButtons,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.AUDIO_BAR_TAP -> {
            val tap by viewModel.audioBarTap.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_settings_audio_bar_tap_title),
                options = AudioBarTap.entries.map { VimoChoice(it, audioBarTapLabel(it), audioBarTapDetail(it)) },
                selected = tap,
                onSelect = viewModel::setAudioBarTap,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.SHEET_SPEED -> {
            val speed by viewModel.sheetSpeed.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_settings_sheet_speed_title),
                options = PlayerSheetSpeed.entries.map { VimoChoice(it, sheetSpeedLabel(it), sheetSpeedDetail(it)) },
                selected = speed,
                onSelect = viewModel::setSheetSpeed,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.SPEED_SWIPE_STEP -> {
            val step by viewModel.speedSwipeStep.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_settings_speed_swipe_step),
                description = stringResource(R.string.player_settings_speed_swipe_step_dialog_body),
                options = SPEED_SWIPE_STEPS.map { VimoChoice(it, formatMultiplierLabel(it)) },
                selected = step,
                onSelect = viewModel::setSpeedSwipeStep,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.SEEK_ZONE_WIDTH -> {
            val zone by viewModel.seekZone.collectAsStateWithLifecycle()
            val seconds by viewModel.doubleTapSeek.collectAsStateWithLifecycle()
            SeekZoneWidthDialog(
                selected = zone,
                stepSeconds = seconds,
                onSelect = viewModel::setSeekZone,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.CONTROLS_SHOW_DELAY -> {
            val delay by viewModel.controlsShowDelay.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_settings_controls_show_delay),
                description = stringResource(R.string.player_settings_controls_show_delay_dialog_body),
                options = ControlsShowDelay.entries.map { VimoChoice(it, controlsShowDelayLabel(it)) },
                selected = delay,
                onSelect = viewModel::setControlsShowDelay,
                onDismiss = onDismiss,
                searchable = false,
            )
        }

        PlaybackDialog.AUDIO_LANGUAGE -> {
            val code by viewModel.audioLanguage.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_settings_audio_language_dialog_title),
                description = stringResource(R.string.player_settings_audio_language_dialog_body),
                options =
                    listOf(
                        VimoChoice(
                            PlaybackSettingsViewModel.ORIGINAL_AUDIO,
                            stringResource(R.string.player_settings_audio_original),
                            stringResource(R.string.player_settings_audio_original_desc),
                        ),
                    ) + languageChoices(),
                selected = code,
                onSelect = viewModel::setAudioLanguage,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.SUBTITLE_LANGUAGE -> {
            val code by viewModel.subtitleLanguage.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.player_settings_subtitle_language_dialog_title),
                description = stringResource(R.string.player_settings_subtitle_language_dialog_body),
                options =
                    listOf(
                        VimoChoice(
                            CaptionTrackResolver.NO_PREFERRED_LANGUAGE,
                            stringResource(R.string.player_settings_subtitle_language_none),
                            stringResource(R.string.player_settings_subtitle_language_none_desc),
                        ),
                    ) + languageChoices(),
                selected = code,
                onSelect = viewModel::setSubtitleLanguage,
                onDismiss = onDismiss,
            )
        }

        PlaybackDialog.SHORTS_MODE -> {
            ShortsModeDialog(viewModel = viewModel, onDismiss = onDismiss)
        }

        PlaybackDialog.LYRICS -> {
            LyricsProvidersSheet(viewModel = viewModel, onDismiss = onDismiss)
        }

        PlaybackDialog.WATCH_ACTIONS -> {
            WatchActionsSheet(viewModel = viewModel, onDismiss = onDismiss)
        }

        PlaybackDialog.CROSSFADE_DURATION -> {
            val ms by viewModel.crossfadeMs.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.settings_crossfade_duration_title),
                options = CrossfadePolicy.DURATIONS_MS.map { VimoChoice(it, crossfadeDurationLabel(it)) },
                selected = ms.toLong(),
                onSelect = viewModel::setCrossfadeMs,
                onDismiss = onDismiss,
                searchable = false,
            )
        }

        PlaybackDialog.CROSSFADE_CURVE -> {
            val curve by viewModel.crossfadeCurve.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.settings_crossfade_curve_title),
                options = CrossfadeCurve.entries.map { VimoChoice(it, crossfadeCurveLabel(it), crossfadeCurveDetail(it)) },
                selected = curve,
                onSelect = viewModel::setCrossfadeCurve,
                onDismiss = onDismiss,
                dismissOnSelect = false,
                footer = { CrossfadeCurveChart(curve = curve, modifier = Modifier.padding(top = SliderTopPadding)) },
            )
        }

        PlaybackDialog.PAUSE_FADE_DURATION -> {
            val ms by viewModel.pauseFadeMs.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.settings_pause_fade_duration_title),
                options = PauseFadePolicy.DURATIONS_MS.map { VimoChoice(it, pauseFadeDurationLabel(it)) },
                selected = ms.toLong(),
                onSelect = viewModel::setPauseFadeMs,
                onDismiss = onDismiss,
                searchable = false,
            )
        }

        PlaybackDialog.SEEK_CROSSFADE_DURATION -> {
            val ms by viewModel.seekCrossfadeMs.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.settings_seek_crossfade_duration_title),
                options = SeekCrossfadePolicy.DURATIONS_MS.map { VimoChoice(it, pauseFadeDurationLabel(it)) },
                selected = ms.toLong(),
                onSelect = viewModel::setSeekCrossfadeMs,
                onDismiss = onDismiss,
                searchable = false,
            )
        }

        PlaybackDialog.TRACK_GAP -> {
            val ms by viewModel.trackGapMs.collectAsStateWithLifecycle()
            VimoChoiceDialog(
                title = stringResource(R.string.settings_track_gap_title),
                options = TrackGapPolicy.DURATIONS_MS.map { VimoChoice(it, trackGapLabel(it)) },
                selected = ms.toLong(),
                onSelect = viewModel::setTrackGapMs,
                onDismiss = onDismiss,
                searchable = false,
            )
        }
    }
}

@Composable
internal fun trackGapLabel(ms: Long): String =
    if (ms <= 0L) stringResource(R.string.off) else stringResource(R.string.settings_seconds_value, (ms / MS_PER_SECOND).toString())

@Composable
internal fun crossfadeDurationLabel(ms: Long): String =
    if (ms < MS_PER_SECOND) {
        stringResource(R.string.settings_milliseconds_value, ms.toString())
    } else {
        stringResource(R.string.settings_seconds_value, (ms / MS_PER_SECOND).toString())
    }

@Composable
internal fun pauseFadeDurationLabel(ms: Long): String =
    if (ms < MS_PER_SECOND) {
        stringResource(R.string.settings_milliseconds_value, ms.toString())
    } else {
        stringResource(
            R.string.settings_seconds_value,
            NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(ms / MS_PER_SECOND.toDouble()),
        )
    }

@Composable
internal fun crossfadeCurveLabel(curve: CrossfadeCurve): String =
    stringResource(
        when (curve) {
            CrossfadeCurve.EQUAL_POWER -> R.string.crossfade_curve_equal_power
            CrossfadeCurve.S_CURVE -> R.string.crossfade_curve_s_curve
            CrossfadeCurve.HOLD -> R.string.crossfade_curve_hold
            CrossfadeCurve.GENTLE -> R.string.crossfade_curve_gentle
        },
    )

@Composable
private fun crossfadeCurveDetail(curve: CrossfadeCurve): String =
    stringResource(
        when (curve) {
            CrossfadeCurve.EQUAL_POWER -> R.string.crossfade_curve_equal_power_detail
            CrossfadeCurve.S_CURVE -> R.string.crossfade_curve_s_curve_detail
            CrossfadeCurve.HOLD -> R.string.crossfade_curve_hold_detail
            CrossfadeCurve.GENTLE -> R.string.crossfade_curve_gentle_detail
        },
    )

@Composable
private fun languageChoices(): List<VimoChoice<String>> =
    remember {
        LanguageCatalog.codes
            .map { code ->
                val localized = LanguageCatalog.displayName(code)
                val native = LanguageCatalog.nativeName(code)
                VimoChoice(code, localized, native.takeIf { it != localized })
            }.sortedBy { it.label }
    }

/**
 * Loop, advance, or advance on a timer. The timer's slider sits under the choices and only shows
 * for the timed mode; it commits when the drag ends.
 */
@Composable
private fun ShortsModeDialog(
    viewModel: PlaybackSettingsViewModel,
    onDismiss: () -> Unit,
) {
    val mode by viewModel.shortsPlaybackMode.collectAsStateWithLifecycle()
    val seconds by viewModel.shortsAutoScrollSeconds.collectAsStateWithLifecycle()
    VimoChoiceDialog(
        title = stringResource(R.string.player_settings_shorts_playback_mode_dialog_title),
        description = stringResource(R.string.player_settings_shorts_playback_mode_dialog_body),
        options = shortsPlaybackModeChoices(),
        selected = mode,
        onSelect = viewModel::setShortsPlaybackMode,
        onDismiss = onDismiss,
        dismissOnSelect = false,
        footer = {
            if (mode == ShortsPlaybackModes.AUTO_INTERVAL) {
                ShortsAutoScrollSlider(seconds, viewModel::setShortsAutoScrollSeconds, Modifier.padding(top = SliderTopPadding))
            }
        },
    )
}
