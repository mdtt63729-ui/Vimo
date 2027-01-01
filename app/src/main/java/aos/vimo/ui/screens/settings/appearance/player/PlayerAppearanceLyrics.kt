package aos.vimo.ui.screens.settings.appearance.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aos.vimo.R
import aos.vimo.data.local.LyricsBackgroundStyle
import aos.vimo.data.local.LyricsGlow
import aos.vimo.ui.components.musicplayer.lyrics.LyricsAlignments
import aos.vimo.ui.components.musicplayer.lyrics.lyricsAlignmentLabel
import aos.vimo.ui.components.musicplayer.lyrics.lyricsAnimationLabel
import aos.vimo.ui.components.musicplayer.lyrics.lyricsBackgroundLabel
import aos.vimo.ui.components.musicplayer.lyrics.lyricsColourLabel
import aos.vimo.ui.components.musicplayer.lyrics.lyricsGlowLabel
import aos.vimo.ui.components.settings.SettingsListScope
import aos.vimo.ui.components.settings.choice
import aos.vimo.ui.components.settings.switch
import aos.vimo.ui.components.settings.toggleGroup
import aos.vimo.ui.components.shared.VimoToggleOption
import aos.vimo.ui.screens.settings.index.PlayerAppearanceIndex

/** The choices the lyrics group offers, resolved once per screen. */
@Immutable
internal class LyricsLookOptions(
    val glow: List<VimoToggleOption<LyricsGlow>>,
    val background: List<VimoToggleOption<LyricsBackgroundStyle>>,
    val alignment: List<VimoToggleOption<String>>,
)

@Composable
internal fun rememberLyricsLookOptions(): LyricsLookOptions =
    LyricsLookOptions(
        glow = LyricsGlow.entries.map { VimoToggleOption(it, stringResource(lyricsGlowLabel(it))) },
        background = LyricsBackgroundStyle.entries.map { VimoToggleOption(it, stringResource(lyricsBackgroundLabel(it))) },
        alignment = LyricsAlignments.map { VimoToggleOption(it, stringResource(lyricsAlignmentLabel(it))) },
    )

/** How synced lyrics look and move, beside the music player's other looks. */
internal fun SettingsListScope.lyricsLookGroup(
    viewModel: PlayerAppearanceViewModel,
    options: LyricsLookOptions,
    onAnimationClick: () -> Unit,
    onColourClick: () -> Unit,
) = group(key = "player_appearance.lyrics", header = R.string.settings_section_lyrics) {
    choice(PlayerAppearanceIndex.lyricsAnimation, onClick = onAnimationClick) {
        val style by viewModel.lyricsAnimationStyle.collectAsStateWithLifecycle()
        stringResource(lyricsAnimationLabel(style))
    }
    choice(PlayerAppearanceIndex.lyricsColour, onClick = onColourClick) {
        val colour by viewModel.lyricsColour.collectAsStateWithLifecycle()
        stringResource(lyricsColourLabel(colour))
    }
    toggleGroup(PlayerAppearanceIndex.lyricsGlow, options.glow, viewModel.lyricsGlow, viewModel::setLyricsGlow)
    switch(PlayerAppearanceIndex.lyricsBlurOtherLines, viewModel.lyricsBlurOtherLines, viewModel::setLyricsBlurOtherLines)
    toggleGroup(PlayerAppearanceIndex.lyricsBackground, options.background, viewModel.lyricsBackground, viewModel::setLyricsBackground)
    toggleGroup(PlayerAppearanceIndex.lyricsAlignment, options.alignment, viewModel.lyricsTextAlign, viewModel::setLyricsTextAlign)
}
