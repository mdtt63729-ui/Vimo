/*
 * Copyright (C) 2025-2026 Vimo | mdtt63729-ui
 *
 * This file is part of Vimo (https://github.com/mdtt63729-ui/Vimo).
 */

package aos.vimo.ui.components.layout.navigation

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import aos.vimo.R
import aos.vimo.ui.utils.ProvideWindowSizeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Owner decision D-4: the bottom bar is the navigation surface up to the expanded breakpoint, and
 * the wide navigation rail takes over above it. Nothing may render both.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp")
class VimoNavigationChromeTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private var reportedRailWidth: Dp = 0.dp
    private var reportedBarHeight: Dp = 0.dp

    private fun setChrome(
        width: Int,
        height: Int,
        railVisible: Boolean = true,
        tabs: List<VimoTab> = VimoTab.entries.take(5),
    ) {
        rule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.WindowSize(DpSize(width.dp, height.dp)),
            ) {
                ProvideWindowSizeClass {
                    MaterialTheme {
                        VimoNavigationChrome(
                            tabs = tabs,
                            selectedTab = VimoTab.Home,
                            onTabSelected = {},
                            barVisible = true,
                            railVisible = railVisible,
                            onBarHeightChanged = { reportedBarHeight = it },
                            onRailWidthChanged = { reportedRailWidth = it },
                        ) {}
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `a phone window navigates from the bottom bar`() {
        setChrome(width = 411, height = 891)

        rule.onNodeWithTag(VIMO_NAV_BAR_TAG).assertIsDisplayed()
        rule.onNodeWithTag(VIMO_NAV_RAIL_TAG).assertDoesNotExist()
    }

    @Test
    fun `an expanded window navigates from the rail`() {
        setChrome(width = 1280, height = 800)

        rule.onNodeWithTag(VIMO_NAV_RAIL_TAG).assertIsDisplayed()
        rule.onNodeWithTag(VIMO_NAV_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun `a landscape phone navigates from the rail`() {
        setChrome(width = 891, height = 411)

        rule.onNodeWithTag(VIMO_NAV_RAIL_TAG).assertIsDisplayed()
        rule.onNodeWithTag(VIMO_NAV_BAR_TAG).assertDoesNotExist()
    }

    @Test
    fun `a rail too short for every tab moves the rest behind More`() {
        setChrome(width = 891, height = 411, tabs = VimoTab.entries.toList())

        rule.onNodeWithText(context.getString(R.string.nav_more)).assertIsDisplayed()
    }

    @Test
    fun `a tall rail shows every tab`() {
        setChrome(width = 1280, height = 800, tabs = VimoTab.entries.toList())

        rule.onNodeWithText(context.getString(R.string.nav_more)).assertDoesNotExist()
    }

    @Test
    fun `the rail reports its width for overlays drawn outside the layout`() {
        setChrome(width = 1280, height = 800)

        assertThat(reportedRailWidth.value).isGreaterThan(0f)
    }

    @Test
    fun `the bar reports at least the material container height`() {
        setChrome(width = 411, height = 891)

        assertThat(reportedBarHeight.value).isAtLeast(VimoNavigationDefaults.BarHeight.value)
    }

    @Test
    fun `a hidden rail leaves no navigation surface`() {
        setChrome(width = 1280, height = 800, railVisible = false)

        rule.onNodeWithTag(VIMO_NAV_RAIL_TAG).assertDoesNotExist()
        rule.onNodeWithTag(VIMO_NAV_BAR_TAG).assertDoesNotExist()
    }
}
