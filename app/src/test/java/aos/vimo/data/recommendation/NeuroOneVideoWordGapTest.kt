/*
 * Copyright (C) 2025-2026 Vimo | mdtt63729-ui
 *
 * This file is part of Vimo (https://github.com/mdtt63729-ui/Vimo).
 */

package aos.vimo.data.recommendation

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test

/**
 * Gap 6 of the brain review of 23 December, as the engine behaves today: what one watched video
 * leaves behind as interests.
 */
class NeuroOneVideoWordGapTest {
    private suspend fun VimoNeuroEngine.watch(
        id: String,
        title: String,
        channelId: String,
    ) {
        val video = SyntheticViewer.card(id, title, channelId)
        onVideoInteraction(video, InteractionType.CLICK)
        onVideoInteraction(video, InteractionType.WATCHED, 0.95f)
    }

    private suspend fun VimoNeuroEngine.watchBread() =
        SyntheticViewer.BREAD.forEachIndexed { index, title -> watch("bread$index", title, "UCbakery") }

    @Test
    fun `every word of one watched title stays an interest`() =
        runBlocking<Unit> {
            val engine = SyntheticViewer().started()

            engine.watch("nightheron1", "NIGHT HERON PLAYLIST", "UClofi")
            engine.watchBread()

            val brain = engine.getBrainSnapshot()
            assertThat(brain.globalVector.topics.keys).containsAtLeast("night", "heron", "playlist")
            assertThat(brain.topicEvidence.getValue("night").videoIds).hasSize(1)
            engine.shutdown()
        }
}
