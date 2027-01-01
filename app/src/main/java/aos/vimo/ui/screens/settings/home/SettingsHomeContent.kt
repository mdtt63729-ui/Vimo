package aos.vimo.ui.screens.settings.home

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import aos.vimo.BuildConfig
import aos.vimo.R
import aos.vimo.data.recommendation.VimoPersona
import aos.vimo.ui.components.settings.SettingsDestination
import aos.vimo.ui.components.settings.SettingsGroupScope
import aos.vimo.ui.components.settings.SettingsListScope
import aos.vimo.ui.components.settings.SettingsTarget
import aos.vimo.ui.components.settings.nav
import aos.vimo.ui.components.settings.switch
import aos.vimo.ui.components.shared.DeepVimoState
import aos.vimo.ui.components.shared.VimoNavRow
import aos.vimo.ui.components.shared.VimoSwitchRow
import aos.vimo.ui.components.shared.deepVimoStatus
import aos.vimo.ui.screens.settings.index.DestinationIndex
import aos.vimo.ui.screens.settings.index.HomeIndex

@Immutable
internal data class SettingsHomeState(
    val selected: SettingsDestination?,
    val persona: VimoPersona?,
    val deepVimo: DeepVimoState,
    /** Shown on the update row while a check the user started is running; null when idle. */
    val updateCheckingLabel: String?,
    /** Attached to the [selected] page's row, so a host can return focus to it. */
    val selectedRowFocus: FocusRequester? = null,
)

internal class SettingsHomeActions(
    val onOpen: (SettingsTarget) -> Unit,
    val onOpenDonations: () -> Unit,
    val onDeepVimoChange: (Boolean) -> Unit,
    val onDurationClick: () -> Unit,
    val onSaveHistoryChange: (Boolean) -> Unit,
    val onScrobbleChange: (Boolean) -> Unit,
    val onShowOnSearchChange: (Boolean) -> Unit,
    val onCheckForUpdates: () -> Unit,
)

/** The settings list when no search is running. */
internal fun SettingsListScope.homeContent(
    state: SettingsHomeState,
    actions: SettingsHomeActions,
) {
    item(HomeIndex.persona.key) {
        PersonaEntryCard(
            persona = state.persona,
            selected = state.selected == SettingsDestination.TASTE,
            onOpen = { actions.onOpen(SettingsTarget(SettingsDestination.TASTE)) },
            modifier = state.selectedFocusModifier(SettingsDestination.TASTE),
        )
    }

    fun SettingsGroupScope.page(destination: SettingsDestination) =
        nav(
            entry = DestinationIndex.entry(destination),
            onClick = { actions.onOpen(SettingsTarget(destination)) },
            icon = destinationIcon(destination),
            selected = state.selected == destination,
            showChevron = state.selected == null,
            modifier = state.selectedFocusModifier(destination),
        )

    // TV Home has no logo to long-press.
    val deepVimoHint = R.string.deep_vimo_long_press_hint.takeUnless { onTv }
    group(key = "home.engine", header = R.string.settings_vimo_engine_header, footer = deepVimoHint) {
        row(HomeIndex.deepVimo.key) { shape ->
            VimoSwitchRow(
                title = stringResource(HomeIndex.deepVimo.title),
                supportingText = deepVimoStatus(state.deepVimo) ?: stringResource(R.string.deep_vimo_mode_subtitle),
                checked = state.deepVimo.active,
                onCheckedChange = actions.onDeepVimoChange,
                leadingIcon = HomeRowIcons.DeepVimo,
                shape = shape,
            )
        }
        row(HomeIndex.deepVimoDuration.key) { shape ->
            VimoNavRow(
                title = stringResource(HomeIndex.deepVimoDuration.title),
                supportingText = deepVimoDurationLabel(state.deepVimo.expireHours),
                onClick = actions.onDurationClick,
                leadingIcon = HomeRowIcons.DeepVimoDuration,
                shape = shape,
            )
        }
        switch(
            HomeIndex.deepVimoHistory,
            checked = state.deepVimo.saveToHistory,
            onCheckedChange = actions.onSaveHistoryChange,
            icon = HomeRowIcons.DeepVimoHistory,
        )
        switch(
            HomeIndex.deepVimoScrobble,
            checked = state.deepVimo.scrobble,
            onCheckedChange = actions.onScrobbleChange,
            icon = HomeRowIcons.DeepVimoScrobble,
        )
        switch(
            HomeIndex.deepVimoOnSearch,
            checked = state.deepVimo.showOnSearch,
            onCheckedChange = actions.onShowOnSearchChange,
            icon = HomeRowIcons.DeepVimoOnSearch,
        )
        page(SettingsDestination.TOPICS)
    }
    group(key = "home.look", header = R.string.settings_group_look) {
        page(SettingsDestination.APPEARANCE)
        page(SettingsDestination.LANGUAGE_REGION)
        page(SettingsDestination.WIDGETS)
    }
    group(key = "home.watching", header = R.string.settings_group_watching) {
        page(SettingsDestination.PLAYBACK)
        page(SettingsDestination.QUALITY)
        page(SettingsDestination.CONTENT)
        page(SettingsDestination.INTEGRATIONS)
    }
    group(key = "home.data", header = R.string.settings_group_data) {
        page(SettingsDestination.PROFILES)
        page(SettingsDestination.BACKUP)
        page(SettingsDestination.SYNC)
        page(SettingsDestination.HISTORY)
        page(SettingsDestination.DOWNLOADS)
    }
    group(key = "home.system", header = R.string.settings_group_system) {
        page(SettingsDestination.NOTIFICATIONS)
        page(SettingsDestination.NETWORK)
        page(SettingsDestination.WELLBEING)
        page(SettingsDestination.SECURITY)
    }
    group(key = "home.about", header = R.string.settings_header_about) {
        page(SettingsDestination.ABOUT)
        page(SettingsDestination.DIAGNOSTICS)
        if (BuildConfig.UPDATER_ENABLED) {
            nav(
                HomeIndex.checkForUpdates,
                onClick = actions.onCheckForUpdates,
                value = state.updateCheckingLabel,
                enabled = state.updateCheckingLabel == null,
                showChevron = false,
                icon = HomeRowIcons.Updates,
            )
        }
        nav(HomeIndex.support, onClick = actions.onOpenDonations, icon = HomeRowIcons.Support)
    }
}

private fun SettingsHomeState.selectedFocusModifier(destination: SettingsDestination): Modifier =
    selectedRowFocus?.takeIf { selected == destination }?.let { Modifier.focusRequester(it) } ?: Modifier
