package aos.vimo.service

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import aos.vimo.player.RestoredMusicQueue
import aos.vimo.player.musicAudioUri
import aos.vimo.player.musicMediaItem

/**
 * The saved music queue as Media3 playback resumption wants it, so the system media controls and a
 * headset's play button bring music back after Vimo was closed or killed. The items are the ones the
 * app itself builds, and the song starts where it stopped.
 */
@OptIn(UnstableApi::class)
internal fun musicResumptionItems(restored: RestoredMusicQueue): MediaSession.MediaItemsWithStartPosition {
    val items = restored.queue.map { track -> musicMediaItem(track, musicAudioUri(track.videoId)).asPlayableLeaf() }
    val trackIndex = restored.track?.let { track -> restored.queue.indexOfFirst { it.videoId == track.videoId } } ?: -1
    return MediaSession.MediaItemsWithStartPosition(
        items,
        if (trackIndex >= 0) trackIndex else restored.index,
        restored.resumePositionMs,
    )
}

// System UI asks for the recent item through LibraryResult.ofItemList, which rejects items without both flags.
private fun MediaItem.asPlayableLeaf(): MediaItem =
    buildUpon()
        .setMediaMetadata(
            mediaMetadata
                .buildUpon()
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .build(),
        ).build()
