package aos.vimo.ui.screens.music

import androidx.lifecycle.ViewModelStore
import aos.vimo.data.contentfilter.aislist.AiListMatcher
import aos.vimo.data.contentfilter.aislist.AiListRepository
import aos.vimo.data.local.PlayerPreferences
import aos.vimo.data.local.PrivacyGate
import aos.vimo.data.local.SearchHistoryRepository
import aos.vimo.data.local.SearchHistoryScope
import aos.vimo.data.local.SearchType
import aos.vimo.data.music.DownloadManager
import aos.vimo.data.newmusic.InnertubeMusicService
import aos.vimo.innertube.YouTube
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MusicSearchHistoryTest {
    private val testDispatcher = StandardTestDispatcher()
    private val history: SearchHistoryRepository = mockk(relaxed = true)
    private var deepVimo = false

    /**
     * The summary request runs on the real network pool. A test that ends before it is made can
     * have it land while the next test has re-mocked YouTube but not stubbed it yet, failing that
     * test; each test waits for it instead.
     */
    private val summaryRequested = CompletableDeferred<Unit>()

    private suspend fun awaitSummaryRequest() = withContext(Dispatchers.Default) { withTimeout(5_000) { summaryRequested.await() } }

    /**
     * The ViewModel loads on the app's own pools, so its work can outlive the test. Clearing it
     * before unmocking cancels that work instead of letting it reach the real services and fail
     * in whichever runTest comes next.
     */
    private val viewModels = ViewModelStore()

    private fun viewModel() =
        MusicSearchViewModel(
            mockk<DownloadManager>(relaxed = true).also { every { it.downloadedTracks } returns flowOf(emptyList()) },
            history,
            PrivacyGate(
                deepVimoActive = { deepVimo },
                watchHistoryPaused = { false },
                scrobbleDuringDeepVimo = { false },
            ),
            mockk(relaxed = true),
            mockk<AiListRepository>().also { every { it.matcher } returns MutableStateFlow(AiListMatcher.NONE) },
            mockk<PlayerPreferences>().also { every { it.deepVimoActive } returns flowOf(false) },
        ).also { viewModels.put("music_search_${viewModels.keys().size}", it) }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { history.getSearchHistoryFlow(any()) } returns flowOf(emptyList())
        mockkObject(InnertubeMusicService, YouTube)
        coEvery { InnertubeMusicService.fetchMoodAndGenres() } returns emptyList()
        coEvery { YouTube.searchSummary(any()) } answers {
            summaryRequested.complete(Unit)
            Result.failure(IllegalStateException("offline"))
        }
    }

    @After
    fun tearDown() {
        viewModels.clear()
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `a music search is saved while Deep Vimo is off`() =
        runTest(testDispatcher) {
            viewModel().performSearch("  raga  ", SearchType.TEXT)
            testDispatcher.scheduler.runCurrent()
            awaitSummaryRequest()

            coVerify(exactly = 1) { history.saveSearchQuery("raga", SearchType.TEXT, SearchHistoryScope.MUSIC) }
        }

    @Test
    fun `Deep Vimo keeps a music search out of history`() =
        runTest(testDispatcher) {
            deepVimo = true
            viewModel().performSearch("raga", SearchType.TEXT)
            testDispatcher.scheduler.runCurrent()
            awaitSummaryRequest()

            coVerify(exactly = 0) { history.saveSearchQuery(any(), any(), any(), any()) }
        }
}
