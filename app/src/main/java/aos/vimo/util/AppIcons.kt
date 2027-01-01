package aos.vimo.util

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import aos.vimo.R

/** A launcher alias: its manifest suffix, the name the picker shows and the adaptive icon it installs. */
data class LauncherIcon(
    val suffix: String,
    @StringRes val nameRes: Int,
    @DrawableRes val iconRes: Int,
)

object AppIcons {
    /** Component name prefix shared by every alias (the application id namespace). */
    const val NAMESPACE = "aos.vimo"

    /** The alias enabled by default in the manifest. Used as a safe fallback. */
    const val DEFAULT_SUFFIX = ".IconVimo"

    /**
     * Every launcher alias, in manifest declaration order. The app ships one icon, so the list holds
     * the single launcher entry the manifest declares.
     */
    val ALL: List<LauncherIcon> =
        listOf(
            LauncherIcon(".IconVimo", R.string.icon_name_vimo, R.mipmap.ic_launcher),
        )

    val ALL_SUFFIXES: List<String> = ALL.map { it.suffix }

    fun icon(suffix: String): LauncherIcon = ALL.firstOrNull { it.suffix == suffix } ?: ALL.first { it.suffix == DEFAULT_SUFFIX }
}
