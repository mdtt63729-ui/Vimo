package aos.vimo.ui.screens.library

import aos.vimo.data.account.AccountListRead
import aos.vimo.data.account.mergedCount
import aos.vimo.data.account.mixedWithAccount
import aos.vimo.data.account.withAccountHistory
import aos.vimo.data.account.withAccountItems
import aos.vimo.data.local.LikedVideoInfo
import aos.vimo.data.local.VideoHistoryEntry
import aos.vimo.data.model.Video
import aos.vimo.data.model.toVideo
import aos.vimo.data.music.model.toMusicTrack
import aos.vimo.ui.components.library.LibraryMediaItem
import aos.vimo.ui.components.library.toLibraryMediaItem

/** One Library list with the account's items among Vimo's own, and the whole list's length for its count. */
internal data class LibraryList<T>(
    val items: List<T>,
    val count: Int,
)

internal fun mergedVideos(
    own: List<Video>,
    account: AccountListRead,
): LibraryList<Video> {
    val merged = own.mixedWithAccount(account)
    return LibraryList(merged, mergedCount(merged.size, account))
}

internal fun mergedLikedVideos(
    liked: List<LikedVideoInfo>,
    account: AccountListRead,
): LibraryList<Video> {
    val merged = liked.filterNot { it.isMusic }.map { it.toVideo() }.withAccountItems(account.videos, Video::id)
    return LibraryList(merged, mergedCount(merged.size, account))
}

internal fun mergedLikedMusic(
    liked: List<LikedVideoInfo>,
    account: AccountListRead,
): LibraryList<LibraryMediaItem> {
    val own = liked.filter { it.isMusic }.map { it.toLibraryMediaItem() }
    val merged = own.withAccountItems(account.videos.map { LibraryMediaItem.MusicItem(it.toMusicTrack()) }, LibraryMediaItem::key)
    return LibraryList(merged, mergedCount(merged.size, account))
}

/** Vimo's recent history with the account's, newest first, as the Library shelf shows it. */
internal fun mergedRecentHistory(
    recent: List<VideoHistoryEntry>,
    account: AccountListRead,
    limit: Int,
    nowMs: Long,
): List<VideoHistoryEntry> {
    if (account.videos.isEmpty()) return recent
    return withAccountHistory(recent, account.videos, nowMs, account.days, positions = account.positions)
        .sortedByDescending { it.timestamp }
        .take(limit)
}
