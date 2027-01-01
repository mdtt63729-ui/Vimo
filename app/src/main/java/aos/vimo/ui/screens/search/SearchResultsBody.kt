package aos.vimo.ui.screens.search

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import aos.vimo.R
import aos.vimo.data.local.ContentType
import aos.vimo.data.local.HomeFeedColumns
import aos.vimo.data.local.SearchFilter
import aos.vimo.data.local.WatchState
import aos.vimo.data.model.Channel
import aos.vimo.data.model.Playlist
import aos.vimo.data.model.Video
import aos.vimo.data.paging.SearchResultItem
import aos.vimo.data.paging.supportsVideoFilters
import aos.vimo.data.shorts.queue.ShortsQueueSource
import aos.vimo.ui.components.FEED_MAX_AUTO_COLUMNS
import aos.vimo.ui.components.FeedCardMinWidth
import aos.vimo.ui.components.layout.navigation.LocalMediaNavigator
import aos.vimo.ui.components.rememberFeedGridLayout
import aos.vimo.ui.components.search.SearchCorrectionRow
import aos.vimo.ui.components.search.SearchFilterBar
import aos.vimo.ui.components.search.SearchResultActions
import aos.vimo.ui.components.search.SearchResults
import aos.vimo.ui.components.search.SearchShortsGrid
import aos.vimo.ui.components.shared.FeedGridSkeleton
import aos.vimo.ui.components.shared.VimoEmptyState
import aos.vimo.ui.components.shared.VimoErrorState
import aos.vimo.ui.components.shared.RetryWhenBackOnline
import aos.vimo.ui.components.shared.SubscriptionBellViewModel
import aos.vimo.ui.components.shared.quickactions.QuickActionsViewModel
import aos.vimo.ui.components.shared.sharedSubscriptionBellViewModel
import aos.vimo.utils.LoadErrorKind
import aos.vimo.utils.YouTubeLink
import aos.vimo.utils.parseYouTubeLink

private val FilterBarVerticalPadding = 4.dp
private val NoteHorizontalPadding = 16.dp
private val NoteVerticalPadding = 8.dp

/**
 * Runs typed text as a search with the given filters, or opens it when it is a YouTube link, the way
 * every search field in the app treats a pasted link.
 */
@Composable
internal fun rememberSearchSubmitter(
    viewModel: SearchViewModel,
    state: SearchScreenState,
    quickActions: QuickActionsViewModel,
    onNewSearch: ((String, SearchFilter) -> Unit)? = null,
): (String, SearchFilter) -> Unit {
    val mediaNavigator = LocalMediaNavigator.current
    return remember(viewModel, state, quickActions, mediaNavigator, onNewSearch) {
        { raw, filters ->
            val text = raw.trim()
            val link = parseYouTubeLink(text)
            val search: (String) -> Unit = { query ->
                val shown = viewModel.uiState.value.query
                if (onNewSearch == null || shown.isBlank() || query.trim() == shown.trim()) {
                    state.onSubmit(query)
                    viewModel.submit(query, filters)
                } else {
                    // A new search gets its own page; this one goes back to its own results for Back to find.
                    state.returnTo(shown)
                    onNewSearch(query, filters)
                }
            }
            when {
                text.isEmpty() -> Unit
                link == null -> search(text)
                link is YouTubeLink.Search -> search(link.query)
                !mediaNavigator.openLink(link) -> quickActions.announce(R.string.link_not_supported)
            }
        }
    }
}

/**
 * A finished search: the filter bar over the results, through their loading, error and empty states.
 * [maxAutoColumns] and [minCellWidth] size the grid the way the caller's canvas needs.
 */
@Composable
internal fun ColumnScope.SearchResultsBody(
    viewModel: SearchViewModel,
    filters: SearchFilter,
    shortsEnabled: Boolean,
    isGridMode: Boolean,
    feedColumns: HomeFeedColumns,
    pagingItems: LazyPagingItems<SearchResultItem>,
    gridState: LazyGridState,
    quickActions: QuickActionsViewModel,
    onVideoClick: (Video) -> Unit,
    onChannelClick: (Channel) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onShortsQueue: (ShortsQueueSource) -> Unit,
    dismissKeyboard: () -> Unit,
    onSearch: (String) -> Unit,
    maxAutoColumns: Int = FEED_MAX_AUTO_COLUMNS,
    minCellWidth: Dp = FeedCardMinWidth,
    bell: SubscriptionBellViewModel = sharedSubscriptionBellViewModel(),
) {
    val subscribedIds by quickActions.subscribedChannelIds.collectAsStateWithLifecycle()
    val notifyingIds by bell.notifyingChannelIds.collectAsStateWithLifecycle()
    val currentOnVideoClick by rememberUpdatedState(onVideoClick)

    SearchFilterBar(
        filter = filters,
        shortsEnabled = shortsEnabled,
        onFilterChange = viewModel::updateFilters,
        modifier = Modifier.padding(vertical = FilterBarVerticalPadding),
    )

    RetryWhenBackOnline(pagingItems)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    uiState.header.correction
        ?.takeUnless { uiState.exactQuery }
        ?.let { correction ->
            SearchCorrectionRow(
                correction = correction,
                onSearchExactly = viewModel::searchExactly,
                onSearchCorrected = onSearch,
            )
        }
    if (uiState.musicFallback) MusicResultsNote()

    val refreshState = pagingItems.loadState.refresh
    BoxWithConstraints(modifier = Modifier.weight(1f)) {
        val feedLayout = rememberFeedGridLayout(maxWidth, feedColumns, maxAutoColumns, minCellWidth)
        val actions =
            remember(feedLayout, subscribedIds, notifyingIds) {
                SearchResultActions(
                    onVideoClick = { currentOnVideoClick(it) },
                    onShortsClick = { shelf, tapped ->
                        onShortsQueue(viewModel.shortsShelfSource(shelf, tapped))
                    },
                    onChannelClick = onChannelClick,
                    onPlaylistClick = onPlaylistClick,
                    dismissKeyboard = dismissKeyboard,
                    isSubscribed = { it in subscribedIds },
                    onSubscribeToggle = { channel ->
                        quickActions.toggleSubscription(channel.id, channel.name, channel.thumbnailUrl)
                    },
                    isNotifying = { it in notifyingIds },
                    onNotificationChange = { channel, enabled -> bell.setNotifications(channel.id, enabled) },
                    onPostClick = viewModel.postComments::open,
                )
            }

        when {
            refreshState is LoadState.Loading -> {
                FeedGridSkeleton(layout = feedLayout, listMode = isGridMode)
            }

            refreshState is LoadState.Error && pagingItems.itemCount == 0 -> {
                VimoErrorState(
                    error = stringResource(LoadErrorKind.of(refreshState.error).messageRes(R.string.search_failed)),
                    onRetry = pagingItems::retry,
                )
            }

            pagingItems.itemCount == 0 -> {
                VimoEmptyState(
                    title = stringResource(filters.emptyResultsRes()),
                    icon = Icons.Rounded.Search,
                )
            }

            filters.contentType == ContentType.SHORTS -> {
                SearchShortsGrid(pagingItems, gridState, feedLayout, actions)
            }

            else -> {
                SearchResults(pagingItems, gridState, feedLayout, isGridMode, actions)
            }
        }
    }
}

@Composable
private fun MusicResultsNote() {
    Text(
        text = stringResource(R.string.search_age_check_music_results),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = NoteHorizontalPadding, vertical = NoteVerticalPadding),
    )
}

private fun SearchFilter.emptyResultsRes(): Int =
    when {
        !contentType.supportsVideoFilters() -> R.string.no_results_found
        watchState == WatchState.WATCHED -> R.string.search_watch_empty_watched
        watchState == WatchState.UNWATCHED -> R.string.search_watch_empty_unwatched
        else -> R.string.no_results_found
    }
