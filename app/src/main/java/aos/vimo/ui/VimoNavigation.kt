package aos.vimo.ui

import androidx.compose.animation.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import aos.vimo.data.comments.SavedCommentTargetKind
import aos.vimo.data.local.ContentType
import aos.vimo.data.local.PlaylistRepository
import aos.vimo.data.local.SearchFilter
import aos.vimo.data.localmedia.LocalMediaIds
import aos.vimo.data.model.Video
import aos.vimo.data.music.model.toMusicTrack
import aos.vimo.data.music.model.toVideo
import aos.vimo.data.shorts.queue.ShortsQueueSource
import aos.vimo.ui.components.layout.LocalFlowBottomInsets
import aos.vimo.ui.components.layout.navigation.VimoTab
import aos.vimo.ui.components.layout.navigation.MediaNavigator
import aos.vimo.ui.components.musicplayer.sheet.MusicPlayerSheetState
import aos.vimo.ui.components.settings.LocalNewSettings
import aos.vimo.ui.components.settings.SettingsDestination
import aos.vimo.ui.components.settings.SettingsTarget
import aos.vimo.ui.components.videoplayer.PlayerDraggableState
import aos.vimo.ui.screens.channel.ChannelScreen
import aos.vimo.ui.components.layout.navigation.DOWNLOADS_ROUTE
import aos.vimo.ui.components.sites.DownloaderHub
import aos.vimo.ui.screens.equalizer.EqualizerScreen
import aos.vimo.ui.screens.history.HISTORY_FILTER_ARG
import aos.vimo.ui.screens.history.HISTORY_ROUTE_PATTERN
import aos.vimo.ui.screens.history.HistoryScreen
import aos.vimo.ui.screens.history.UNFINISHED_HISTORY_ROUTE
import aos.vimo.ui.screens.home.HomeScreen
import aos.vimo.ui.screens.home.HomeViewModel
import aos.vimo.ui.screens.library.LibraryScreen
import aos.vimo.ui.screens.music.sharedMusicPlayerViewModel
import aos.vimo.ui.screens.notifications.NotificationScreen
import aos.vimo.ui.screens.onboarding.OnboardingScreen
import aos.vimo.ui.screens.player.VideoPlayerViewModel
import aos.vimo.ui.screens.player.state.VideoPlayerUiState
import aos.vimo.ui.screens.playlists.PlaylistDetailScreen
import aos.vimo.ui.screens.playlists.PlaylistsScreen
import aos.vimo.ui.screens.recap.RecapRoutes
import aos.vimo.ui.screens.recap.RecapScreen
import aos.vimo.ui.screens.recap.story.RecapStoryScreen
import aos.vimo.ui.screens.savedcomments.toVideo
import aos.vimo.ui.screens.search.MAX_SEARCH_DEPTH
import aos.vimo.ui.screens.search.SEARCH_DEPTH_ARG
import aos.vimo.ui.screens.search.SEARCH_FILTERS_ARG
import aos.vimo.ui.screens.search.SEARCH_QUERY_ARG
import aos.vimo.ui.screens.search.SEARCH_ROUTE_PATTERN
import aos.vimo.ui.screens.search.SearchScreen
import aos.vimo.ui.screens.search.searchRoute
import aos.vimo.ui.screens.settings.SettingsHost
import aos.vimo.ui.screens.settings.rememberNewSettings
import aos.vimo.ui.screens.settings.wellbeing.TIMES_UP_ROUTE
import aos.vimo.ui.screens.settings.wellbeing.TimesUpScreen
import aos.vimo.ui.screens.shorts.ShortsScreen
import aos.vimo.ui.screens.subscriptions.SubscriptionsScreen
import aos.vimo.ui.screens.update.UPDATE_ROUTE
import aos.vimo.ui.screens.update.UpdateScreen
import kotlinx.coroutines.flow.first

@UnstableApi
fun NavGraphBuilder.flowAppGraph(
    navController: NavHostController,
    mediaNavigator: MediaNavigator,
    currentRoute: MutableState<String>,
    playerSheetState: PlayerDraggableState,
    musicPlayerSheetState: MusicPlayerSheetState,
    homeViewModel: HomeViewModel,
    playerViewModel: VideoPlayerViewModel,
    playerUiStateResult: State<VideoPlayerUiState>,
    playerVisibleState: MutableState<Boolean>,
    disableShortsPlayer: Boolean = false,
    defaultStartRoute: String = "home",
    onMusicStarted: () -> Unit = {},
    openDownloads: () -> Unit = {},
    openLocalMedia: () -> Unit = {},
    searchExitTab: () -> VimoTab = { VimoTab.Home },
    searchIsTab: () -> Boolean = { false },
    showTopBarSearch: () -> Boolean = { true },
) {
    val openSearch: () -> Unit = {
        // With a Search tab in the bar, the icon opens that tab, so Search keeps its state like any other tab.
        if (searchIsTab()) navController.navigateToTab(VimoTab.Search, defaultStartRoute) else navController.navigate("search")
    }

    // =============================================
    // ONBOARDING (First-time user experience)
    // =============================================
    page("onboarding") {
        OnboardingScreen(
            onComplete = {
                // Navigate to the selected default tab and clear the backstack so user can't go back to onboarding
                navController.navigate(defaultStartRoute) {
                    popUpTo("onboarding") { inclusive = true }
                }
            },
        )
    }

    page("home") {
        HomeScreen(
            onVideoClick = { video ->
                navController.openVideoOrShorts(video, disableShortsPlayer) {
                    playerViewModel.playVideo(it)
                }
            },
            onContinueWatchingClick = playerViewModel::playFromHistory,
            onOpenPreview = { video, positionMs -> playerViewModel.playVideo(video, startPositionMs = positionMs) },
            onShortClick = { source ->
                navController.openShortsOrPlayer(source, disableShortsPlayer)
            },
            onSearchClick = openSearch,
            showSearchAction = showTopBarSearch(),
            onNavigateToHistory = {
                navController.navigate(UNFINISHED_HISTORY_ROUTE)
            },
            onOpenShortsFeed = {
                navController.openShorts(ShortsQueueSource.Feed)
            },
            onPlayMix = { videos, title -> playerViewModel.playPlaylist(videos, 0, title, false) },
            onOpenDownloads = openDownloads,
            onOpenSubscriptions = { navController.navigateToTab(VimoTab.Subscriptions, defaultStartRoute) },
            viewModel = homeViewModel,
        )
    }

    page("download") {
        DownloaderHub(onOpenDownloads = { navController.navigate(DOWNLOADS_ROUTE) })
    }

    page(UPDATE_ROUTE) {
        UpdateScreen(onClose = { navController.popBackStack() })
    }

    page(TIMES_UP_ROUTE) {
        TimesUpScreen(onClose = { navController.popBackStack() })
    }

    // Notifications Screen
    page("notifications") {
        NotificationScreen(
            onBackClick = { navController.popBackStack() },
            onNotificationClick = { videoId ->
                navController.navigateToPlayer(videoId)
            },
            onOpenSettings = {
                navController.navigate("settings?target=${SettingsTarget(SettingsDestination.NOTIFICATIONS).encode()}")
            },
        )
    }

    page(
        route = SHORTS_ROUTE_PATTERN,
        arguments =
            listOf(
                navArgument(SHORTS_ROUTE_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { backStackEntry ->
        val source = ShortsQueueSource.decode(backStackEntry.arguments?.getString(SHORTS_ROUTE_ARG))
        val isRootTab = source == ShortsQueueSource.Feed
        ShortsScreen(
            source = source,
            bottomNavOverlayPadding = if (isRootTab) LocalFlowBottomInsets.current.barBottom else 0.dp,
            onBack = {
                navController.popBackStack()
            },
            onChannelClick = { channelId ->
                mediaNavigator.openChannel(channelId)
            },
            onSearch =
                if (isRootTab && showTopBarSearch()) {
                    { navController.navigate(searchRoute("", SearchFilter(contentType = ContentType.SHORTS), depth = 1)) }
                } else {
                    null
                },
        )
    }

    page("subscriptions") { backStackEntry ->
        val openMusic by backStackEntry.savedStateHandle
            .getStateFlow(OPEN_MUSIC_SUBSCRIPTIONS, false)
            .collectAsStateWithLifecycle()
        SubscriptionsScreen(
            openMusicSubscriptions = openMusic,
            onMusicSubscriptionsOpened = { backStackEntry.savedStateHandle[OPEN_MUSIC_SUBSCRIPTIONS] = false },
            onVideoClick = { video ->
                navController.openVideoOrShorts(video, disableShortsPlayer) {
                    playerViewModel.playVideo(it)
                }
            },
            onShortClick = { source ->
                navController.openShortsOrPlayer(source, disableShortsPlayer)
            },
            onChannelClick = { channel ->
                if (channel.isMusic && channel.id.isNotBlank()) {
                    mediaNavigator.openArtist(channel.id)
                } else {
                    mediaNavigator.openChannel(channel.url.ifBlank { channel.id })
                }
            },
            onOpenSearch = openSearch,
            showGlobalSearchAction = showTopBarSearch(),
        )
    }

    page("library") {
        val musicPlayerViewModel = sharedMusicPlayerViewModel()
        val downloadsSourceName =
            androidx.compose.ui.res.stringResource(
                aos.vimo.R.string.library_downloads_label,
            )
        LibraryScreen(
            onOpenRecap = { period -> navController.navigate(period?.let { RecapRoutes.story(it) } ?: RecapRoutes.stats()) },
            onNavigateToHistory = {
                navController.navigate("history")
            },
            onNavigateToPlaylists = { kind ->
                navController.navigate(if (kind == null) "playlists" else "playlists?kind=${kind.name}")
            },
            onNavigateToLikedVideos = {
                navController.navigate("playlist/${PlaylistRepository.LIKED_VIDEOS_ID}")
            },
            onNavigateToLikedMusic = {
                mediaNavigator.openMusicPlaylist(PlaylistRepository.LIKED_MUSIC_ID)
            },
            onNavigateToWatchLater = {
                navController.navigate("playlist/${PlaylistRepository.WATCH_LATER_ID}")
            },
            onNavigateToSavedShorts = {
                navController.navigate("savedShorts")
            },
            onNavigateToDownloads = openDownloads,
            onNavigateToLocalMedia = openLocalMedia,
            onNavigateToNotes = {
                navController.navigate("notes")
            },
            onNavigateToSavedComments = {
                navController.navigate("savedComments")
            },
            onManageData = {
                navController.navigate("settings")
            },
            onVideoClick = { video ->
                navController.openVideoOrShorts(video, disableShortsPlayer) { playerViewModel.playVideo(it) }
            },
            onHistoryVideoClick = { video ->
                navController.openVideoOrShorts(video, disableShortsPlayer, playerViewModel::playFromHistory)
            },
            onMusicClick = { track, queue, sourceName ->
                musicPlayerViewModel.loadAndPlayTrack(track, queue, sourceName)
                onMusicStarted()
            },
            onPlaylistClick = { playlistId ->
                navController.navigate("playlist/$playlistId")
            },
            onMusicPlaylistClick = { playlistId ->
                mediaNavigator.openMusicPlaylist(playlistId)
            },
            onDownloadedVideoClick = { videos, index ->
                val videoList = videos.map { it.video }
                playerViewModel.playPlaylist(videoList, index, downloadsSourceName)
            },
            onDownloadedMusicClick = { tracks, index ->
                val musicTracks = tracks.map { it.track }
                val selectedTrack = musicTracks[index]
                musicPlayerViewModel.loadAndPlayTrack(selectedTrack, musicTracks, downloadsSourceName)
                onMusicStarted()
            },
            onSavedShortClick = { video ->
                navController.openShortsOrPlayer(ShortsQueueSource.Saved(video.id), disableShortsPlayer)
            },
        )
    }

    page(
        route = SEARCH_ROUTE_PATTERN,
        arguments =
            listOf(
                navArgument(SEARCH_QUERY_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(SEARCH_FILTERS_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(SEARCH_DEPTH_ARG) {
                    type = NavType.IntType
                    defaultValue = 1
                },
            ),
    ) { entry ->
        val depth = entry.arguments?.getInt(SEARCH_DEPTH_ARG) ?: 1
        // Search owns the whole screen, the way YouTube's does.
        SearchScreen(
            onNewSearch = { query, filters ->
                navController.navigate(searchRoute(query, filters, minOf(depth + 1, MAX_SEARCH_DEPTH))) {
                    if (depth >= MAX_SEARCH_DEPTH) popUpTo(entry.destination.id) { inclusive = true }
                }
            },
            onVideoClick = { video ->
                navController.openVideoOrShorts(video, disableShortsPlayer) { playerViewModel.playVideo(it) }
            },
            onShortsQueue = { source ->
                navController.openShortsOrPlayer(source, disableShortsPlayer)
            },
            onChannelClick = { channel ->
                mediaNavigator.openChannel(channel.url.ifBlank { channel.id })
            },
            onPlaylistClick = { playlist ->
                navController.navigate("playlist/${playlist.id}")
            },
            onBack = {
                // As the opening tab Search has nothing under it, and Home may be hidden (#1697).
                if (navController.previousBackStackEntry != null) {
                    navController.popBackStack()
                } else {
                    navController.navigateToTab(searchExitTab(), defaultStartRoute)
                }
            },
        )
    }

    page(EQUALIZER_ROUTE) {
        CompositionLocalProvider(LocalNewSettings provides rememberNewSettings()) {
            EqualizerScreen(onBack = { navController.popBackStack() })
        }
    }

    page("categories") {
        aos.vimo.ui.screens.categories.CategoriesScreen(
            onVideoClick = { video ->
                navController.openVideoOrShorts(video, disableShortsPlayer) { playerViewModel.playVideo(it) }
            },
            onShortClick = { videoId ->
                navController.openShortsOrPlayer(ShortsQueueSource.SeededFeed(videoId), disableShortsPlayer)
            },
            onPlaylistClick = { playlistId ->
                navController.navigate("playlist/$playlistId")
            },
        )
    }

    page(
        route = "settings?target={target}",
        arguments =
            listOf(
                navArgument("target") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { backStackEntry ->
        SettingsHost(
            start = SettingsTarget.decode(backStackEntry.arguments?.getString("target")),
            onExit = { navController.popBackStack() },
            onOpenDonations = { navController.navigate("donations") },
            onOpenRecap = { navController.navigate(RecapRoutes.stats()) },
            onOpenUpdate = { navController.navigate(UPDATE_ROUTE) },
        )
    }

    page(
        route = RecapRoutes.STATS,
        arguments =
            listOf(
                navArgument(RecapRoutes.ARG_PERIOD) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { backStackEntry ->
        RecapScreen(
            onBack = { navController.popBackStack() },
            onPlayStory = { period, source -> navController.navigate(RecapRoutes.story(period, source)) },
            startAt = RecapRoutes.decode(backStackEntry.arguments?.getString(RecapRoutes.ARG_PERIOD)),
        )
    }

    page(
        route = RecapRoutes.STORY,
        arguments =
            listOf(
                navArgument(RecapRoutes.ARG_PERIOD) { type = NavType.StringType },
                navArgument(RecapRoutes.ARG_SOURCE) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { backStackEntry ->
        val period = RecapRoutes.decode(backStackEntry.arguments?.getString(RecapRoutes.ARG_PERIOD))
        if (period == null) {
            LaunchedEffect(Unit) { navController.popBackStack() }
        } else {
            RecapStoryScreen(
                period = period,
                source = RecapRoutes.decodeSource(backStackEntry.arguments?.getString(RecapRoutes.ARG_SOURCE)),
                onClose = { navController.popBackStack() },
            )
        }
    }

    page("donations") {
        aos.vimo.ui.screens.settings.about.DonationsScreen(
            onNavigateBack = { navController.popBackStack() },
        )
    }

    page(
        route = "channel?url={channelUrl}",
        arguments = listOf(navArgument("channelUrl") { type = NavType.StringType }),
    ) { backStackEntry ->
        val channelUrl =
            backStackEntry.arguments?.getString("channelUrl")?.let {
                java.net.URLDecoder.decode(it, "UTF-8")
            } ?: ""

        ChannelScreen(
            channelUrl = channelUrl,
            onVideoClick = { video ->
                navController.openVideoOrShorts(video, disableShortsPlayer) { playerViewModel.playVideo(it) }
            },
            onChannelClick = { channelId ->
                mediaNavigator.openChannel(channelId)
            },
            onShortClick = { videoId, sortIndex ->
                navController.openShortsOrPlayer(
                    ShortsQueueSource.Channel(channelUrl = channelUrl, startVideoId = videoId, sortIndex = sortIndex),
                    disableShortsPlayer,
                )
            },
            onPlaylistClick = { playlistId ->
                navController.navigate("playlist/$playlistId")
            },
            onBackClick = { navController.popBackStack() },
        )
    }

    // History Screen
    page(
        route = HISTORY_ROUTE_PATTERN,
        arguments =
            listOf(
                navArgument(HISTORY_FILTER_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) {
        val musicPlayerViewModel = sharedMusicPlayerViewModel()
        HistoryScreen(
            onVideoClick = { track ->
                val deviceFile = LocalMediaIds.videoUri(track.videoId)
                if (deviceFile != null) {
                    val video =
                        aos.vimo.data.model.Video(
                            id = track.videoId,
                            title = track.title,
                            channelName = track.artist,
                            channelId = "",
                            thumbnailUrl = deviceFile.toString(),
                            duration = track.duration,
                            viewCount = 0,
                            uploadDate = "",
                        )
                    playerViewModel.playLocalVideo(video, deviceFile.toString())
                } else {
                    playerViewModel.playFromHistory(track.toVideo())
                }
            },
            onShortsQueue = { source ->
                navController.openShortsOrPlayer(source, disableShortsPlayer)
            },
            onMusicClick = { track, queue ->
                musicPlayerViewModel.loadAndPlayTrack(track, queue, "History")
                onMusicStarted()
            },
            onBackClick = { navController.popBackStack() },
        )
    }

    // Playlists Screen
    page(
        route = "playlists?kind={kind}",
        arguments =
            listOf(
                navArgument("kind") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { backStackEntry ->
        val fixedKind =
            backStackEntry.arguments?.getString("kind")?.let { name ->
                aos.vimo.ui.components.shared.MediaKind.entries
                    .firstOrNull { it.name == name }
            }
        PlaylistsScreen(
            fixedKind = fixedKind,
            onBackClick = { navController.popBackStack() },
            onVideoPlaylistClick = { playlist ->
                navController.navigate("playlist/${playlist.id}")
            },
            onMusicPlaylistClick = { playlist ->
                mediaNavigator.openMusicPlaylist(playlist.id)
            },
            onPlayPlaylist = { playlist ->
                navController.navigate(widgetPlaylistRoute(playlist.id, shuffle = false))
            },
        )
    }

    // Playlist Detail Screen
    page(
        "playlist/{playlistId}",
        arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
    ) { _ ->
        val musicPlayerViewModel = sharedMusicPlayerViewModel()
        PlaylistDetailScreen(
            onNavigateBack = { navController.popBackStack() },
            onPlayPlaylist = { videos, index, shuffle, title, more ->
                val start = videos[index]
                if (start.isMusic) {
                    // A YouTube Music playlist plays in the music player, like any other song list.
                    val tracks = videos.filter { it.isMusic }.map { it.toMusicTrack() }
                    musicPlayerViewModel.loadAndPlayTrack(start.toMusicTrack(), tracks, title)
                    onMusicStarted()
                } else {
                    playerViewModel.playPlaylist(videos, index, title, shuffle, more)
                }
            },
        )
    }

    // Saved Shorts Grid
    page("savedShorts") {
        aos.vimo.ui.screens.library.SavedShortsGridScreen(
            onBackClick = { navController.popBackStack() },
            onVideoClick = { videoId ->
                navController.openShortsOrPlayer(ShortsQueueSource.Saved(videoId), disableShortsPlayer)
            },
        )
    }

    page("notes") {
        aos.vimo.ui.screens.notes.NotesScreen(
            onBackClick = { navController.popBackStack() },
            onPlay = { video, startPositionMs -> playerViewModel.playVideo(video, startPositionMs = startPositionMs) },
        )
    }

    page("savedComments") {
        aos.vimo.ui.screens.savedcomments.SavedCommentsScreen(
            onBackClick = { navController.popBackStack() },
            onOpen = { target ->
                if (target.kind == SavedCommentTargetKind.Post) {
                    navController.navigate(communityPostRoute(target.id))
                } else {
                    navController.openVideoOrShorts(target.toVideo(), disableShortsPlayer) { playerViewModel.playVideo(it) }
                }
            },
        )
    }

    downloadsRoutes(navController, mediaNavigator, playerViewModel, onMusicStarted)

    localMediaRoutes(navController, playerViewModel, onMusicStarted)

    postRoutes(navController, mediaNavigator)

    musicRoutes(navController, mediaNavigator, currentRoute, playerViewModel, defaultStartRoute, onMusicStarted)

    widgetPlaybackRoutes(navController, defaultStartRoute, playerViewModel, onMusicStarted)

    linkPlaybackRoutes(
        navController = navController,
        playerViewModel = playerViewModel,
        playerUiStateResult = playerUiStateResult,
        playerSheetState = playerSheetState,
        playerVisibleState = playerVisibleState,
        defaultStartRoute = defaultStartRoute,
        onMusicStarted = onMusicStarted,
    )
}
