package aos.vimo.ui.screens.music

import aos.vimo.data.local.PlaylistRepository
import aos.vimo.data.music.model.PlaylistDetails
import aos.vimo.data.music.podcast.MusicPodcastLibrary
import aos.vimo.ui.screens.music.collection.isPodcast
import aos.vimo.ui.screens.music.collection.toStoredVideo

/** Saves an album, playlist or podcast to the library with its tracks, so it plays offline from the library. */
internal suspend fun PlaylistRepository.saveMusicCollection(
    details: PlaylistDetails,
    podcasts: MusicPodcastLibrary,
) {
    saveExternalPlaylist(
        id = details.id,
        name = details.title,
        description = details.description.orEmpty(),
        thumbnailUrl = details.thumbnailUrl,
        isMusic = true,
        videos = details.tracks.map { it.toStoredVideo() },
    )
    if (details.isPodcast()) keepShow(details, podcasts)
}

/** Remembers a saved playlist as a podcast, under the show's own artwork: a playlist wears its first entry's. */
internal suspend fun PlaylistRepository.keepShow(
    show: PlaylistDetails,
    podcasts: MusicPodcastLibrary,
) {
    podcasts.keepShow(show.id)
    if (show.thumbnailUrl.isBlank()) return
    val stored = getPlaylistEntity(show.id) ?: return
    if (stored.customCover.isNullOrBlank()) setCustomCover(show.id, show.thumbnailUrl)
}
