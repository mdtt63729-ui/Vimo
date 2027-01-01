package aos.vimo.ui.tv.navigation

import androidx.compose.runtime.Immutable
import aos.vimo.ui.components.layout.navigation.VimoTab
import aos.vimo.ui.components.layout.navigation.NavigationVisibility
import aos.vimo.ui.components.layout.navigation.resolveDefaultVimoTab
import aos.vimo.ui.components.layout.navigation.visibleVimoTabs

/** The rail's foot: Settings is a TV root destination, not a tab the user orders. */
const val TV_SETTINGS_ROUTE = "settings"

/** The rail's tabs in the user's order, and the tab the app opens on. */
@Immutable
data class TvNavigation(
    val tabs: List<VimoTab>,
    val startTab: VimoTab,
) {
    val rootRoutes: Set<String> get() = tabs.mapTo(mutableSetOf(), VimoTab::route) + TV_SETTINGS_ROUTE

    /**
     * The root whose pages are showing: the nearest root from the top of [stackRoutes]. A root brought back
     * keeps the pages opened over it, so the route on top is not enough.
     */
    fun ownerRoot(stackRoutes: List<String?>): String {
        val roots = rootRoutes
        return stackRoutes.asReversed().firstOrNull { it in roots } ?: startTab.route
    }
}

/**
 * The user's tabs as TV shows them. Shorts and Explore stay off TV, and Search is always on: a phone
 * keeps it in the top bar, which TV does not have.
 */
fun tvNavigation(
    order: List<Int>,
    defaultTabId: Int,
    visibility: NavigationVisibility,
): TvNavigation {
    val tvVisibility = visibility.copy(shorts = false, search = true, categories = false)
    return TvNavigation(
        tabs = visibleVimoTabs(order, tvVisibility),
        startTab = resolveDefaultVimoTab(defaultTabId, order, tvVisibility),
    )
}
