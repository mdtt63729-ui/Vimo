package aos.vimo.ui.startup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontFamily
import aos.vimo.data.local.AppFontPreferences
import aos.vimo.data.local.LoadingAnimation
import aos.vimo.data.local.LocalDataManager
import aos.vimo.ui.components.shared.LocalClassicLoadingIndicator
import aos.vimo.ui.components.shared.LocalLoadingAnimation
import aos.vimo.ui.components.shared.LocalMarqueeEnabled
import aos.vimo.ui.components.shared.LocalSkeletonGradientEnabled
import aos.vimo.ui.theme.CustomTheme
import aos.vimo.ui.theme.VimoFontFamily
import aos.vimo.ui.theme.VimoTheme
import aos.vimo.ui.theme.ThemeMode
import aos.vimo.ui.theme.ThemeVariant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Every stored theme choice the root theme needs, read as one value so the first frame has all of them. */
@Immutable
data class ThemeSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeVariant: ThemeVariant = ThemeVariant.DARK,
    val customTheme: CustomTheme? = null,
    val systemLightThemeMode: ThemeMode = ThemeMode.DARK,
    val systemDarkThemeMode: ThemeMode = ThemeMode.DARK,
    val systemDarkThemeVariant: ThemeVariant = ThemeVariant.DARK,
    val fontFamily: FontFamily = VimoFontFamily,
    val skeletonGradient: Boolean = false,
    val loadingAnimation: LoadingAnimation = LoadingAnimation.PULSE,
    val marqueeEnabled: Boolean = true,
    val classicLoadingIndicator: Boolean = false,
)

fun LocalDataManager.themeSettings(fonts: AppFontPreferences): Flow<ThemeSettings> =
    combine(themeMode, themeVariant, activeCustomTheme, systemLightThemeMode, systemDarkThemeMode) { mode, variant, custom, light, dark ->
        ThemeSettings(mode, variant, custom, light, dark)
    }.combine(systemDarkThemeVariant) { settings, darkVariant -> settings.copy(systemDarkThemeVariant = darkVariant) }
        .combine(fonts.fontFamily) { settings, family -> settings.copy(fontFamily = family) }
        .combine(skeletonGradient) { settings, gradient -> settings.copy(skeletonGradient = gradient) }
        .combine(loadingAnimation) { settings, animation -> settings.copy(loadingAnimation = animation) }
        .combine(marqueeEnabled) { settings, marquee -> settings.copy(marqueeEnabled = marquee) }
        .combine(classicLoadingIndicator) { settings, classic -> settings.copy(classicLoadingIndicator = classic) }

@Composable
fun VimoTheme(
    settings: ThemeSettings,
    content: @Composable () -> Unit,
) = VimoTheme(
    themeMode = settings.themeMode,
    themeVariant = settings.themeVariant,
    customTheme = settings.customTheme,
    systemLightThemeMode = settings.systemLightThemeMode,
    systemDarkThemeMode = settings.systemDarkThemeMode,
    systemDarkThemeVariant = settings.systemDarkThemeVariant,
    fontFamily = settings.fontFamily,
    content = {
        CompositionLocalProvider(
            LocalSkeletonGradientEnabled provides settings.skeletonGradient,
            LocalLoadingAnimation provides settings.loadingAnimation,
            LocalMarqueeEnabled provides settings.marqueeEnabled,
            LocalClassicLoadingIndicator provides settings.classicLoadingIndicator,
            content = content,
        )
    },
)
