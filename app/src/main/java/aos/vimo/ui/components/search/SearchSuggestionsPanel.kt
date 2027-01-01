package aos.vimo.ui.components.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import aos.vimo.R
import aos.vimo.data.local.SearchHistoryItem
import aos.vimo.data.local.SearchType
import aos.vimo.innertube.pages.search.SearchSuggestion
import aos.vimo.ui.components.layout.flowBottomContentPadding
import aos.vimo.ui.components.shared.DeepVimoState
import aos.vimo.ui.components.shared.VimoConfirmDialog
import aos.vimo.ui.components.shared.VimoSuggestionRow
import aos.vimo.ui.components.shared.VimoSwipeToDelete
import aos.vimo.ui.components.shared.VimoSwitchRow
import aos.vimo.ui.components.shared.deepVimoStatus
import aos.vimo.utils.NetworkState

/**
 * What the search screen shows before a query is submitted: the user's own history first, then
 * what YouTube suggests, on the screen's own background rather than a raised surface. When the
 * user turned it on in Settings, a Deep Vimo switch leads the list until they start typing.
 */
@Composable
fun SearchSuggestionsPanel(
    query: String,
    history: List<SearchHistoryItem>,
    suggestions: List<SearchSuggestion>,
    onSubmit: (String) -> Unit,
    onHistorySelect: (SearchHistoryItem) -> Unit,
    onFill: (String) -> Unit,
    onDeleteHistoryItem: (SearchHistoryItem) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
    deepVimo: DeepVimoState = DeepVimoState(),
    onDeepVimoChange: (Boolean) -> Unit = {},
    swipeToRemove: Boolean = true,
) {
    var showAllHistory by rememberSaveable { mutableStateOf(false) }
    val shownHistory = history.shownHistory(showAllHistory)
    val remoteRows = remember(suggestions, shownHistory) { suggestions.withoutShownHistory(shownHistory) { it.text } }
    // As YouTube does under Data Saver: a channel suggestion keeps its text and drops its picture.
    val context = LocalContext.current
    val showImages = remember(context) { !NetworkState.isDataSaverOn(context) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = flowBottomContentPadding()),
    ) {
        if (deepVimo.showOnSearch && query.isBlank()) {
            item(key = "deepflow") {
                VimoSwitchRow(
                    title = stringResource(R.string.deep_vimo_mode_title),
                    supportingText = deepVimoStatus(deepVimo) ?: stringResource(R.string.deep_vimo_mode_subtitle),
                    checked = deepVimo.active,
                    onCheckedChange = onDeepVimoChange,
                    leadingIcon = Icons.Outlined.VisibilityOff,
                    shape = MaterialTheme.shapes.large,
                    modifier =
                        Modifier
                            .animateItem()
                            .padding(horizontal = DeepVimoHorizontalPadding, vertical = DeepVimoVerticalPadding),
                )
            }
        }

        searchHistoryItems(
            query = query,
            history = history,
            showAll = showAllHistory,
            onShowAll = { showAllHistory = true },
            onSelect = onHistorySelect,
            onDeleteHistoryItem = onDeleteHistoryItem,
            onClearHistory = onClearHistory,
            swipeToRemove = swipeToRemove,
        )

        items(remoteRows, key = { "suggestion:${it.text}" }) { suggestion ->
            VimoSuggestionRow(
                text = suggestion.text,
                leadingIcon = Icons.Rounded.Search,
                onClick = { onSubmit(suggestion.text) },
                query = query,
                leadingImageUrl = suggestion.entity?.thumbnailUrl?.takeIf { showImages },
                supportingText = suggestion.entity?.description,
                trailingIcon = Icons.Rounded.NorthWest,
                trailingContentDescription = stringResource(R.string.resize_fill),
                onTrailingClick = { onFill(suggestion.text) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

/**
 * The "Recent searches" header and rows, for any search surface's lazy list. Only the newest few
 * are drawn until [onShowAll] asks for the rest, which then scroll with the list. With [swipeToRemove]
 * a row can also be swiped away, as well as removed with its close button.
 */
fun LazyListScope.searchHistoryItems(
    query: String,
    history: List<SearchHistoryItem>,
    showAll: Boolean,
    onShowAll: () -> Unit,
    onSelect: (SearchHistoryItem) -> Unit,
    onDeleteHistoryItem: (SearchHistoryItem) -> Unit,
    onClearHistory: () -> Unit,
    swipeToRemove: Boolean = true,
) {
    if (history.isEmpty()) return
    val shown = history.shownHistory(showAll)
    item(key = "history:header") { SearchHistoryHeader(onClearHistory, Modifier.animateItem()) }
    items(shown, key = { "history:${it.id}" }) { item ->
        VimoSwipeToDelete(
            enabled = swipeToRemove,
            onDelete = { onDeleteHistoryItem(item) },
            modifier = Modifier.animateItem(),
            shape = RectangleShape,
        ) {
            VimoSuggestionRow(
                text = item.query,
                leadingIcon = if (item.type == SearchType.VOICE) Icons.Rounded.Mic else Icons.Rounded.History,
                onClick = { onSelect(item) },
                query = query,
                supportingText = item.filters?.let { searchFilterSummary(it) },
                trailingIcon = Icons.Rounded.Close,
                trailingContentDescription = stringResource(R.string.remove),
                onTrailingClick = { onDeleteHistoryItem(item) },
            )
        }
    }
    if (shown.size < history.size) {
        item(key = "history:show-all") {
            TextButton(
                onClick = onShowAll,
                modifier = Modifier.animateItem().padding(start = ShowAllStartPadding),
            ) {
                Text(stringResource(R.string.recent_searches_show_all))
            }
        }
    }
}

@Composable
private fun SearchHistoryHeader(
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth().padding(start = HeaderStartPadding, end = HeaderEndPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.recent_searches),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { confirming = true }) {
            Text(stringResource(R.string.clear_search_history))
        }
    }
    if (confirming) {
        VimoConfirmDialog(
            title = stringResource(R.string.clear_history_dialog_title),
            text = stringResource(R.string.clear_history_dialog_text),
            confirmLabel = stringResource(R.string.clear),
            onConfirm = {
                confirming = false
                onClearHistory()
            },
            onDismiss = { confirming = false },
        )
    }
}

private val DeepVimoHorizontalPadding = 12.dp
private val DeepVimoVerticalPadding = 4.dp
private val HeaderStartPadding = 16.dp
private val HeaderEndPadding = 4.dp

// Puts the button label on the header title's 16 dp start line.
private val ShowAllStartPadding = 4.dp
