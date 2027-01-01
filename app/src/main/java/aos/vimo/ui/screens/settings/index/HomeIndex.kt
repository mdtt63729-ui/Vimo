package aos.vimo.ui.screens.settings.index

import aos.vimo.R
import aos.vimo.ui.components.settings.SettingAvailability
import aos.vimo.ui.components.settings.SettingEntry
import aos.vimo.ui.components.settings.SettingsDestination

/** Options that live directly on the settings list rather than on a page of their own. */
internal object HomeIndex {
    private val home = SettingsDestination.HOME

    val persona =
        SettingEntry(
            key = "home.persona",
            title = R.string.taste_title,
            summary = R.string.taste_summary,
            section = R.string.settings_vimo_engine_header,
            destination = home,
        )
    val deepVimo =
        SettingEntry(
            key = "home.deep_vimo",
            title = R.string.deep_vimo_mode_title,
            summary = R.string.deep_vimo_mode_subtitle,
            section = R.string.settings_vimo_engine_header,
            destination = home,
        )
    val deepVimoDuration =
        SettingEntry(
            key = "home.deep_vimo_duration",
            title = R.string.deep_vimo_expire_duration_title,
            section = R.string.settings_vimo_engine_header,
            destination = home,
        )
    val deepVimoHistory =
        SettingEntry(
            key = "home.deep_vimo_history",
            title = R.string.deep_vimo_save_history_title,
            summary = R.string.deep_vimo_save_history_subtitle,
            section = R.string.settings_vimo_engine_header,
            destination = home,
        )
    val deepVimoScrobble =
        SettingEntry(
            key = "home.deep_vimo_scrobble",
            title = R.string.deep_vimo_scrobble_title,
            summary = R.string.deep_vimo_scrobble_subtitle,
            section = R.string.settings_vimo_engine_header,
            destination = home,
        )
    val deepVimoOnSearch =
        SettingEntry(
            key = "home.deep_vimo_on_search",
            title = R.string.deep_vimo_on_search_title,
            summary = R.string.deep_vimo_on_search_subtitle,
            section = R.string.settings_vimo_engine_header,
            destination = home,
        )
    val checkForUpdates =
        SettingEntry(
            key = "home.updates",
            title = R.string.check_for_updates,
            summary = R.string.check_for_updates_subtitle,
            section = R.string.settings_header_about,
            destination = home,
            availability = SettingAvailability.GithubOnly,
        )
    val support =
        SettingEntry(
            key = "home.support",
            title = R.string.settings_item_support,
            summary = R.string.settings_item_support_subtitle,
            section = R.string.settings_header_about,
            destination = home,
        )

    /** The persona card is found through Your taste's own destination entry, not listed twice. */
    val all = listOf(deepVimo, deepVimoDuration, deepVimoHistory, deepVimoScrobble, deepVimoOnSearch, checkForUpdates, support)
}
