package aos.vimo.ui.components.layout.navigation

import aos.vimo.data.local.DEFAULT_NAV_TAB_ORDER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VimoTabTest {
    @Test
    fun hiddenHomeFallsBackToFirstVisibleDestination() {
        val visibility = NavigationVisibility(home = false, shorts = false, music = false)

        val resolved =
            resolveDefaultVimoTab(
                preferredId = VimoTab.Home.id,
                order = listOf(0, 4, 3, 1, 2, 5, 6),
                visibility = visibility,
            )

        assertEquals(VimoTab.Library, resolved)
        assertFalse(visibleVimoTabs(listOf(0, 4, 3), visibility).contains(VimoTab.Home))
    }

    @Test
    fun reEnabledHomeRestoresAHomeDefault() {
        val resolved =
            resolveDefaultVimoTab(
                preferredId = VimoTab.Home.id,
                order = listOf(3, 0, 4),
                visibility = NavigationVisibility(home = true),
            )

        assertEquals(VimoTab.Home, resolved)
    }

    @Test
    fun tabsFollowTheSavedOrder() {
        val tabs =
            visibleVimoTabs(
                order = listOf(4, 3, 2, 1, 0),
                visibility = NavigationVisibility(),
            )

        assertEquals(
            listOf(VimoTab.Library, VimoTab.Music, VimoTab.Shorts, VimoTab.Home, VimoTab.Download),
            tabs,
        )
    }

    @Test
    fun aSavedOrderMissingNewerTabsAppendsThemInDefaultOrder() {
        val tabs =
            visibleVimoTabs(
                order = listOf(3, 0),
                visibility = NavigationVisibility(search = true, categories = true),
            )

        assertEquals(
            listOf(
                VimoTab.Home,
                VimoTab.Shorts,
                VimoTab.Music,
                VimoTab.Library,
                VimoTab.Search,
                VimoTab.Explore,
                VimoTab.Download,
            ),
            tabs,
        )
    }

    @Test
    fun unknownPersistedIdsAreIgnored() {
        val tabs = visibleVimoTabs(order = listOf(42, 4, -1, 3), visibility = NavigationVisibility())

        assertEquals(VimoTab.Library, tabs.first())
        assertEquals(tabs.distinct(), tabs)
    }

    @Test
    fun persistedIdsNeverChange() {
        assertEquals(DEFAULT_NAV_TAB_ORDER, VimoTab.entries.map(VimoTab::id))
        VimoTab.entries.forEach { tab -> assertEquals(tab, VimoTab.fromId(tab.id)) }
    }

    /**
     * Settings and Notifications live in the top bar of every root destination, which only works if
     * a root destination always exists. Subscriptions and Library are unconditional in
     * [visibleVimoTabs]; this pins that down so hiding tabs can never orphan those screens.
     */
    @Test
    fun everyVisibilityCombinationKeepsAnUnhideableRootDestination() {
        val orders =
            listOf(
                DEFAULT_NAV_TAB_ORDER,
                listOf(6, 5, 4, 3, 2, 1, 0),
                listOf(4, 3),
                emptyList(),
            )

        for (bits in 0 until 32) {
            val visibility =
                NavigationVisibility(
                    home = bits and 1 != 0,
                    shorts = bits and 2 != 0,
                    music = bits and 4 != 0,
                    search = bits and 8 != 0,
                    categories = bits and 16 != 0,
                )

            for (order in orders) {
                val visible = visibleVimoTabs(order, visibility)
                assertTrue(
                    "no unhideable root destination for $visibility / $order",
                    visible.contains(VimoTab.Subscriptions) || visible.contains(VimoTab.Library),
                )

                val resolved = resolveDefaultVimoTab(VimoTab.Home.id, order, visibility)
                assertTrue(
                    "resolved default $resolved is not visible for $visibility / $order",
                    visible.contains(resolved),
                )
            }
        }
    }

    @Test
    fun theDownloadsTabIsOffUntilTurnedOn() {
        assertFalse(VimoTab.Downloads in visibleVimoTabs(DEFAULT_NAV_TAB_ORDER, NavigationVisibility()))
        assertTrue(VimoTab.Downloads in visibleVimoTabs(listOf(3, 0), NavigationVisibility(downloads = true)))
    }

    @Test
    fun theLocalMediaTabJoinsAnOldSavedOrderAtTheEndOnlyWhenTurnedOn() {
        val savedBeforeTheTab = listOf(7, 6, 5, 4, 3, 2, 1, 0)

        assertFalse(VimoTab.LocalMedia in visibleVimoTabs(savedBeforeTheTab, NavigationVisibility()))
        assertTrue(VimoTab.LocalMedia in visibleVimoTabs(savedBeforeTheTab, NavigationVisibility(localMedia = true)))
    }

    @Test
    fun topBarSearchHidesOnlyWhenAskedAndSearchIsATab() {
        val withSearch = listOf(VimoTab.Home, VimoTab.Subscriptions, VimoTab.Search)
        val withoutSearch = listOf(VimoTab.Home, VimoTab.Subscriptions)

        assertFalse(topBarSearchVisible(withSearch, hide = true))
        assertTrue(topBarSearchVisible(withSearch, hide = false))
        assertTrue(topBarSearchVisible(withoutSearch, hide = true))
        assertTrue(topBarSearchVisible(withoutSearch, hide = false))
    }

    @Test
    fun aSearchTabBehindMoreStillHidesTheTopBarSearch() {
        val tabs = VimoTab.entries.toList()
        val (shown, overflow) = splitTabsForOverflow(tabs, capacity = 5)

        assertFalse(VimoTab.Search in shown)
        assertTrue(VimoTab.Search in overflow)
        assertFalse(topBarSearchVisible(tabs, hide = true))
    }
}
