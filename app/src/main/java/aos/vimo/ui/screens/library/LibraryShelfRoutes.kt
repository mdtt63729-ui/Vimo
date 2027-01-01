package aos.vimo.ui.screens.library

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aos.vimo.R
import aos.vimo.data.model.PlaylistInfo
import aos.vimo.data.model.Video
import aos.vimo.data.music.DownloadedTrack
import aos.vimo.data.music.model.MusicTrack
import aos.vimo.data.video.DownloadedVideo
import aos.vimo.ui.components.PlaylistCard
import aos.vimo.ui.components.PlaylistCardLayout
import aos.vimo.ui.components.library.LibraryAlbumCard
import aos.vimo.ui.components.library.LibraryEmptyShelf
import aos.vimo.ui.components.library.LibraryMediaItem
import aos.vimo.ui.components.library.LibraryMediaShelf
import aos.vimo.ui.components.library.LibrarySection
import aos.vimo.ui.components.library.LibraryShelf
import aos.vimo.ui.components.library.LibraryShelfPlaceholder
import aos.vimo.ui.components.library.LibraryShelfRemoval
import aos.vimo.ui.components.library.LibraryShelfVideoCard
import aos.vimo.ui.components.library.LibraryShortsShelf
import aos.vimo.ui.components.shared.card.smallThumbnails
import aos.vimo.ui.components.shared.quickactions.sharedQuickActionsViewModel
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun LibraryMediaShelfRoute(
    section: LibrarySection,
    itemsFlow: StateFlow<List<LibraryMediaItem>?>,
    onTitleClick: () -> Unit,
    onVideoClick: (Video) -> Unit,
    onMusicClick: (MusicTrack, List<MusicTrack>, String) -> Unit,
    onDownloadedVideoClick: (List<DownloadedVideo>, Int) -> Unit,
    onDownloadedMusicClick: (List<DownloadedTrack>, Int) -> Unit,
    emptyMessage: String? = null,
) {
    val items by itemsFlow.collectAsStateWithLifecycle()
    val title = section.title
    when {
        items == null -> {
            LibraryShelfPlaceholder(title = title, icon = section.icon)
        }

        items.isNullOrEmpty() && emptyMessage != null -> {
            LibraryEmptyShelf(title = title, icon = section.icon, message = emptyMessage, onTitleClick = onTitleClick)
        }

        items.isNullOrEmpty() -> {
            Unit
        }

        else -> {
            LibraryMediaShelf(
                title = title,
                icon = section.icon,
                items = items.orEmpty(),
                sourceName = title,
                onTitleClick = onTitleClick,
                onVideoClick = onVideoClick,
                onMusicClick = onMusicClick,
                onDownloadedVideoClick = onDownloadedVideoClick,
                onDownloadedMusicClick = onDownloadedMusicClick,
                videoRemoval = rememberShelfRemoval(section),
            )
        }
    }
}

@Composable
internal fun LibraryPlaylistsShelf(
    section: LibrarySection,
    videoPlaylistsFlow: StateFlow<List<PlaylistInfo>?>?,
    musicPlaylistsFlow: StateFlow<List<PlaylistInfo>?>?,
    onTitleClick: () -> Unit,
    onVideoPlaylistClick: (String) -> Unit,
    onMusicPlaylistClick: (String) -> Unit,
) {
    val videoPlaylists = videoPlaylistsFlow?.collectAsStateWithLifecycle()?.value
    val musicPlaylists = musicPlaylistsFlow?.collectAsStateWithLifecycle()?.value
    val title = section.title

    if (videoPlaylists == null && musicPlaylists == null) {
        LibraryShelfPlaceholder(title = title, icon = section.icon)
        return
    }
    if (videoPlaylists.isNullOrEmpty() && musicPlaylists.isNullOrEmpty()) return

    LibraryShelf(
        title = title,
        icon = section.icon,
        onTitleClick = onTitleClick,
        firstKey = videoPlaylists?.firstOrNull()?.id,
    ) { cardWidth ->
        items(
            items = videoPlaylists.orEmpty(),
            key = { "video-${it.id}" },
            contentType = { "video-playlist" },
        ) { playlist ->
            PlaylistCard(
                playlist = playlist,
                onClick = { onVideoPlaylistClick(playlist.id) },
                layout = PlaylistCardLayout.SHELF,
                modifier = Modifier.width(cardWidth),
            )
        }
        items(
            items = musicPlaylists.orEmpty(),
            key = { "music-${it.id}" },
            contentType = { "music-playlist" },
        ) { playlist ->
            LibraryAlbumCard(
                title = playlist.name,
                subtitle = stringResource(R.string.tracks_count_template, playlist.videoCount),
                thumbnailUrl = playlist.thumbnailUrl,
                onClick = { onMusicPlaylistClick(playlist.id) },
                artworkSize = cardWidth * 9f / 16f,
            )
        }
    }
}

@Composable
internal fun LibraryVideoShelf(
    section: LibrarySection,
    videosFlow: StateFlow<List<Video>?>,
    onTitleClick: () -> Unit,
    onVideoClick: (Video) -> Unit,
) {
    val videos by videosFlow.collectAsStateWithLifecycle()
    val title = section.title
    when {
        videos == null -> {
            LibraryShelfPlaceholder(title = title, icon = section.icon)
        }

        videos.isNullOrEmpty() -> {
            Unit
        }

        else -> {
            val removal = rememberShelfRemoval(section)
            LibraryShelf(
                title = title,
                icon = section.icon,
                onTitleClick = onTitleClick,
                smallCards = smallThumbnails(),
                firstKey = videos?.firstOrNull()?.id,
            ) { cardWidth ->
                items(
                    items = videos.orEmpty(),
                    key = Video::id,
                    contentType = { "video" },
                ) { video ->
                    LibraryShelfVideoCard(
                        video = video,
                        onClick = { onVideoClick(video) },
                        width = cardWidth,
                        removal = removal,
                    )
                }
            }
        }
    }
}

@Composable
internal fun LibraryShortsShelfRoute(
    section: LibrarySection,
    shortsFlow: StateFlow<List<Video>?>,
    onTitleClick: () -> Unit,
    onShortClick: (Video) -> Unit,
) {
    val shorts by shortsFlow.collectAsStateWithLifecycle()
    val title = section.title
    when {
        shorts == null -> {
            LibraryShelfPlaceholder(title = title, icon = section.icon, portrait = true)
        }

        shorts.isNullOrEmpty() -> {
            Unit
        }

        else -> {
            LibraryShortsShelf(
                title = title,
                icon = section.icon,
                shorts = shorts.orEmpty(),
                onTitleClick = onTitleClick,
                onShortClick = onShortClick,
            )
        }
    }
}

/**
 * The remove row a shelf's video menu shares with its list page. Downloads has none: its delete needs
 * that page's Undo and the system's consent for files an earlier install owns.
 */
@Composable
private fun rememberShelfRemoval(section: LibrarySection): LibraryShelfRemoval? {
    val quickActions = sharedQuickActionsViewModel()
    val (labelRes, remove) =
        when (section) {
            LibrarySection.HISTORY -> R.string.remove_from_history to quickActions::removeFromHistory
            LibrarySection.WATCH_LATER -> R.string.remove_from_watch_later to quickActions::removeFromWatchLater
            LibrarySection.LIKED_VIDEOS -> R.string.unlike to quickActions::unlike
            else -> return null
        }
    val label = stringResource(labelRes)
    return remember(label, remove) { LibraryShelfRemoval(label) { video -> remove(video) } }
}
