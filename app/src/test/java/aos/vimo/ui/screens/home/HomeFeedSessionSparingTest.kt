/*
 * Copyright (C) 2025-2026 Vimo | mdtt63729-ui
 *
 * This file is part of Vimo (https://github.com/mdtt63729-ui/Vimo).
 */

package aos.vimo.ui.screens.home

import com.google.common.truth.Truth.assertThat
import aos.vimo.data.local.PlayerPreferences
import aos.vimo.data.local.SubscriptionRepository
import aos.vimo.data.model.Video
import aos.vimo.data.recommendation.FeedExclusions
import aos.vimo.data.recommendation.VimoNeuroEngine
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test

/** Home's own filters let a blocked topic's video through when the viewer subscribes to its channel (#907). */
class HomeFeedSessionSparingTest {
    @Before
    fun setUp() {
        mockkObject(VimoNeuroEngine.Companion)
        coEvery { VimoNeuroEngine.feedExclusions() } returns FeedExclusions(blockedText = { title, _ -> "news" in title.lowercase() })
    }

    @After
    fun tearDown() {
        unmockkObject(VimoNeuroEngine.Companion)
    }

    private fun session(subscriptionsOnHome: Boolean): HomeFeedSession {
        val subscriptions: SubscriptionRepository = mockk { coEvery { getAllSubscriptionIds() } returns setOf("subscribed") }
        val preferences: PlayerPreferences = mockk { every { homeSubscriptionsEnabled } returns flowOf(subscriptionsOnHome) }
        return HomeFeedSession(subscriptions, preferences, mockk(relaxed = true))
    }

    private fun video(channelId: String) =
        Video(
            id = "video-$channelId",
            title = "Kettle news of the week",
            channelName = "Channel $channelId",
            channelId = channelId,
            thumbnailUrl = "",
            duration = 600,
            viewCount = 0L,
            uploadDate = "",
        )

    @Test
    fun `a subscribed channel's video with a blocked word passes Home's filters`() =
        runBlocking<Unit> {
            val exclusions = session(subscriptionsOnHome = true).feedExclusions()

            assertThat(exclusions.hidesFromRecommendations(video("subscribed"))).isFalse()
            assertThat(exclusions.hidesFromRecommendations(video("stranger"))).isTrue()
        }

    @Test
    fun `the restored feed uses the same filters`() =
        runBlocking<Unit> {
            val filters = session(subscriptionsOnHome = true).cacheFilters()

            assertThat(filters.exclusions.hidesFromRecommendations(video("subscribed"))).isFalse()
            assertThat(filters.exclusions.hidesFromRecommendations(video("stranger"))).isTrue()
        }

    @Test
    fun `with subscriptions kept off Home the channel stays hidden`() =
        runBlocking<Unit> {
            val exclusions = session(subscriptionsOnHome = false).feedExclusions()

            assertThat(exclusions.hidesFromRecommendations(video("subscribed"))).isTrue()
        }
}
