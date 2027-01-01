package aos.vimo.ui.components.shared

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import aos.vimo.data.account.AccountLibrary
import aos.vimo.data.account.AccountList
import aos.vimo.data.account.AccountListRead
import aos.vimo.data.account.AccountPlaylists
import aos.vimo.data.account.AccountSaveChoices
import aos.vimo.data.account.AccountWatchLater
import aos.vimo.data.account.mergedCount
import aos.vimo.data.account.mixedWithAccount
import aos.vimo.data.local.PlayerPreferences
import aos.vimo.data.local.PlaylistRepository
import aos.vimo.data.model.PlaylistInfo
import aos.vimo.data.model.Video
import aos.vimo.data.playlist.inListOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Optional
import javax.inject.Inject

private const val SHARING_TIMEOUT_MS = 5_000L

data class WatchLaterSummary(
    val count: Int,
    val thumbnailUrl: String,
)

@HiltViewModel
class SaveVideoViewModel
    @Inject
    constructor(
        private val repository: PlaylistRepository,
        playerPreferences: PlayerPreferences,
        accountPlaylists: Optional<AccountPlaylists> = Optional.empty(),
        accountLibrary: Optional<AccountLibrary> = Optional.empty(),
        private val accountWatchLater: AccountWatchLater,
    ) : ViewModel() {
        /** The account's YouTube playlists for the video, listed with Vimo's own; empty without an account. */
        val account = AccountSaveChoices(accountPlaylists.orElse(null), viewModelScope)

        private val _savedIds = MutableStateFlow<Set<String>>(emptySet())
        val savedIds: StateFlow<Set<String>> = _savedIds.asStateFlow()

        private val _membershipLoaded = MutableStateFlow(false)
        val membershipLoaded: StateFlow<Boolean> = _membershipLoaded.asStateFlow()

        private var loadedVideoId: String? = null

        private val _filledIds = MutableStateFlow<Set<String>>(emptySet())

        /** The lists that got every video since [startSavingSeveral]. */
        val filledIds: StateFlow<Set<String>> = _filledIds.asStateFlow()

        val playlists: StateFlow<List<PlaylistInfo>> =
            repository
                .getUserCreatedVideoPlaylistsFlow()
                .inListOrder(playerPreferences.playlistListOrder)
                .distinctUntilChanged()
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(stopTimeoutMillis = SHARING_TIMEOUT_MS),
                    emptyList(),
                )

        /** Watch later as its row shows it: Vimo's videos and then the account's, counted in all. */
        val watchLater: StateFlow<WatchLaterSummary> =
            combine(
                repository.getWatchLaterVideosFlow(),
                accountLibrary.orElse(null)?.read(AccountList.WATCH_LATER) ?: flowOf(AccountListRead()),
            ) { own, onAccount ->
                val videos = own.mixedWithAccount(onAccount)
                WatchLaterSummary(mergedCount(videos.size, onAccount), videos.firstOrNull()?.thumbnailUrl.orEmpty())
            }.distinctUntilChanged()
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(stopTimeoutMillis = SHARING_TIMEOUT_MS),
                    WatchLaterSummary(0, ""),
                )

        fun loadMembership(videoId: String) {
            if (loadedVideoId == videoId) return
            loadedVideoId = videoId
            _membershipLoaded.value = false
            viewModelScope.launch {
                _savedIds.value = repository.getPlaylistIdsForVideo(videoId).toSet()
                _membershipLoaded.value = true
            }
            account.load(videoId)
        }

        /** Whether the video is in Watch later, in Vimo's or on the account's. */
        fun isInWatchLater(savedIds: Set<String>): Boolean =
            PlaylistRepository.WATCH_LATER_ID in savedIds || account.isSaved(AccountSaveChoices.WATCH_LATER_ID)

        fun toggle(
            video: Video,
            collectionId: String,
        ) {
            if (collectionId != PlaylistRepository.WATCH_LATER_ID && account.has(collectionId)) {
                account.set(video.id, collectionId, saved = !account.isSaved(collectionId))
                return
            }
            if (!_membershipLoaded.value) return
            val wasSaved =
                if (collectionId ==
                    PlaylistRepository.WATCH_LATER_ID
                ) {
                    isInWatchLater(_savedIds.value)
                } else {
                    collectionId in _savedIds.value
                }
            if (collectionId == PlaylistRepository.WATCH_LATER_ID) {
                account.show(AccountSaveChoices.WATCH_LATER_ID, saved = !wasSaved)
                accountWatchLater.set(listOf(video.id), saved = !wasSaved)
            }
            if ((collectionId in _savedIds.value) == wasSaved) setLocal(video, collectionId, wasSaved)
        }

        private fun setLocal(
            video: Video,
            collectionId: String,
            wasSaved: Boolean,
        ) {
            _savedIds.update { if (wasSaved) it - collectionId else it + collectionId }
            viewModelScope.launch {
                runCatching {
                    when {
                        collectionId == PlaylistRepository.WATCH_LATER_ID && wasSaved -> {
                            repository.removeFromWatchLater(video.id)
                        }

                        collectionId == PlaylistRepository.WATCH_LATER_ID -> {
                            repository.addToWatchLater(video)
                        }

                        wasSaved -> {
                            repository.removeVideoFromPlaylist(collectionId, video.id)
                        }

                        else -> {
                            repository.addVideoToPlaylist(collectionId, video)
                        }
                    }
                }.onFailure {
                    _savedIds.update { ids -> if (wasSaved) ids + collectionId else ids - collectionId }
                }
            }
        }

        fun startSavingSeveral(videos: List<Video>) {
            _filledIds.value = emptySet()
            loadedVideoId = null
            account.loadForSeveral(videos.map { it.id })
        }

        /** Adds [videos] to a list in their order; ones already in it stay where they are. */
        fun addAll(
            videos: List<Video>,
            collectionId: String,
        ) {
            if (collectionId != PlaylistRepository.WATCH_LATER_ID && account.has(collectionId)) {
                account.addAll(videos.map { it.id }, collectionId)
                return
            }
            if (collectionId in _filledIds.value) return
            if (collectionId == PlaylistRepository.WATCH_LATER_ID) {
                val ids = videos.map { it.id }
                // The account's lists may still be loading; the last one saved goes on top, so the first goes last.
                if (account.has(AccountSaveChoices.WATCH_LATER_ID)) {
                    account.addAll(ids, AccountSaveChoices.WATCH_LATER_ID)
                } else {
                    accountWatchLater.set(ids.asReversed(), saved = true)
                }
            }
            _filledIds.update { it + collectionId }
            viewModelScope.launch {
                runCatching {
                    if (collectionId == PlaylistRepository.WATCH_LATER_ID) {
                        repository.addVideosToWatchLater(videos)
                    } else {
                        repository.addVideosToPlaylist(collectionId, videos)
                    }
                }.onFailure { _filledIds.update { it - collectionId } }
            }
        }

        fun createAndAddAll(
            videos: List<Video>,
            name: String,
            description: String,
        ) {
            viewModelScope.launch {
                if (account.create(name, description, videos.map { it.id })) return@launch
                val playlistId = System.currentTimeMillis().toString()
                repository.createPlaylist(playlistId, name, description, true)
                repository.addVideosToPlaylist(playlistId, videos)
                _filledIds.update { it + playlistId }
            }
        }

        fun createAndAdd(
            video: Video,
            name: String,
            description: String,
        ) {
            viewModelScope.launch {
                if (account.create(name, description, listOf(video.id))) return@launch
                val playlistId = System.currentTimeMillis().toString()
                repository.createPlaylist(playlistId, name, description, true)
                repository.addVideoToPlaylist(playlistId, video)
                _savedIds.update { it + playlistId }
            }
        }
    }
