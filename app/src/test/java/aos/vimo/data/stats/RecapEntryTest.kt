package aos.vimo.data.stats

import com.google.common.truth.Truth.assertThat
import aos.vimo.data.local.PrivacyGate
import kotlinx.coroutines.test.runTest
import org.junit.Test

class RecapEntryTest {
    private fun gate(
        deepVimo: Boolean,
        historyPaused: Boolean,
    ) = PrivacyGate(
        deepVimoActive = { deepVimo },
        watchHistoryPaused = { historyPaused },
        scrobbleDuringDeepVimo = { false },
    )

    @Test
    fun `everything is recorded when nothing is paused`() =
        runTest {
            RecapEntry.entries.forEach { assertThat(it.allowed(gate(deepVimo = false, historyPaused = false))).isTrue() }
        }

    @Test
    fun `Deep Vimo keeps searches, actions and views out`() =
        runTest {
            val gate = gate(deepVimo = true, historyPaused = false)

            assertThat(RecapEntry.ACTIVITY.allowed(gate)).isFalse()
            assertThat(RecapEntry.VIEW.allowed(gate)).isFalse()
        }

    @Test
    fun `paused watch history keeps views out but still counts searches`() =
        runTest {
            val gate = gate(deepVimo = false, historyPaused = true)

            assertThat(RecapEntry.VIEW.allowed(gate)).isFalse()
            assertThat(RecapEntry.ACTIVITY.allowed(gate)).isTrue()
        }

    @Test
    fun `forgetting stored data always goes through`() =
        runTest {
            assertThat(RecapEntry.FORGET.allowed(gate(deepVimo = true, historyPaused = true))).isTrue()
        }
}
