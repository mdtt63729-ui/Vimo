package aos.vimo.data.local

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PrivacyGateTest {
    private fun gate(
        deepVimo: Boolean,
        historyPaused: Boolean = false,
        scrobbleDuringDeepVimo: Boolean = false,
    ) = PrivacyGate(
        deepVimoActive = { deepVimo },
        watchHistoryPaused = { historyPaused },
        scrobbleDuringDeepVimo = { scrobbleDuringDeepVimo },
    )

    @Test
    fun `scrobbling runs while Deep Vimo is off`() =
        runTest {
            assertThat(gate(deepVimo = false).allowsScrobbling()).isTrue()
        }

    @Test
    fun `Deep Vimo stops scrobbling by default`() =
        runTest {
            assertThat(gate(deepVimo = true).allowsScrobbling()).isFalse()
        }

    @Test
    fun `Deep Vimo scrobbles when the user chose to`() =
        runTest {
            assertThat(gate(deepVimo = true, scrobbleDuringDeepVimo = true).allowsScrobbling()).isTrue()
        }

    @Test
    fun `searches are saved while Deep Vimo is off`() =
        runTest {
            assertThat(gate(deepVimo = false).allowsSearchHistory()).isTrue()
        }

    @Test
    fun `Deep Vimo keeps searches out of history`() =
        runTest {
            assertThat(gate(deepVimo = true).allowsSearchHistory()).isFalse()
        }

    @Test
    fun `paused watch history does not change what Deep Vimo does to searches`() =
        runTest {
            assertThat(gate(deepVimo = false, historyPaused = true).allowsSearchHistory()).isTrue()
            assertThat(gate(deepVimo = true, historyPaused = true).allowsSearchHistory()).isFalse()
        }

    @Test
    fun `the gate reports both settings as they are`() =
        runTest {
            val gate = gate(deepVimo = true, historyPaused = true)

            assertThat(gate.isDeepVimoActive()).isTrue()
            assertThat(gate.isWatchHistoryPaused()).isTrue()
        }

    @Test
    fun `songs join the listening history only with Deep Vimo off and history running`() =
        runTest {
            assertThat(gate(deepVimo = false).allowsListeningHistory()).isTrue()
            assertThat(gate(deepVimo = true).allowsListeningHistory()).isFalse()
            assertThat(gate(deepVimo = false, historyPaused = true).allowsListeningHistory()).isFalse()
            assertThat(gate(deepVimo = true, historyPaused = true).allowsListeningHistory()).isFalse()
        }
}
