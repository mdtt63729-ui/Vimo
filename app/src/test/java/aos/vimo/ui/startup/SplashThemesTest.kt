package aos.vimo.ui.startup

import androidx.compose.ui.graphics.Color
import aos.vimo.R
import aos.vimo.util.AppIcons
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SplashThemesTest {
    @Test
    fun `every launcher alias has a splash on every tone`() {
        val styles = SplashTone.entries.flatMap { tone -> AppIcons.ALL_SUFFIXES.map { splashThemeFor(it, tone) } }

        assertThat(styles).doesNotContain(0)
    }

    @Test
    fun `the splash follows the tone`() {
        assertThat(splashThemeFor(AppIcons.DEFAULT_SUFFIX, SplashTone.LIGHT)).isEqualTo(R.style.Theme_Vimo_Starting_Light)
        assertThat(splashThemeFor(AppIcons.DEFAULT_SUFFIX, SplashTone.DARK)).isEqualTo(R.style.Theme_Vimo_Starting_Dark)
        assertThat(splashThemeFor(AppIcons.DEFAULT_SUFFIX, SplashTone.BLACK)).isEqualTo(R.style.Theme_Vimo_Starting_Black)
    }

    @Test
    fun `the tone follows the theme background`() {
        assertThat(splashTone(Color.Black)).isEqualTo(SplashTone.BLACK)
        assertThat(splashTone(Color(0xFF0F0F0F))).isEqualTo(SplashTone.DARK)
        assertThat(splashTone(Color.White)).isEqualTo(SplashTone.LIGHT)
    }
}
