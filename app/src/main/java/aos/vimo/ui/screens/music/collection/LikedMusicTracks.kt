package aos.vimo.ui.screens.music.collection

import aos.vimo.data.account.AccountListRead
import aos.vimo.data.account.mergedCount
import aos.vimo.data.account.withAccountItems
import aos.vimo.data.local.LikedVideoInfo
import aos.vimo.data.model.toMusicTrack
import aos.vimo.data.music.model.MusicTrack
import aos.vimo.data.music.model.PlaylistDetails
import aos.vimo.data.music.model.toMusicTrack

/**
 * Liked songs in the order they were liked. A song also kept in the music favorites comes with the
 * album, artists and length saved there; any other is built from what its like recorded.
 */
internal fun likedMusicTracks(
    liked: List<LikedVideoInfo>,
    favorites: List<MusicTrack>,
): List<MusicTrack> {
    val saved = favorites.associateBy { it.videoId }
    return liked.map { saved[it.videoId] ?: it.toMusicTrack() }
}

/** Liked music as a collection: Vimo's own likes, then the account's that Vimo does not have. */
internal fun likedCollection(
    id: String,
    title: String,
    own: List<MusicTrack>,
    onAccount: AccountListRead,
): PlaylistDetails {
    val tracks = own.withAccountItems(onAccount.videos.map { it.toMusicTrack() }, MusicTrack::videoId)
    return PlaylistDetails(
        id = id,
        title = title,
        thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl.orEmpty(),
        author = "",
        trackCount = mergedCount(tracks.size, onAccount),
        tracks = tracks,
        continuation = ACCOUNT_LIKES_CONTINUATION.takeIf { onAccount.hasMore },
    )
}
