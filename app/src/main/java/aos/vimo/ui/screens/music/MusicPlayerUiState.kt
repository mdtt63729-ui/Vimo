package aos.vimo.ui.screens.music

import aos.vimo.data.local.LYRICS_ALIGN_CENTER
import aos.vimo.data.local.LyricsAnimationStyle
import aos.vimo.data.local.LyricsBackgroundStyle
import aos.vimo.data.local.LyricsGlow
import aos.vimo.data.lyrics.LyricsCandidate
import aos.vimo.data.lyrics.LyricsEntry
import aos.vimo.data.music.model.MusicTrack
import aos.vimo.innertube.pages.RadioFilter
import aos.vimo.player.RepeatMode

data class MusicPlayerUiState(
    val currentTrack: MusicTrack? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playWhenReady: Boolean = false,
    val duration: Long = 0,
    val queue: List<MusicTrack> = emptyList(),
    val autoplaySuggestions: List<MusicTrack> = emptyList(),
    val currentQueueIndex: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isLiked: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val lyrics: String? = null,
    val syncedLyrics: List<LyricsEntry> = emptyList(),
    val isLyricsLoading: Boolean = false,
    val playingFrom: String = "",
    val endlessRadioEnabled: Boolean = true,
    val isRadioLoading: Boolean = false,
    val radioFilters: List<RadioFilter> = emptyList(),
    val downloadedTrackIds: Set<String> = emptySet(),
    val lyricsProviderName: String = "",
    val lyricsSyncOffsetMs: Long = 0L,
    val lyricsTextAlign: String = LYRICS_ALIGN_CENTER,
    val lyricsShowTranslation: Boolean = true,
    val lyricsShowRomanization: Boolean = true,
    val lyricsAutoRomanize: Boolean = false,
    val lyricsRomanizationOnly: Boolean = false,
    val lyricsBlurOtherLines: Boolean = true,
    val lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.CADENCE,
    val lyricsGlow: LyricsGlow = LyricsGlow.NORMAL,
    val lyricsBackground: LyricsBackgroundStyle = LyricsBackgroundStyle.SOLID,
    val lyricsCandidates: List<LyricsCandidate> = emptyList(),
    val isBrowsingLyrics: Boolean = false,
) {
    /**
     * Playing, or only buffering on the way to playing (a seek buffers even inside the loaded range). Motion
     * that follows playback keys off this, so a seek doesn't stop and restart it.
     */
    val isPlaybackActive: Boolean get() = isPlaying || (playWhenReady && isBuffering)
}
