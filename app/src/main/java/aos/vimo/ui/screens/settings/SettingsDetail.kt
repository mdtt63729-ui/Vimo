package aos.vimo.ui.screens.settings

import androidx.compose.runtime.Composable
import aos.vimo.ui.components.settings.SettingsDestination
import aos.vimo.ui.components.settings.SettingsTarget
import aos.vimo.ui.screens.equalizer.EqualizerScreen
import aos.vimo.ui.screens.settings.about.AboutScreen
import aos.vimo.ui.screens.settings.appearance.AppearanceScreen
import aos.vimo.ui.screens.settings.appearance.DateTimeScreen
import aos.vimo.ui.screens.settings.appearance.FontScreen
import aos.vimo.ui.screens.settings.appearance.NavigationBarScreen
import aos.vimo.ui.screens.settings.appearance.player.PlayerAppearanceScreen
import aos.vimo.ui.screens.settings.appearance.theme.CustomThemeEditorScreen
import aos.vimo.ui.screens.settings.appearance.theme.CustomThemesScreen
import aos.vimo.ui.screens.settings.appearance.theme.ThemeScreen
import aos.vimo.ui.screens.settings.backup.BackupScreen
import aos.vimo.ui.screens.settings.content.ContentSettingsScreen
import aos.vimo.ui.screens.settings.content.LibrarySettingsScreen
import aos.vimo.ui.screens.settings.content.MusicHomeSettingsScreen
import aos.vimo.ui.screens.settings.diagnostics.DiagnosticsScreen
import aos.vimo.ui.screens.settings.discord.DiscordCustomizeScreen
import aos.vimo.ui.screens.settings.downloads.ChannelAutoDownloadScreen
import aos.vimo.ui.screens.settings.downloads.DownloadSettingsScreen
import aos.vimo.ui.screens.settings.history.HistorySettingsScreen
import aos.vimo.ui.screens.settings.integrations.IntegrationsScreen
import aos.vimo.ui.screens.settings.localmedia.LocalMediaSettingsScreen
import aos.vimo.ui.screens.settings.network.NetworkSettingsScreen
import aos.vimo.ui.screens.settings.notifications.NotificationSettingsScreen
import aos.vimo.ui.screens.settings.playback.BufferSettingsScreen
import aos.vimo.ui.screens.settings.playback.PlaybackSettingsScreen
import aos.vimo.ui.screens.settings.profiles.ProfileEditScreen
import aos.vimo.ui.screens.settings.profiles.ProfilesScreen
import aos.vimo.ui.screens.settings.quality.QualitySettingsScreen
import aos.vimo.ui.screens.settings.region.LanguageRegionScreen
import aos.vimo.ui.screens.settings.scrobbling.ScrobblingScreen
import aos.vimo.ui.screens.settings.security.SecurityScreen
import aos.vimo.ui.screens.settings.taste.DiscoverChannelsScreen
import aos.vimo.ui.screens.settings.taste.FavouriteArtistsScreen
import aos.vimo.ui.screens.settings.taste.HiddenContentScreen
import aos.vimo.ui.screens.settings.taste.InterestsScreen
import aos.vimo.ui.screens.settings.taste.TasteScreen
import aos.vimo.ui.screens.settings.topics.TopicPreferencesScreen
import aos.vimo.ui.screens.settings.wellbeing.WellbeingScreen
import aos.vimo.ui.screens.settings.widgets.WidgetsSettingsScreen
import aos.vimo.ui.screens.sync.SyncScreen

/**
 * The page a [SettingsTarget] opens. [onBack] is null for the root page beside the settings list,
 * where there is nothing to go back to; [onNavigate] opens a sub-page over this one.
 */
@Composable
internal fun SettingsDetail(
    target: SettingsTarget,
    onBack: (() -> Unit)?,
    onNavigate: (SettingsTarget) -> Unit,
    onOpenRecap: () -> Unit,
    options: SettingsHostOptions = SettingsHostOptions(),
) {
    options.pages[target.destination]?.let { page ->
        page(onBack)
        return
    }
    when (target.destination) {
        SettingsDestination.HOME,
        SettingsDestination.APPEARANCE,
        -> {
            AppearanceScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate)
        }

        SettingsDestination.TASTE -> {
            TasteScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate, onOpenRecap = onOpenRecap)
        }

        SettingsDestination.INTERESTS -> {
            InterestsScreen(onBack = onBack, highlight = target.highlight, groupRef = target.tab, onNavigate = onNavigate)
        }

        SettingsDestination.HIDDEN_CONTENT -> {
            HiddenContentScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.FAVOURITE_ARTISTS -> {
            FavouriteArtistsScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.DISCOVER_CHANNELS -> {
            DiscoverChannelsScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.THEME -> {
            ThemeScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate)
        }

        SettingsDestination.FONT -> {
            FontScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.CUSTOM_THEME -> {
            CustomThemesScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate)
        }

        SettingsDestination.CUSTOM_THEME_EDIT -> {
            CustomThemeEditorScreen(
                themeId = target.tab,
                onBack = onBack,
                highlight = target.highlight,
            )
        }

        SettingsDestination.NAVIGATION_BAR -> {
            NavigationBarScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.CONTENT -> {
            ContentSettingsScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate)
        }

        SettingsDestination.MUSIC_HOME -> {
            MusicHomeSettingsScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.LIBRARY -> {
            LibrarySettingsScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.DATE_TIME -> {
            DateTimeScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.PLAYER_APPEARANCE -> {
            PlayerAppearanceScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.LANGUAGE_REGION -> {
            LanguageRegionScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.PLAYBACK -> {
            PlaybackSettingsScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate)
        }

        SettingsDestination.BUFFER -> {
            BufferSettingsScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate)
        }

        SettingsDestination.EQUALIZER -> {
            EqualizerScreen(onBack = onBack, inSettings = true, highlight = target.highlight)
        }

        SettingsDestination.QUALITY -> {
            QualitySettingsScreen(onBack = onBack, highlight = target.highlight, tab = target.tab)
        }

        SettingsDestination.TOPICS -> {
            TopicPreferencesScreen(onBack = onBack, highlight = target.highlight, tab = target.tab)
        }

        SettingsDestination.INTEGRATIONS -> {
            IntegrationsScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate)
        }

        SettingsDestination.SCROBBLING -> {
            ScrobblingScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.DISCORD_PRESENCE -> {
            DiscordCustomizeScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.BACKUP -> {
            BackupScreen(onBack = onBack, highlight = target.highlight, tab = target.tab)
        }

        SettingsDestination.SYNC -> {
            SyncScreen(onBack = onBack)
        }

        SettingsDestination.PROFILES -> {
            ProfilesScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate)
        }

        SettingsDestination.PROFILE_EDIT -> {
            ProfileEditScreen(profileId = target.tab, onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.HISTORY -> {
            HistorySettingsScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.DOWNLOADS -> {
            DownloadSettingsScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate)
        }

        SettingsDestination.LOCAL_MEDIA -> {
            LocalMediaSettingsScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.CHANNEL_AUTO_DOWNLOAD -> {
            ChannelAutoDownloadScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.NOTIFICATIONS -> {
            NotificationSettingsScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.NETWORK -> {
            NetworkSettingsScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.WELLBEING -> {
            WellbeingScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.SECURITY -> {
            SecurityScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.WIDGETS -> {
            WidgetsSettingsScreen(onBack = onBack, highlight = target.highlight)
        }

        SettingsDestination.ABOUT -> {
            AboutScreen(onBack = onBack, highlight = target.highlight, onNavigate = onNavigate)
        }

        SettingsDestination.REMOTE_GUIDE -> {
            Unit
        }

        SettingsDestination.DIAGNOSTICS -> {
            DiagnosticsScreen(onBack = onBack, highlight = target.highlight)
        }
    }
}
