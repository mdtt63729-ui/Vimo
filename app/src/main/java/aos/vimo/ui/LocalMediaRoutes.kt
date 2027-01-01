package aos.vimo.ui

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import aos.vimo.R
import aos.vimo.data.localmedia.toMusicTrack
import aos.vimo.data.localmedia.toVideo
import aos.vimo.ui.components.layout.navigation.LOCAL_MEDIA_ROUTE
import aos.vimo.ui.components.layout.navigation.LOCAL_MEDIA_TAB_ROUTE
import aos.vimo.ui.components.settings.SettingsDestination
import aos.vimo.ui.components.settings.SettingsTarget
import aos.vimo.ui.screens.library.LocalMediaScreen
import aos.vimo.ui.screens.music.sharedMusicPlayerViewModel
import aos.vimo.ui.screens.player.VideoPlayerViewModel

/** The local media page, opened from Library with a back arrow, and as the Local media tab without one. */
internal fun NavGraphBuilder.localMediaRoutes(
    navController: NavHostController,
    playerViewModel: VideoPlayerViewModel,
    onMusicStarted: () -> Unit,
) {
    listOf(LOCAL_MEDIA_ROUTE, LOCAL_MEDIA_TAB_ROUTE).forEach { route ->
        page(route) {
            val musicPlayerViewModel = sharedMusicPlayerViewModel()
            val localTitle = stringResource(R.string.local_media_title)
            LocalMediaScreen(
                onBackClick = if (route == LOCAL_MEDIA_ROUTE) ({ navController.popBackStack() }) else null,
                onPlayVideos = { items, index, shuffle ->
                    playerViewModel.playPlaylist(items.map { it.toVideo() }, index, localTitle, shuffle)
                },
                onPlayMusic = { items, index, shuffle ->
                    val tracks = items.map { it.toMusicTrack() }.let { if (shuffle) it.shuffled() else it }
                    val start = if (shuffle) tracks.first() else tracks[index]
                    musicPlayerViewModel.loadAndPlayTrack(start, tracks, localTitle)
                    onMusicStarted()
                },
                onOpenSettings = {
                    navController.navigate("settings?target=${SettingsTarget(SettingsDestination.LOCAL_MEDIA).encode()}")
                },
            )
        }
    }
}
