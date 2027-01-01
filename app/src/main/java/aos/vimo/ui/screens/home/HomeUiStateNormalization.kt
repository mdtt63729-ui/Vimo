package aos.vimo.ui.screens.home

import aos.vimo.data.local.VideoHistoryEntry
import aos.vimo.data.model.Video
import aos.vimo.data.model.distinctByNonBlankKeyOrSelf

internal fun HomeUiState.withUniqueLazyContent(): HomeUiState {
    val uniqueVideos = videos.distinctByNonBlankKeyOrSelf(Video::id)
    val uniqueShorts = shorts.distinctByNonBlankKeyOrSelf(Video::id)
    val uniqueHistory = continueWatchingVideos.distinctByNonBlankKeyOrSelf(VideoHistoryEntry::videoId)
    return if (
        uniqueVideos === videos &&
        uniqueShorts === shorts &&
        uniqueHistory === continueWatchingVideos
    ) {
        this
    } else {
        copy(
            videos = uniqueVideos,
            shorts = uniqueShorts,
            continueWatchingVideos = uniqueHistory,
        )
    }
}

/** The state after a load that brought no videos: a feed already on screen stays, an empty page carries [error]. */
internal fun HomeUiState.settledWithoutFeed(error: String): HomeUiState =
    if (isVimoFeed && videos.isNotEmpty()) {
        copy(isLoading = false, isRefreshing = false, error = null)
    } else {
        copy(isLoading = false, isRefreshing = false, hasMorePages = false, isVimoFeed = false, error = error)
    }
