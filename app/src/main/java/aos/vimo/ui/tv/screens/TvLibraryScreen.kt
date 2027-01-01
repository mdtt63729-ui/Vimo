package aos.vimo.ui.tv.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aos.vimo.R
import aos.vimo.data.local.PlaylistRepository
import aos.vimo.data.model.Video
import aos.vimo.data.music.DownloadedTrack
import aos.vimo.data.music.model.MusicTrack
import aos.vimo.data.video.DownloadedVideo
import aos.vimo.ui.components.layout.flowBottomContentPadding
import aos.vimo.ui.components.library.LibrarySection
import aos.vimo.ui.components.shared.VimoEmptyState
import aos.vimo.ui.components.shared.MediaKind
import aos.vimo.ui.screens.library.LibraryViewModel
import aos.vimo.ui.screens.library.libraryShelves
import aos.vimo.ui.screens.library.visibleContentSections
import aos.vimo.ui.tv.components.TvScreenFrame

/** Local media and saved Shorts stay off TV, as the July redesign decided. */
private val NOT_ON_TV = setOf(LibrarySection.LOCAL_MEDIA, LibrarySection.SAVED_SHORTS)

private val ShelfSpacing = 24.dp

/**
 * TV Library: the phone's shelves for every section the user shows (#1336), each title opening the
 * section's own page, from the same LibraryViewModel.
 */
@Composable
fun TvLibraryScreen(
    onVideoClick: (Video) -> Unit,
    onHistoryVideoClick: (Video) -> Unit,
    onMusicClick: (MusicTrack, List<MusicTrack>, String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPlaylists: (MediaKind?) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenMusicPlaylist: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onDownloadedVideoClick: (List<DownloadedVideo>, Int) -> Unit,
    onDownloadedMusicClick: (List<DownloadedTrack>, Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val separatePlaylistKinds by viewModel.separatePlaylistKinds.collectAsStateWithLifecycle()
    val isLibraryEmpty by viewModel.isLibraryEmpty.collectAsStateWithLifecycle()
    val hiddenSections by viewModel.hiddenSections.collectAsStateWithLifecycle()

    TvScreenFrame(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = flowBottomContentPadding(extra = 24.dp)),
            verticalArrangement = Arrangement.spacedBy(ShelfSpacing),
        ) {
            val hidden = hiddenSections ?: return@LazyColumn
            if (isLibraryEmpty) {
                item(key = "library-empty", contentType = "empty") {
                    VimoEmptyState(
                        title = stringResource(R.string.library_empty_title),
                        subtitle = stringResource(R.string.library_empty_body),
                        icon = Icons.Outlined.VideoLibrary,
                    )
                }
                return@LazyColumn
            }
            libraryShelves(
                viewModel = viewModel,
                sections = visibleContentSections(hidden, separatePlaylistKinds, shortsEnabled = false).filterNot { it in NOT_ON_TV },
                onOpenSection = { section ->
                    when (section) {
                        LibrarySection.HISTORY -> onOpenHistory()
                        LibrarySection.PLAYLISTS -> onOpenPlaylists(null)
                        LibrarySection.VIDEO_PLAYLISTS -> onOpenPlaylists(MediaKind.Videos)
                        LibrarySection.MUSIC_PLAYLISTS -> onOpenPlaylists(MediaKind.Music)
                        LibrarySection.WATCH_LATER -> onOpenPlaylist(PlaylistRepository.WATCH_LATER_ID)
                        LibrarySection.LIKED_VIDEOS -> onOpenPlaylist(PlaylistRepository.LIKED_VIDEOS_ID)
                        LibrarySection.LIKED_MUSIC -> onOpenMusicPlaylist(PlaylistRepository.LIKED_MUSIC_ID)
                        LibrarySection.DOWNLOADS -> onOpenDownloads()
                        else -> Unit
                    }
                },
                onVideoClick = onVideoClick,
                onHistoryVideoClick = onHistoryVideoClick,
                onMusicClick = onMusicClick,
                onPlaylistClick = onOpenPlaylist,
                onMusicPlaylistClick = onOpenMusicPlaylist,
                onDownloadedVideoClick = onDownloadedVideoClick,
                onDownloadedMusicClick = onDownloadedMusicClick,
                onSavedShortClick = onVideoClick,
            )
        }
    }
}
