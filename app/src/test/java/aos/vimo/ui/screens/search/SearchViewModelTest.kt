package aos.vimo.ui.screens.search

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import aos.vimo.data.contentfilter.MembersOnlyFilter
import aos.vimo.data.engagement.HiddenContentStore
import aos.vimo.data.local.ContentType
import aos.vimo.data.local.Duration
import aos.vimo.data.local.PlayerPreferences
import aos.vimo.data.local.PrivacyGate
import aos.vimo.data.local.SearchFilter
import aos.vimo.data.local.SearchHistoryItem
import aos.vimo.data.local.SearchHistoryRepository
import aos.vimo.data.local.SearchHistoryScope
import aos.vimo.data.local.SortType
import aos.vimo.data.local.UploadDate
import aos.vimo.data.recommendation.VimoNeuroEngine
import aos.vimo.data.search.SearchSuggestionsRepository
import aos.vimo.data.shorts.ShortsContentFilter
import aos.vimo.data.shorts.queue.ShortsQueueHandoff
import aos.vimo.innertube.pages.search.SearchSuggestion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val suggestions: SearchSuggestionsRepository = mockk(relaxed = true)
    private val context: Context = mockk(relaxed = true)
    private val history: SearchHistoryRepository = mockk(relaxed = true)
    private val preferences: PlayerPreferences = mockk(relaxed = true)

    private var deepVimo = false
    private val privacyGate =
        PrivacyGate(
            deepVimoActive = { deepVimo },
            watchHistoryPaused = { false },
            scrobbleDuringDeepVimo = { false },
        )

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        SearchViewModel(
            context,
            suggestions,
            ShortsContentFilter(flowOf(true)),
            ShortsQueueHandoff(),
            history,
            mockk(relaxed = true),
            mockk(relaxed = true),
            mockk(relaxed = true),
            preferences,
            privacyGate,
            savedState,
            HiddenContentStore(CoroutineScope(Dispatchers.Unconfined)),
            MembersOnlyFilter(flowOf(false), CoroutineScope(Dispatchers.Unconfined)),
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        // A real engine built on the mocked context reads DataStore on its own scope and fails there,
        // which surfaces as an uncaught exception in whichever runTest comes next.
        mockkObject(VimoNeuroEngine.Companion)
        coEvery { VimoNeuroEngine.onSearchQuery(any(), any()) } just runs
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `search opens the keyboard only while the setting is on`() =
        runTest(testDispatcher) {
            every { preferences.searchAutoKeyboard } returns flowOf(false)
            assertThat(viewModel().opensKeyboard()).isFalse()

            every { preferences.searchAutoKeyboard } returns flowOf(true)
            assertThat(viewModel().opensKeyboard()).isTrue()
        }

    @Test
    fun `initial ui state has an empty query and no narrowing`() {
        val viewModel = viewModel()

        assertThat(viewModel.uiState.value.query).isEmpty()
        assertThat(viewModel.uiState.value.filters).isEqualTo(SearchFilter.DEFAULT)
        assertThat(viewModel.uiState.value.filters.isDefault).isTrue()
    }

    @Test
    fun `a submitted search is kept in history with its filters`() =
        runTest(testDispatcher) {
            val filters = SearchFilter(duration = Duration.OVER_20_MINUTES, uploadDate = UploadDate.TODAY)
            viewModel().submit("world news", filters)
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify(exactly = 1) { history.saveSearchQuery("world news", filters = filters) }
        }

    @Test
    fun `an undone removal puts the same search back`() =
        runTest(testDispatcher) {
            val item = SearchHistoryItem(id = "a1", query = "world news", timestamp = 1_000L)
            val viewModel = viewModel()
            viewModel.deleteHistoryItem(item)
            viewModel.restoreHistoryItem(item)
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify(exactly = 1) { history.deleteSearchItem("a1") }
            coVerify(exactly = 1) { history.importSearches(listOf(item), SearchHistoryScope.VIDEO) }
        }

    @Test
    fun `Deep Vimo keeps a submitted search and its filter changes out of history`() =
        runTest(testDispatcher) {
            deepVimo = true
            val viewModel = viewModel()
            viewModel.submit("world news", SearchFilter.DEFAULT)
            viewModel.updateFilters(SearchFilter(uploadDate = UploadDate.TODAY))
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify(exactly = 0) { history.saveSearchQuery(any(), any(), any(), any()) }
        }

    @Test
    fun `changing filters after a search updates its history entry`() =
        runTest(testDispatcher) {
            val viewModel = viewModel()
            viewModel.submit("world news", SearchFilter.DEFAULT)
            val narrowed = SearchFilter(uploadDate = UploadDate.TODAY)
            viewModel.updateFilters(narrowed)
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify(exactly = 1) { history.saveSearchQuery("world news", filters = narrowed) }
        }

    @Test
    fun `a search typed on TV is not written to history`() =
        runTest(testDispatcher) {
            viewModel().search("world n")
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify(exactly = 0) { history.saveSearchQuery(any(), any(), any(), any()) }
        }

    @Test
    fun `search with valid query updates uiState`() {
        val viewModel = viewModel()
        viewModel.search("Kotlin Compose")

        assertThat(viewModel.uiState.value.query).isEqualTo("Kotlin Compose")
    }

    @Test
    fun `search with empty query resets uiState`() {
        val viewModel = viewModel()
        viewModel.search("Kotlin")
        viewModel.search("")

        assertThat(viewModel.uiState.value.query).isEmpty()
        assertThat(viewModel.uiState.value.filters).isEqualTo(SearchFilter.DEFAULT)
    }

    @Test
    fun `updateFilters updates filters in uiState when query is active`() {
        val viewModel = viewModel()
        viewModel.search("Music")

        val filter = SearchFilter(contentType = ContentType.VIDEOS)
        viewModel.updateFilters(filter)

        assertThat(viewModel.uiState.value.filters).isEqualTo(filter)
    }

    @Test
    fun `clearSearch resets search query and filters`() {
        val viewModel = viewModel()
        viewModel.search("Android", SearchFilter(contentType = ContentType.PLAYLISTS))

        viewModel.clearSearch()

        assertThat(viewModel.uiState.value.query).isEmpty()
        assertThat(viewModel.uiState.value.filters).isEqualTo(SearchFilter.DEFAULT)
    }

    @Test
    fun `a filter change keeps the query it was applied to`() {
        val viewModel = viewModel()
        viewModel.search("bodybuilding")

        viewModel.updateFilters(SearchFilter(sortType = SortType.VIEW_COUNT))

        assertThat(viewModel.uiState.value.query).isEqualTo("bodybuilding")
        assertThat(viewModel.uiState.value.filters.sortType).isEqualTo(SortType.VIEW_COUNT)
    }

    @Test
    fun `counts the active narrowing choices for the filter button`() {
        val filter =
            SearchFilter(
                contentType = ContentType.VIDEOS,
                sortType = SortType.VIEW_COUNT,
                features = setOf(aos.vimo.data.local.SearchFeature.FOUR_K),
            )

        assertThat(filter.activeCount).isEqualTo(3)
        assertThat(filter.isDefault).isFalse()
    }

    @Test
    fun `searching exactly keeps the filters, survives a filter change and ends with a new search`() =
        runTest(testDispatcher) {
            val viewModel = viewModel()
            val filters = SearchFilter(uploadDate = UploadDate.TODAY)
            viewModel.search("minecarft speedrun", filters)

            viewModel.searchExactly("minecarft speedrun")
            assertThat(viewModel.uiState.value.exactQuery).isTrue()
            assertThat(viewModel.uiState.value.filters).isEqualTo(filters)

            viewModel.updateFilters(filters.copy(contentType = ContentType.VIDEOS))
            assertThat(viewModel.uiState.value.exactQuery).isTrue()

            viewModel.search("minecraft speedrun")
            assertThat(viewModel.uiState.value.exactQuery).isFalse()
        }

    @Test
    fun `suggestions come from the one suggestions repository`() =
        runTest {
            val expected = listOf(SearchSuggestion("kotlin tutorial"), SearchSuggestion("kotlin android"))
            coEvery { suggestions.suggestions("kotlin") } returns expected

            val result = viewModel().getSearchSuggestions("kotlin")

            assertThat(result).isEqualTo(expected)
            coVerify(exactly = 1) { suggestions.suggestions("kotlin") }
        }

    @Test
    fun `a failed suggestions request reports no rows rather than an empty list`() =
        runTest {
            coEvery { suggestions.suggestions(any()) } returns null

            assertThat(viewModel().getSearchSuggestions("kotlin")).isNull()
        }

    @Test
    fun `a search page opened for a query runs it once with its filters`() =
        runTest(testDispatcher) {
            val filters = SearchFilter(uploadDate = UploadDate.TODAY)
            val savedState = SavedStateHandle(mapOf(SEARCH_QUERY_ARG to "world news", SEARCH_FILTERS_ARG to filters.toRouteArg()))
            val viewModel = viewModel(savedState)
            testDispatcher.scheduler.advanceUntilIdle()

            assertThat(viewModel.uiState.value.query).isEqualTo("world news")
            assertThat(viewModel.uiState.value.filters).isEqualTo(filters)

            // A recreated process shows the same search again without keeping it twice.
            viewModel(savedState)
            testDispatcher.scheduler.advanceUntilIdle()
            coVerify(exactly = 1) { history.saveSearchQuery("world news", filters = filters) }
        }

    @Test
    fun `a search page opened with filters and no query starts with those filters and runs nothing`() =
        runTest(testDispatcher) {
            val filters = SearchFilter(contentType = ContentType.SHORTS)
            val viewModel = viewModel(SavedStateHandle(mapOf(SEARCH_QUERY_ARG to "", SEARCH_FILTERS_ARG to filters.toRouteArg())))
            testDispatcher.scheduler.advanceUntilIdle()

            assertThat(viewModel.uiState.value.query).isEmpty()
            assertThat(viewModel.uiState.value.filters).isEqualTo(filters)
            coVerify(exactly = 0) { history.saveSearchQuery(any(), filters = any()) }
        }
}
