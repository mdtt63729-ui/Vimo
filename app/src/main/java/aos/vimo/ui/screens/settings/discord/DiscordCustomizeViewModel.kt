package aos.vimo.ui.screens.settings.discord

import dagger.hilt.android.lifecycle.HiltViewModel
import aos.vimo.discord.DiscordCustomization
import aos.vimo.discord.DiscordPresenceController
import aos.vimo.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class DiscordCustomizeViewModel
    @Inject
    constructor(
        private val discord: DiscordPresenceController,
    ) : SettingsViewModel() {
        val customization: StateFlow<DiscordCustomization> = discord.customization

        fun update(transform: (DiscordCustomization) -> DiscordCustomization) = write { discord.updateCustomization(transform) }
    }
