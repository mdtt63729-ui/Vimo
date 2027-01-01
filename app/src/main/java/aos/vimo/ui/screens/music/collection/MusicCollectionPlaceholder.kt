package aos.vimo.ui.screens.music.collection

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import aos.vimo.R
import aos.vimo.ui.components.layout.topbar.VimoTopBar
import aos.vimo.ui.components.shared.VimoErrorState

/** A collection page with no songs to show yet: loading, or failed with Retry. */
@Composable
internal fun MusicCollectionPlaceholder(
    isLoading: Boolean,
    collectionId: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = { VimoTopBar(title = "", onBack = onBack) },
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (isLoading) {
            MusicCollectionLoadingHero(collectionId, Modifier.padding(padding))
        } else {
            VimoErrorState(
                error = stringResource(R.string.error_failed_to_load_playlist),
                onRetry = onRetry,
                modifier = Modifier.padding(padding),
            )
        }
    }
}
