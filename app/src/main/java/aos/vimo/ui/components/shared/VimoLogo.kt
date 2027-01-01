package aos.vimo.ui.components.shared

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import aos.vimo.R

private const val LOGO_ASPECT = 1f

/** The app's mark, drawn from the Vimo icon art. Size it by width. */
@Composable
fun VimoLogo(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_vimo_logo),
        contentDescription = null,
        modifier = modifier.aspectRatio(LOGO_ASPECT),
    )
}
