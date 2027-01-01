package aos.vimo.ui.screens.settings.index

import aos.vimo.R
import aos.vimo.ui.components.settings.SettingEntry
import aos.vimo.ui.components.settings.SettingsDestination
import aos.vimo.widget.core.VimoWidgetEntry
import aos.vimo.widget.core.VimoWidgets

internal object WidgetsIndex {
    fun entryFor(widget: VimoWidgetEntry) =
        SettingEntry(
            key = "widgets.${widget.id}",
            title = widget.label,
            summary = widget.description,
            section = R.string.settings_widgets_add_header,
            keywords = R.string.settings_keywords_widgets,
            destination = SettingsDestination.WIDGETS,
        )

    val all = VimoWidgets.catalog.map(::entryFor)
}
