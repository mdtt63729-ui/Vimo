package aos.vimo.data.account

import aos.vimo.data.local.PlaylistRepository
import aos.vimo.data.localmedia.LocalMediaIds
import aos.vimo.data.model.PlaylistInfo
import kotlinx.coroutines.flow.first

/**
 * Makes Vimo's [playlist] on the account, YouTube Music for [music] and YouTube otherwise, with the same name,
 * description and songs in their order, then takes them out of Vimo. Songs from the device stay in Vimo's copy, as
 * YouTube cannot hold them; a copy with none is deleted. False when YouTube refused or there was nothing it could hold.
 */
suspend fun AccountPlaylists.moveFromVimo(
    repository: PlaylistRepository,
    playlist: PlaylistInfo,
    music: Boolean,
): Boolean {
    val (onDevice, online) = repository.getPlaylistVideosFlow(playlist.id).first().partition { LocalMediaIds.isLocal(it.id) }
    if (online.isEmpty() && onDevice.isNotEmpty()) return false
    create(playlist.name, playlist.description, music, online.map { it.id }) ?: return false
    if (onDevice.isEmpty()) {
        repository.deletePlaylist(playlist.id)
    } else {
        online.forEach { repository.removeVideoFromPlaylist(playlist.id, it.id) }
    }
    return true
}
