package aos.vimo.ui.components.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import aos.vimo.R
import aos.vimo.data.local.ContentType
import aos.vimo.data.local.Duration
import aos.vimo.data.local.SearchFilter
import aos.vimo.data.local.SortType
import aos.vimo.data.local.UploadDate
import aos.vimo.data.local.WatchState

/** What [this] narrows, in dialog order. Channels and playlists ignore duration and date, so those are left out there. */
internal fun SearchFilter.summaryLabelRes(): List<Int> =
    buildList {
        if (contentType != ContentType.ALL) add(contentType.labelRes())
        if (contentType != ContentType.CHANNELS && contentType != ContentType.PLAYLISTS) {
            if (duration != Duration.ANY) add(duration.labelRes())
            if (uploadDate != UploadDate.ANY) add(uploadDate.labelRes())
            if (watchState != WatchState.ANY) add(watchState.labelRes())
        }
        if (sortType != SortType.RELEVANCE) add(sortType.labelRes())
        features.sorted().forEach { add(it.labelRes()) }
    }

/** One line naming a history entry's filters, or null when it ran unfiltered. */
@Composable
internal fun searchFilterSummary(filter: SearchFilter): String? {
    val labels = filter.summaryLabelRes().map { stringResource(it) }
    if (labels.isEmpty()) return null
    return labels.joinToString(stringResource(R.string.list_separator_dot))
}
