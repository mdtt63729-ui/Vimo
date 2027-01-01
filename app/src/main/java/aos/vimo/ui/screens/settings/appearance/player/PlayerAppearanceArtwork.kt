package aos.vimo.ui.screens.settings.appearance.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import aos.vimo.R
import aos.vimo.data.music.artwork.ArtworkLoopQuality
import aos.vimo.data.music.artwork.ArtworkSource
import aos.vimo.data.music.artwork.MusicVideoArtworkLength
import aos.vimo.data.music.artwork.MusicVideoArtworkOptions
import aos.vimo.data.music.artwork.MusicVideoArtworkQuality
import aos.vimo.data.music.artwork.RankedArtworkSource
import aos.vimo.data.music.artwork.enabledSources
import aos.vimo.ui.components.settings.SettingsGroupScope
import aos.vimo.ui.components.settings.nav
import aos.vimo.ui.components.settings.switch
import aos.vimo.ui.components.settings.toggleGroup
import aos.vimo.ui.components.shared.VimoToggleOption
import aos.vimo.ui.components.shared.artworkSourceLabel
import aos.vimo.ui.screens.settings.index.PlayerAppearanceIndex

/** The choices the animated artwork rows offer, resolved once per screen. */
@Immutable
internal class ArtworkOptions(
    val quality: List<VimoToggleOption<ArtworkLoopQuality>>,
    val videoQuality: List<VimoToggleOption<MusicVideoArtworkQuality>>,
    val videoLength: List<VimoToggleOption<MusicVideoArtworkLength>>,
    val fullVideoCost: String,
)

@Composable
internal fun rememberArtworkOptions(): ArtworkOptions =
    ArtworkOptions(
        quality = ArtworkLoopQuality.entries.map { VimoToggleOption(it, stringResource(artworkQualityLabel(it))) },
        videoQuality =
            MusicVideoArtworkQuality.entries.map {
                VimoToggleOption(it, stringResource(R.string.quality_badge_height_template, it.maxHeight))
            },
        videoLength =
            listOf(
                VimoToggleOption(
                    MusicVideoArtworkLength.SHORT_CLIPS,
                    stringResource(R.string.player_appearance_music_video_artwork_short_clips),
                ),
                VimoToggleOption(
                    MusicVideoArtworkLength.FULL_VIDEO,
                    stringResource(R.string.player_appearance_music_video_artwork_full_video),
                ),
            ),
        fullVideoCost = stringResource(R.string.player_appearance_music_video_artwork_full_video_cost),
    )

private fun artworkQualityLabel(quality: ArtworkLoopQuality): Int =
    when (quality) {
        ArtworkLoopQuality.AUTO -> R.string.player_appearance_animated_artwork_quality_auto
        ArtworkLoopQuality.LOW -> R.string.player_appearance_animated_artwork_quality_low
        ArtworkLoopQuality.MEDIUM -> R.string.player_appearance_animated_artwork_quality_medium
        ArtworkLoopQuality.HIGH -> R.string.player_appearance_animated_artwork_quality_high
    }

/**
 * The animated artwork switch and, while it is on, the ranked sources and how loops are fetched. A Canvas comes
 * in one size, so quality only shows while Apple Music's loops can play, and music video rows while music
 * videos are one of the sources. Full video says what it costs, since it downloads the whole video.
 */
internal fun SettingsGroupScope.animatedArtworkRows(
    viewModel: PlayerAppearanceViewModel,
    enabled: Boolean,
    sources: List<RankedArtworkSource>,
    musicVideo: MusicVideoArtworkOptions,
    options: ArtworkOptions,
    onOpenSources: () -> Unit,
) {
    switch(PlayerAppearanceIndex.animatedArtwork, enabled, viewModel::setAnimatedArtwork)
    if (!enabled) return
    nav(
        PlayerAppearanceIndex.animatedArtworkSources,
        onClick = onOpenSources,
        valueText = {
            sources.enabledSources
                .map { stringResource(artworkSourceLabel(it)) }
                .ifEmpty { listOf(stringResource(R.string.player_appearance_animated_artwork_sources_none)) }
                .joinToString(", ")
        },
    )
    if (ArtworkSource.MUSIC_VIDEO in sources.enabledSources) {
        toggleGroup(
            PlayerAppearanceIndex.musicVideoArtworkQuality,
            options.videoQuality,
            musicVideo.quality,
            viewModel::setMusicVideoArtworkQuality,
        )
        toggleGroup(
            PlayerAppearanceIndex.musicVideoArtworkLength,
            options.videoLength,
            musicVideo.length,
            viewModel::setMusicVideoArtworkLength,
            summary = options.fullVideoCost.takeIf { musicVideo.length == MusicVideoArtworkLength.FULL_VIDEO },
        )
    }
    if (ArtworkSource.APPLE_MUSIC in sources.enabledSources) {
        toggleGroup(
            PlayerAppearanceIndex.animatedArtworkQuality,
            options.quality,
            viewModel.animatedArtworkQuality,
            viewModel::setAnimatedArtworkQuality,
        )
    }
    switch(PlayerAppearanceIndex.animatedArtworkWifiOnly, viewModel.animatedArtworkWifiOnly, viewModel::setAnimatedArtworkWifiOnly)
}
