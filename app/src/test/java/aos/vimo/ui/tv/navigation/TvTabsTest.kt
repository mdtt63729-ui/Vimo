package aos.vimo.ui.tv.navigation

import com.google.common.truth.Truth.assertThat
import aos.vimo.ui.components.layout.navigation.VimoTab
import aos.vimo.ui.components.layout.navigation.NavigationVisibility
import org.junit.Test

class TvTabsTest {
    private val allOn = NavigationVisibility(home = true, shorts = true, music = true, search = true, categories = true)

    @Test
    fun `follows the user's order and leaves Shorts and Explore off`() {
        val order = listOf(VimoTab.Library, VimoTab.Shorts, VimoTab.Music, VimoTab.Explore, VimoTab.Home).map(VimoTab::id)

        val tabs = tvNavigation(order, defaultTabId = VimoTab.Home.id, visibility = allOn).tabs

        assertThat(tabs.take(3)).containsExactly(VimoTab.Library, VimoTab.Music, VimoTab.Home).inOrder()
        assertThat(tabs).containsNoneOf(VimoTab.Shorts, VimoTab.Explore)
    }

    @Test
    fun `always shows Search, which TV has nowhere else to put`() {
        val tabs = tvNavigation(emptyList(), VimoTab.Home.id, NavigationVisibility(search = false)).tabs

        assertThat(tabs).contains(VimoTab.Search)
    }

    @Test
    fun `hides the tabs the user hid`() {
        val tabs = tvNavigation(emptyList(), VimoTab.Home.id, NavigationVisibility(home = false, music = false)).tabs

        assertThat(tabs).containsNoneOf(VimoTab.Home, VimoTab.Music)
    }

    @Test
    fun `opens on the user's default tab, or the first tab when TV leaves it off`() {
        assertThat(tvNavigation(emptyList(), VimoTab.Library.id, allOn).startTab).isEqualTo(VimoTab.Library)

        val fromShorts = tvNavigation(emptyList(), VimoTab.Shorts.id, allOn)
        assertThat(fromShorts.startTab).isEqualTo(fromShorts.tabs.first())
    }

    @Test
    fun `roots are the tabs plus Settings`() {
        val navigation = tvNavigation(emptyList(), VimoTab.Home.id, allOn)

        assertThat(navigation.rootRoutes).containsExactlyElementsIn(navigation.tabs.map(VimoTab::route) + TV_SETTINGS_ROUTE)
    }

    private val navigation = TvNavigation(listOf(VimoTab.Home, VimoTab.Music, VimoTab.Library), startTab = VimoTab.Home)

    @Test
    fun `a root brought back with a page on top still owns the rail`() {
        val channel = "channel/{channelId}"

        assertThat(navigation.ownerRoot(listOf(null, VimoTab.Home.route, VimoTab.Music.route, channel))).isEqualTo(VimoTab.Music.route)
        assertThat(navigation.ownerRoot(listOf(null, VimoTab.Home.route, channel))).isEqualTo(VimoTab.Home.route)
        assertThat(navigation.ownerRoot(listOf(VimoTab.Home.route, TV_SETTINGS_ROUTE, "settings/page"))).isEqualTo(TV_SETTINGS_ROUTE)
    }

    @Test
    fun `a stack with no root belongs to the start tab`() {
        assertThat(navigation.ownerRoot(listOf(null, "channel/{channelId}"))).isEqualTo(VimoTab.Home.route)
    }
}
