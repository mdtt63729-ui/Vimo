package aos.vimo.data.recommendation

import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * #1228: what the engine records for itself during Deep Vimo (feed memory, seen Shorts, query
 * rotation) works in memory but never reaches storage, and is dropped once Deep Vimo ends.
 */
class NeuroDeepVimoBookkeepingTest {
    private var deepVimo = true
    private val saved = mutableListOf<UserBrain>()
    private val persisted =
        UserBrain(
            feedHistory = mapOf("before" to FeedEntry(lastShown = System.currentTimeMillis(), showCount = 1)),
            seenShortsHistory = mapOf("shortBefore" to System.currentTimeMillis()),
        )
    private val storage: NeuroStorage =
        mockk(relaxed = true) {
            coEvery { load() } returns persisted
            coEvery { save(any()) } answers {
                saved += firstArg<UserBrain>()
                Unit
            }
        }
    private val engine =
        VimoNeuroEngine(mockk(relaxed = true), storage, mockk<NeuroContentStore>(relaxed = true), learningPaused = { deepVimo })

    @Test
    fun `Deep Vimo impressions stay in memory and never reach a save`() =
        runTest {
            engine.recordFeedImpressions(listOf("during"))
            engine.recordSeenShorts(listOf("shortDuring"))
            engine.blockChannel("UCblocked")

            assertThat(engine.getBrainSnapshot().feedHistory.keys).containsExactly("before", "during")
            assertThat(engine.getBrainSnapshot().seenShortsHistory.keys).containsExactly("shortBefore", "shortDuring")
            assertThat(saved.last().feedHistory.keys).containsExactly("before")
            assertThat(saved.last().seenShortsHistory.keys).containsExactly("shortBefore")
            assertThat(saved.last().blockedChannels).contains("UCblocked")
        }

    @Test
    fun `the saved snapshot hides the session while the live one keeps it`() =
        runTest {
            engine.recordFeedImpressions(listOf("during"))

            assertThat(engine.getSavedBrainSnapshot().feedHistory.keys).containsExactly("before")
        }

    @Test
    fun `ending Deep Vimo drops the session bookkeeping`() =
        runTest {
            engine.recordFeedImpressions(listOf("during"))
            deepVimo = false
            engine.recordFeedImpressions(listOf("after"))
            engine.blockChannel("UCblocked")

            assertThat(engine.getBrainSnapshot().feedHistory.keys).containsExactly("before", "after")
            assertThat(saved.last().feedHistory.keys).containsExactly("before", "after")
        }

    @Test
    fun `outside Deep Vimo impressions are saved as before`() =
        runTest {
            deepVimo = false
            engine.recordFeedImpressions(listOf("plain"))
            engine.blockChannel("UCblocked")

            assertThat(saved.last().feedHistory.keys).containsExactly("before", "plain")
        }
}
