package aos.vimo.ui

import aos.vimo.ui.components.layout.navigation.VimoTab
import aos.vimo.ui.components.layout.navigation.NavigationVisibility
import aos.vimo.ui.components.layout.navigation.visibleVimoTabs
import aos.vimo.ui.screens.update.UPDATE_ROUTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationDestinationsTest {
    @Test
    fun tabRootsMapToTheirTab() {
        VimoTab.entries.filter { it != VimoTab.Shorts }.forEach { tab ->
            assertEquals(tab, flowTabForDestination(tab.route, shortsSourceArg = null))
        }
    }

    @Test
    fun onlyTheShortsFeedIsTheShortsTab() {
        assertEquals(VimoTab.Shorts, flowTabForDestination(SHORTS_ROUTE_PATTERN, shortsSourceArg = null))
        assertEquals(VimoTab.Shorts, flowTabForDestination(SHORTS_ROUTE_PATTERN, shortsSourceArg = "feed"))
        assertNull(flowTabForDestination(SHORTS_ROUTE_PATTERN, shortsSourceArg = "feed:dQw4w9WgXcQ"))
        assertNull(flowTabForDestination(SHORTS_ROUTE_PATTERN, shortsSourceArg = "saved:"))
    }

    @Test
    fun aVideoOpenedFromShortsPlaysOverTheFirstOtherTab() {
        assertEquals(VimoTab.Music, exitTab(listOf(VimoTab.Shorts, VimoTab.Music, VimoTab.Library), VimoTab.Shorts))
        assertEquals(VimoTab.Home, exitTab(listOf(VimoTab.Home, VimoTab.Shorts), VimoTab.Shorts))
        assertEquals(VimoTab.Home, exitTab(listOf(VimoTab.Shorts), VimoTab.Shorts))
        assertEquals(VimoTab.Home, exitTab(emptyList(), VimoTab.Shorts))
    }

    @Test
    fun backFromSearchAsTheOpeningTabLandsOnAVisibleTab() {
        val homeHidden =
            visibleVimoTabs(listOf(5, 0, 3, 4), NavigationVisibility(home = false, shorts = false, music = false, search = true))
        assertEquals(VimoTab.Search, homeHidden.first())
        assertEquals(VimoTab.Library, exitTab(homeHidden, VimoTab.Search))
    }

    @Test
    fun detailScreensAreNotTabRoots() {
        listOf("settings", "settings/content", "playlists", "playlist/{playlistId}", "onboarding", null).forEach { route ->
            assertNull(flowTabForDestination(route, shortsSourceArg = null))
        }
    }

    @Test
    fun routesFromOutsideTheGraphResolveToTheirTab() {
        assertEquals(VimoTab.Search, flowTabForRoute("search", downloadsTab = false))
        assertEquals(VimoTab.Music, flowTabForRoute("music", downloadsTab = false))
        listOf("downloads", "history", "musicRecognize", "musicPlayer/abc", "settings").forEach { route ->
            assertNull(flowTabForRoute(route, downloadsTab = false))
        }
    }

    @Test
    fun theDownloadsPageOpensAsTheTabOnlyWhenTheBarHasIt() {
        assertEquals(VimoTab.Downloads, flowTabForRoute("downloads", downloadsTab = true))
        assertNull(flowTabForRoute("downloads", downloadsTab = false))
        assertNull(flowTabForDestination("downloads", shortsSourceArg = null))
    }

    @Test
    fun theLocalMediaPageOpensAsTheTabOnlyWhenTheBarHasIt() {
        assertEquals(VimoTab.LocalMedia, flowTabForRoute("localMedia", downloadsTab = false, localMediaTab = true))
        assertNull(flowTabForRoute("localMedia", downloadsTab = true, localMediaTab = false))
        assertEquals(VimoTab.LocalMedia, flowTabForDestination("localMediaTab", shortsSourceArg = null))
        assertNull(flowTabForDestination("localMedia", shortsSourceArg = null))
    }

    @Test
    fun searchIsTheOnlyTabWithoutTheBar() {
        VimoTab.entries.forEach { tab -> assertEquals(tab != VimoTab.Search, tab.showsNavigationBar()) }
        assertFalse((null as VimoTab?).showsNavigationBar())
        assertTrue(VimoTab.Home.showsNavigationBar())
    }

    @Test
    fun theSwitchPutsTheBarOnSearchOnly() {
        VimoTab.entries.forEach { tab -> assertTrue(tab.showsNavigationBar(onSearch = true)) }
        assertFalse((null as VimoTab?).showsNavigationBar(onSearch = true))
    }

    @Test
    fun onlyChannelIdsAreBrowsedDirectly() {
        assertEquals("UCXuqSBlHAE6Xw-yeJA0Tunw", youtubeChannelBrowseId("UCXuqSBlHAE6Xw-yeJA0Tunw"))
        assertEquals("UCXuqSBlHAE6Xw-yeJA0Tunw", youtubeChannelBrowseId("https://m.youtube.com/channel/UCXuqSBlHAE6Xw-yeJA0Tunw?si=abc"))
        assertNull(youtubeChannelBrowseId("@LinusTechTips"))
        assertNull(youtubeChannelBrowseId("https://www.youtube.com/@LinusTechTips"))
        assertNull(youtubeChannelBrowseId("https://www.youtube.com/c/LinusTechTips"))
        assertNull(youtubeChannelBrowseId(" "))
    }

    @Test
    fun channelHandlesUseHandleUrls() {
        assertEquals("https://www.youtube.com/@flow", youtubeChannelUrl("@flow"))
        assertEquals("https://www.youtube.com/@flow", youtubeChannelUrl("flow"))
        assertEquals(
            "https://www.youtube.com/channel/UC123",
            youtubeChannelUrl("UC123"),
        )
    }

    @Test
    fun malformedHandleChannelUrlsAreRepaired() {
        assertEquals(
            "https://www.youtube.com/@flow",
            youtubeChannelUrl("https://youtube.com/channel/@flow"),
        )
        assertEquals(
            "https://www.youtube.com/@flow",
            youtubeChannelUrl("https://m.youtube.com/@flow/videos"),
        )
    }

    @Test
    fun channelRoutesEncodeCanonicalUrls() {
        assertEquals(
            "channel?url=https%3A%2F%2Fwww.youtube.com%2F%40flow",
            youtubeChannelRoute("@flow"),
        )
    }

    @Test
    fun aTabTappedOnSearchOpenedAsAPageLeavesSearchFirst() {
        VimoTab.entries.filter { it != VimoTab.Search }.forEach { tapped ->
            assertEquals(
                TabTap.LEAVE_SEARCH,
                tabTapAction(tapped, VimoTab.Search, ownerTab = VimoTab.Home, searchIsTab = false, startTab = VimoTab.Home),
            )
        }
    }

    @Test
    fun withASearchTabInTheBarOtherTabsSwitchAndKeepItsResults() {
        assertEquals(
            TabTap.SWITCH,
            tabTapAction(VimoTab.Music, VimoTab.Search, ownerTab = VimoTab.Search, searchIsTab = true, startTab = VimoTab.Home),
        )
        assertEquals(
            TabTap.SCROLL_TO_TOP,
            tabTapAction(VimoTab.Search, VimoTab.Search, ownerTab = VimoTab.Search, searchIsTab = true, startTab = VimoTab.Home),
        )
    }

    @Test
    fun theStartTabLeavesTheSearchTabLikeBack() {
        assertEquals(
            TabTap.LEAVE_SEARCH,
            tabTapAction(VimoTab.Home, VimoTab.Search, ownerTab = VimoTab.Search, searchIsTab = true, startTab = VimoTab.Home),
        )
        assertEquals(
            TabTap.LEAVE_SEARCH,
            tabTapAction(VimoTab.Music, VimoTab.Search, ownerTab = VimoTab.Search, searchIsTab = true, startTab = VimoTab.Music),
        )
        assertEquals(
            TabTap.SCROLL_TO_TOP,
            tabTapAction(VimoTab.Search, VimoTab.Search, ownerTab = VimoTab.Search, searchIsTab = true, startTab = VimoTab.Search),
        )
    }

    @Test
    fun theTabAlreadyOnItsFirstScreenScrollsToTheTop() {
        assertEquals(
            TabTap.SCROLL_TO_TOP,
            tabTapAction(VimoTab.Home, VimoTab.Home, ownerTab = VimoTab.Home, searchIsTab = false, startTab = VimoTab.Home),
        )
        assertEquals(
            TabTap.SCROLL_TO_TOP,
            tabTapAction(VimoTab.Music, VimoTab.Music, ownerTab = VimoTab.Music, searchIsTab = true, startTab = VimoTab.Home),
        )
    }

    @Test
    fun theOwningTabOnAPageInsideItGoesBackToItsFirstScreen() {
        assertEquals(
            TabTap.POP_TO_ROOT,
            tabTapAction(VimoTab.Home, currentTab = null, ownerTab = VimoTab.Home, searchIsTab = false, startTab = VimoTab.Home),
        )
        assertEquals(
            TabTap.SWITCH,
            tabTapAction(VimoTab.Music, currentTab = null, ownerTab = VimoTab.Home, searchIsTab = false, startTab = VimoTab.Home),
        )
    }

    @Test
    fun anotherTabSwitches() {
        assertEquals(
            TabTap.SWITCH,
            tabTapAction(VimoTab.Music, VimoTab.Home, ownerTab = VimoTab.Home, searchIsTab = false, startTab = VimoTab.Home),
        )
    }

    @Test
    fun innerPagesKeepTheBarOnlyWhenAskedFor() {
        assertTrue(navigationBarShown(null, "channel?url={channelUrl}", onSearch = false, onInnerPages = true))
        assertTrue(navigationBarShown(null, MUSIC_ARTIST_ROUTE_PATTERN, onSearch = false, onInnerPages = true))
        assertFalse(navigationBarShown(null, "channel?url={channelUrl}", onSearch = false, onInnerPages = false))
    }

    @Test
    fun settingsPlayersAndFullScreenFlowsNeverGetTheBar() {
        listOf("settings?target={target}", EQUALIZER_ROUTE, UPDATE_ROUTE, MUSIC_PLAYER_ROUTE_PATTERN, "player/{videoId}", "onboarding")
            .forEach { route -> assertFalse(route, navigationBarShown(null, route, onSearch = true, onInnerPages = true)) }
    }

    @Test
    fun tabRootsAndSearchKeepTheirOwnRules() {
        assertTrue(navigationBarShown(VimoTab.Home, "home", onSearch = false, onInnerPages = false))
        assertFalse(navigationBarShown(VimoTab.Search, "search", onSearch = false, onInnerPages = true))
        assertTrue(navigationBarShown(VimoTab.Search, "search", onSearch = true, onInnerPages = false))
    }

    @Test
    fun everySearchPageIsTheSearchTab() {
        assertEquals(
            VimoTab.Search,
            flowTabForDestination(aos.vimo.ui.screens.search.SEARCH_ROUTE_PATTERN, shortsSourceArg = null),
        )
    }

    @Test
    fun aTabBroughtBackWithAPageOnTopStillOwnsIt() {
        val tabs = listOf(VimoTab.Home, VimoTab.Explore, VimoTab.Music)
        val homeRoute = flowTabForDestination(VimoTab.Home.route, null)
        val exploreRoute = flowTabForDestination(VimoTab.Explore.route, null)
        val channel = flowTabForDestination("channel?url={channelUrl}", null)

        assertEquals(VimoTab.Home, ownerTab(listOf(homeRoute, channel), tabs))
        assertEquals(VimoTab.Explore, ownerTab(listOf(homeRoute, exploreRoute, channel), tabs))
        assertEquals(VimoTab.Explore, ownerTab(listOf(homeRoute, exploreRoute, channel, channel), tabs))
    }

    @Test
    fun aSearchPageBelongsToTheTabUnderItUnlessSearchIsATab() {
        val stack = listOf(VimoTab.Home, VimoTab.Explore, VimoTab.Search)

        assertEquals(VimoTab.Explore, ownerTab(stack, listOf(VimoTab.Home, VimoTab.Explore)))
        assertEquals(VimoTab.Search, ownerTab(stack, listOf(VimoTab.Home, VimoTab.Explore, VimoTab.Search)))
    }

    @Test
    fun aStackWithNoVisibleTabHasNoOwner() {
        assertNull(ownerTab(listOf(null, VimoTab.Home), listOf(VimoTab.Music)))
    }

    @Test
    fun tappingTheOpenTabOnAPageStaysThereWhenGoingBackIsOff() {
        fun tap(
            tapped: VimoTab,
            currentTab: VimoTab?,
        ) = tabTapAction(tapped, currentTab, VimoTab.Home, searchIsTab = false, startTab = VimoTab.Home, popsToRoot = false)

        assertEquals(TabTap.STAY, tap(VimoTab.Home, currentTab = null))
        assertEquals(TabTap.SWITCH, tap(VimoTab.Music, currentTab = null))
        assertEquals(TabTap.SCROLL_TO_TOP, tap(VimoTab.Home, currentTab = VimoTab.Home))
        assertEquals(TabTap.LEAVE_SEARCH, tap(VimoTab.Home, currentTab = VimoTab.Search))
    }

    @Test
    fun tappingTheOwnerOnARestoredPageGoesToItsFirstScreen() {
        val owner = ownerTab(listOf(VimoTab.Home, null), listOf(VimoTab.Home, VimoTab.Explore)) ?: VimoTab.Home

        assertEquals(
            TabTap.POP_TO_ROOT,
            tabTapAction(VimoTab.Home, currentTab = null, ownerTab = owner, searchIsTab = false, startTab = VimoTab.Home),
        )
    }
}
