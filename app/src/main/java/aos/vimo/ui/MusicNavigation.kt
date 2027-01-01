package aos.vimo.ui

import androidx.compose.runtime.*
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import aos.vimo.data.localmedia.toMusicTrack
import aos.vimo.data.localmedia.toVideo
import aos.vimo.data.music.model.MusicArtist
import aos.vimo.data.music.model.MusicTrack
import aos.vimo.data.music.model.toMusicTrack
import aos.vimo.data.music.model.toVideo
import aos.vimo.ui.components.layout.navigation.VimoTab
import aos.vimo.ui.components.layout.navigation.MediaNavigator
import aos.vimo.ui.screens.music.EnhancedMusicScreen
import aos.vimo.ui.screens.music.MusicViewModel
import aos.vimo.ui.screens.music.convertSongToMusicTrack
import aos.vimo.ui.screens.music.sharedMusicPlayerViewModel
import aos.vimo.ui.screens.player.VideoPlayerViewModel

/** The music tab and every page reached from it: search, recognition, browse, artists and collections. */
internal fun NavGraphBuilder.musicRoutes(
    navController: NavHostController,
    mediaNavigator: MediaNavigator,
    currentRoute: MutableState<String>,
    playerViewModel: VideoPlayerViewModel,
    defaultStartRoute: String,
    onMusicStarted: () -> Unit,
) {
    page("music") {
        val musicPlayerViewModel = sharedMusicPlayerViewModel()

        EnhancedMusicScreen(
            onSongClick = { track, queue, source ->
                musicPlayerViewModel.loadAndPlayTrack(track, queue, source)

                // Navigate to player
                onMusicStarted()
            },
            onVideoClick = { track ->
                playerViewModel.playVideo(track.toVideo())
            },
            onArtistClick = { channelId ->
                mediaNavigator.openArtist(channelId)
            },
            onSearchClick = {
                navController.navigate("musicSearch")
            },
            onRecognizeClick = {
                navController.navigate("musicRecognize")
            },
            onAlbumClick = { albumId ->
                mediaNavigator.openAlbum(albumId)
            },
            onPlaylistClick = mediaNavigator::openMusicPlaylist,
            onAllPlaylistsClick = {
                navController.navigate("playlists?kind=${aos.vimo.ui.components.shared.MediaKind.Music.name}")
            },
            onAllSubscriptionsClick = {
                currentRoute.value = VimoTab.Subscriptions.route
                navController.navigateToTab(VimoTab.Subscriptions, defaultStartRoute)
                navController.currentBackStackEntry?.savedStateHandle?.set(OPEN_MUSIC_SUBSCRIPTIONS, true)
            },
            onMoodsClick = { item ->
                if (item != null) {
                    // Navigate to browse screen with browseId and params for proper content fetching
                    val encodedParams = android.net.Uri.encode(item.endpoint.params ?: "")
                    navController.navigate("youtube_browse/${item.endpoint.browseId}?params=$encodedParams")
                } else {
                    navController.navigate("moodsAndGenres")
                }
            },
        )
    }

    page("moodsAndGenres") {
        aos.vimo.ui.screens.music.MoodsAndGenresScreen(
            onBackClick = { navController.popBackStack() },
            onGenreClick = { item ->
                val encodedParams = android.net.Uri.encode(item.endpoint.params ?: "")
                navController.navigate("youtube_browse/${item.endpoint.browseId}?params=$encodedParams")
            },
        )
    }

    // Music Search Screen
    page(
        route = "musicSearch?query={query}",
        arguments =
            listOf(
                navArgument("query") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { backStackEntry ->
        val musicPlayerViewModel = sharedMusicPlayerViewModel()
        val initialQuery = backStackEntry.arguments?.getString("query")

        aos.vimo.ui.screens.music.MusicSearchScreen(
            initialQuery = initialQuery,
            onBackClick = { navController.popBackStack() },
            onTrackClick = { track, queue, source ->
                musicPlayerViewModel.loadAndPlayTrack(track, queue, source)
                onMusicStarted()
            },
            onAlbumClick = { albumId ->
                mediaNavigator.openAlbum(albumId)
            },
            onArtistClick = { channelId ->
                mediaNavigator.openArtist(channelId)
            },
            onChannelClick = mediaNavigator::openChannel,
            onPlaylistClick = { playlistId ->
                mediaNavigator.openMusicPlaylist(playlistId)
            },
            onMoodClick = { item ->
                val encodedParams = android.net.Uri.encode(item.endpoint.params ?: "")
                navController.navigate("youtube_browse/${item.endpoint.browseId}?params=$encodedParams")
            },
            onMoodsSeeAll = { navController.navigate("moodsAndGenres") },
            onStartRadio = { track ->
                musicPlayerViewModel.startRadio(track)
                onMusicStarted()
            },
            onPlayWatchPlaylist = { playlistId, params, shuffle ->
                musicPlayerViewModel.playWatchPlaylist(playlistId, params, shuffle).also { played ->
                    if (played) onMusicStarted()
                }
            },
        )
    }

    // Music Recognition (Shazam) Screen
    page("musicRecognize") {
        val musicPlayerViewModel = sharedMusicPlayerViewModel()

        aos.vimo.ui.screens.recognition.RecognitionScreen(
            onBackClick = { navController.popBackStack() },
            onHistoryClick = { navController.navigate("recognitionHistory") },
            onPlay = { track ->
                musicPlayerViewModel.loadAndPlayTrack(track, listOf(track), "Recognized")
                onMusicStarted()
            },
            onRadio = { track ->
                musicPlayerViewModel.startRadio(track)
                onMusicStarted()
            },
            onSearch = { query -> navController.navigate("musicSearch?query=${android.net.Uri.encode(query)}") },
        )
    }

    // Music Recognition History Screen
    page("recognitionHistory") {
        val musicPlayerViewModel = sharedMusicPlayerViewModel()

        aos.vimo.ui.screens.recognition.RecognitionHistoryScreen(
            onBackClick = { navController.popBackStack() },
            onPlay = { track ->
                musicPlayerViewModel.loadAndPlayTrack(track, listOf(track), "Recognized")
                onMusicStarted()
            },
            onSearch = { query -> navController.navigate("musicSearch?query=${android.net.Uri.encode(query)}") },
        )
    }

    // YouTube Browse Screen (for mood/genre content)
    page(
        route = "youtube_browse/{browseId}?params={params}",
        arguments =
            listOf(
                navArgument("browseId") { type = NavType.StringType },
                navArgument("params") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) {
        val musicPlayerViewModel = sharedMusicPlayerViewModel()

        aos.vimo.ui.screens.music.YouTubeBrowseScreen(
            onBackClick = { navController.popBackStack() },
            onSongClick = { song ->
                musicPlayerViewModel.loadAndPlayTrack(convertSongToMusicTrack(song), emptyList())
                onMusicStarted()
            },
            onAlbumClick = { albumId ->
                mediaNavigator.openAlbum(albumId)
            },
            onArtistClick = { channelId ->
                mediaNavigator.openArtist(channelId)
            },
            onPlaylistClick = { playlistId ->
                mediaNavigator.openMusicPlaylist(playlistId)
            },
            onMoreClick = { endpoint ->
                navController.navigate("youtube_browse/${endpoint.browseId}?params=${android.net.Uri.encode(endpoint.params.orEmpty())}")
            },
        )
    }

    // Artist Page
    page(
        MUSIC_ARTIST_ROUTE_PATTERN,
        arguments = listOf(navArgument("channelId") { type = NavType.StringType }),
    ) { backStackEntry ->
        val channelId = backStackEntry.arguments?.getString("channelId") ?: return@page
        val musicPlayerViewModel = sharedMusicPlayerViewModel()
        aos.vimo.ui.screens.music.ArtistRoute(
            channelId = channelId,
            onBackClick = { navController.popBackStack() },
            onTrackClick = { track, queue ->
                musicPlayerViewModel.loadAndPlayTrack(track, queue)
                onMusicStarted()
            },
            onAlbumClick = mediaNavigator::openAlbum,
            onArtistClick = mediaNavigator::openArtist,
            onSeeAllClick = { browseId, params ->
                val encodedParams = if (params != null) android.net.Uri.encode(params) else null
                navController.navigate("artistItems/$channelId/$browseId?params=$encodedParams")
            },
            onPlayWatchPlaylist = { playlistId, params ->
                musicPlayerViewModel.playWatchPlaylist(playlistId, params).also { played ->
                    if (played) onMusicStarted()
                }
            },
            onStartRadio = { track ->
                musicPlayerViewModel.startRadio(track)
                onMusicStarted()
            },
            onGenreClick = { genre -> navController.navigate("musicSearch?query=${android.net.Uri.encode(genre)}") },
        )
    }

    // Artist Items Page (View All)
    page(
        "artistItems/{channelId}/{browseId}?params={params}",
        arguments =
            listOf(
                navArgument("browseId") { type = NavType.StringType },
                navArgument("params") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("channelId") { type = NavType.StringType },
            ),
    ) { backStackEntry ->
        val browseId = backStackEntry.arguments?.getString("browseId") ?: return@page
        val params = backStackEntry.arguments?.getString("params")
        // channelId is available if needed contextually

        val musicViewModel: MusicViewModel =
            aos.vimo.ui.screens.music
                .sharedMusicViewModel()
        val musicPlayerViewModel = sharedMusicPlayerViewModel()

        aos.vimo.ui.screens.music.ArtistItemsScreen(
            browseId = browseId,
            params = params,
            onBackClick = { navController.popBackStack() },
            viewModel = musicViewModel,
            onPlayTracks = { tracks, index ->
                tracks.getOrNull(index)?.let { track ->
                    musicPlayerViewModel.loadAndPlayTrack(track, tracks)
                    onMusicStarted()
                }
            },
            onAlbumClick = { albumId ->
                mediaNavigator.openAlbum(albumId)
            },
            onArtistClick = { id ->
                mediaNavigator.openArtist(id)
            },
            onPlaylistClick = { playlistId ->
                mediaNavigator.openMusicPlaylist(playlistId)
            },
        )
    }

    // Music Playlist Page
    page(
        MUSIC_PLAYLIST_ROUTE_PATTERN,
        arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
    ) { backStackEntry ->
        if (backStackEntry.arguments?.getString("playlistId") == null) return@page
        val musicPlayerViewModel = sharedMusicPlayerViewModel()
        aos.vimo.ui.screens.music.collection.MusicCollectionScreen(
            callbacks =
                aos.vimo.ui.screens.music.collection.MusicCollectionCallbacks(
                    onBackClick = { navController.popBackStack() },
                    onTrackClick = { track, queue, sourceName ->
                        musicPlayerViewModel.loadAndPlayTrack(track, queue, sourceName)
                        onMusicStarted()
                    },
                    onArtistClick = { channelId -> mediaNavigator.openArtist(channelId) },
                    onCollectionClick = { mediaNavigator.openMusicPlaylist(it) },
                    onPlayNext = musicPlayerViewModel::playNext,
                    onAddToQueue = musicPlayerViewModel::addToQueue,
                    onStartRadio = { first, second ->
                        musicPlayerViewModel.startRadio(first, second)
                        onMusicStarted()
                    },
                ),
        )
    }
}
