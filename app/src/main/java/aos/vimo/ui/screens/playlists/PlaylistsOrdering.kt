package aos.vimo.ui.screens.playlists

import aos.vimo.data.account.withAccountItems
import aos.vimo.data.model.PlaylistInfo
import aos.vimo.data.playlist.PlaylistListOrder
import aos.vimo.data.playlist.sortedFor
import aos.vimo.data.playlist.sortedWithAccount
import aos.vimo.ui.components.library.PlaylistOwnershipFilter

/**
 * Owned playlists lead saved ones in every order except [PlaylistListOrder.CUSTOM], where the
 * viewer's own arrangement decides. The signed-in account's own and saved ones go among them as [sortedWithAccount] places them.
 */
internal fun orderedPlaylists(
    owned: List<PlaylistInfo>,
    saved: List<PlaylistInfo>,
    filter: PlaylistOwnershipFilter,
    order: PlaylistListOrder,
    accountOwned: List<PlaylistInfo> = emptyList(),
    accountSaved: List<PlaylistInfo> = emptyList(),
): List<PlaylistInfo> =
    if (order == PlaylistListOrder.CUSTOM) {
        filter
            .select(owned.withAccountItems(accountOwned, PlaylistInfo::id), saved.withAccountItems(accountSaved, PlaylistInfo::id))
            .sortedFor(order)
    } else {
        filter.select(owned.sortedWithAccount(order, accountOwned), saved.sortedWithAccount(order, accountSaved))
    }
