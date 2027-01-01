package aos.vimo.ui.screens.settings.playback

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import aos.vimo.R
import aos.vimo.data.local.AudioBarTap
import aos.vimo.data.local.CommentProfileTap
import aos.vimo.data.local.ControlsShowDelay
import aos.vimo.data.local.NotificationButton
import aos.vimo.data.local.NotificationButtonPair
import aos.vimo.data.local.PinchZoomMode
import aos.vimo.data.local.PlayerSheetSpeed
import aos.vimo.data.local.SeekBarDrag
import aos.vimo.data.local.SpeedSwipeSide
import aos.vimo.player.musicvideo.MusicVideoQuality
import aos.vimo.player.stream.CaptionTrackResolver
import aos.vimo.ui.components.shared.playbackSpeedLabel
import aos.vimo.utils.LanguageCatalog
import aos.vimo.utils.formatMultiplierLabel

/** How long a pause must last before a video rewinds on resume: seconds, then minutes and seconds. */
@Composable
internal fun resumeRewindPauseLabel(seconds: Int): String {
    val minutes = seconds / 60
    val rest = seconds % 60
    return when {
        seconds <= 0 -> stringResource(R.string.settings_resume_rewind_any_pause)
        minutes == 0 -> pluralStringResource(R.plurals.player_settings_autoplay_countdown_seconds_template, seconds, seconds)
        rest == 0 -> pluralStringResource(R.plurals.duration_minutes, minutes, minutes)
        else -> stringResource(R.string.duration_minutes_seconds, minutes, rest)
    }
}

@Composable
internal fun countdownLabel(seconds: Int): String =
    if (seconds <= 0) {
        stringResource(R.string.player_settings_autoplay_countdown_none)
    } else {
        pluralStringResource(R.plurals.player_settings_autoplay_countdown_seconds_template, seconds, seconds)
    }

@Composable
internal fun longPressSpeedLabel(speed: Float): String =
    if (speed <= 0f) stringResource(R.string.player_appearance_long_press_speed_disabled) else playbackSpeedLabel(speed)

@Composable
internal fun speedSwipeSideLabel(side: SpeedSwipeSide): String =
    stringResource(
        when (side) {
            SpeedSwipeSide.OFF -> R.string.player_settings_speed_swipe_off
            SpeedSwipeSide.LEFT -> R.string.player_settings_speed_swipe_left
            SpeedSwipeSide.RIGHT -> R.string.player_settings_speed_swipe_right
        },
    )

@Composable
internal fun commentProfileTapLabel(tap: CommentProfileTap): String =
    stringResource(
        when (tap) {
            CommentProfileTap.TAP -> R.string.settings_comment_profile_tap_single
            CommentProfileTap.DOUBLE_TAP -> R.string.settings_comment_profile_tap_double
            CommentProfileTap.OFF -> R.string.settings_comment_profile_tap_off
        },
    )

@Composable
internal fun pinchZoomModeLabel(mode: PinchZoomMode): String =
    stringResource(
        when (mode) {
            PinchZoomMode.OFF -> R.string.settings_pinch_zoom_off
            PinchZoomMode.ZOOM_IN -> R.string.settings_pinch_zoom_in
            PinchZoomMode.ZOOM_IN_OUT -> R.string.settings_pinch_zoom_in_out
        },
    )

@Composable
internal fun speedSwipeStepLabel(step: Float): String =
    stringResource(R.string.player_settings_speed_swipe_step_value, formatMultiplierLabel(step))

@Composable
internal fun controlsShowDelayLabel(delay: ControlsShowDelay): String =
    when (delay) {
        ControlsShowDelay.INSTANT -> stringResource(R.string.player_settings_controls_show_delay_instant)
        ControlsShowDelay.SHORT, ControlsShowDelay.MEDIUM -> stringResource(R.string.settings_milliseconds_value, delay.storedMs.toString())
        ControlsShowDelay.DOUBLE_TAP -> stringResource(R.string.player_settings_controls_show_delay_double_tap)
    }

@Composable
internal fun doubleTapSeekLabel(seconds: Int): String =
    if (seconds <= 0) {
        stringResource(R.string.player_settings_double_tap_seek_off)
    } else {
        pluralStringResource(R.plurals.player_settings_autoplay_countdown_seconds_template, seconds, seconds)
    }

@Composable
internal fun audioLanguageLabel(code: String): String =
    if (code == PlaybackSettingsViewModel.ORIGINAL_AUDIO) {
        stringResource(R.string.player_settings_audio_original)
    } else {
        LanguageCatalog.displayName(code)
    }

@Composable
internal fun subtitleLanguageLabel(code: String): String =
    if (code == CaptionTrackResolver.NO_PREFERRED_LANGUAGE) {
        stringResource(R.string.player_settings_subtitle_language_none)
    } else {
        LanguageCatalog.displayName(code)
    }

@Composable
internal fun seekBarDragLabel(drag: SeekBarDrag): String =
    stringResource(
        when (drag) {
            SeekBarDrag.FROM_PLAYHEAD -> R.string.player_settings_seek_bar_drag_from_playhead
            SeekBarDrag.JUMP_TO_TOUCH -> R.string.player_settings_seek_bar_drag_jump
        },
    )

@Composable
internal fun seekBarDragDetail(drag: SeekBarDrag): String =
    stringResource(
        when (drag) {
            SeekBarDrag.FROM_PLAYHEAD -> R.string.player_settings_seek_bar_drag_from_playhead_detail
            SeekBarDrag.JUMP_TO_TOUCH -> R.string.player_settings_seek_bar_drag_jump_detail
        },
    )

@Composable
internal fun audioBarTapLabel(tap: AudioBarTap): String =
    stringResource(
        when (tap) {
            AudioBarTap.SOUND_ONLY_PLAYER -> R.string.player_settings_audio_bar_tap_sound_only
            AudioBarTap.CONTROL_CARD -> R.string.player_settings_audio_bar_tap_card
            AudioBarTap.VIDEO -> R.string.player_settings_audio_bar_tap_video
        },
    )

@Composable
internal fun sheetSpeedLabel(speed: PlayerSheetSpeed): String =
    stringResource(
        when (speed) {
            PlayerSheetSpeed.STANDARD -> R.string.player_settings_sheet_speed_standard
            PlayerSheetSpeed.FAST -> R.string.player_settings_sheet_speed_fast
        },
    )

@Composable
internal fun sheetSpeedDetail(speed: PlayerSheetSpeed): String =
    stringResource(
        when (speed) {
            PlayerSheetSpeed.STANDARD -> R.string.player_settings_sheet_speed_standard_detail
            PlayerSheetSpeed.FAST -> R.string.player_settings_sheet_speed_fast_detail
        },
    )

@Composable
internal fun audioBarTapDetail(tap: AudioBarTap): String =
    stringResource(
        when (tap) {
            AudioBarTap.SOUND_ONLY_PLAYER -> R.string.player_settings_audio_bar_tap_sound_only_detail
            AudioBarTap.CONTROL_CARD -> R.string.player_settings_audio_bar_tap_card_detail
            AudioBarTap.VIDEO -> R.string.player_settings_audio_bar_tap_video_detail
        },
    )

@Composable
internal fun musicVideoQualityLabel(quality: MusicVideoQuality): String =
    quality.height?.let { stringResource(R.string.quality_badge_height_template, it) } ?: stringResource(R.string.quality_auto)

@Composable
internal fun notificationButtonsLabel(buttons: NotificationButtonPair): String =
    stringResource(
        R.string.settings_notification_buttons_pair,
        notificationButtonLabel(buttons.first),
        notificationButtonLabel(buttons.second),
    )

@Composable
private fun notificationButtonLabel(button: NotificationButton): String =
    stringResource(
        when (button) {
            NotificationButton.LIKE -> R.string.like
            NotificationButton.REPEAT -> R.string.repeat
            NotificationButton.SHUFFLE -> R.string.shuffle
            NotificationButton.CLOSE -> R.string.close
        },
    )
