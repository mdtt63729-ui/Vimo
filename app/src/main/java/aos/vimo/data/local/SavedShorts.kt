package aos.vimo.data.local

import aos.vimo.data.account.AccountLibrary
import aos.vimo.data.account.AccountList
import aos.vimo.data.account.AccountListRead
import aos.vimo.data.account.mixedWithAccount
import aos.vimo.data.local.entity.PlaylistVideoCrossRef
import aos.vimo.data.model.Video
import aos.vimo.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Saved Shorts as every screen shows them: Vimo's own, then the signed-in account's others. A Short taken out leaves
 * both. One saved here stays in Vimo: YouTube lets only its own Android app save a Short, and gives the web no way to.
 */
@Singleton
class SavedShorts
    @Inject
    constructor(
        private val playlists: PlaylistRepository,
        accountLibrary: Optional<AccountLibrary>,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private val library = accountLibrary.orElse(null)

        val videos: Flow<List<Video>> =
            combine(playlists.getSavedShortsFlow(), library?.read(AccountList.SAVED_SHORTS) ?: flowOf(AccountListRead())) { own, account ->
                own.mixedWithAccount(account)
            }

        fun loadMore() = library?.loadMore(AccountList.SAVED_SHORTS)

        /** Saves [video] unless it is saved already, and then takes it out; returns whether it is saved afterwards. */
        suspend fun toggle(video: Video): Boolean {
            if (videos.first().any { it.id == video.id }) {
                remove(video.id)
                return false
            }
            playlists.addToSavedShorts(video)
            return true
        }

        /** Takes [videoId] out; returns what left Vimo's own list, for an Undo, or null when nothing was saved to take out. */
        suspend fun remove(videoId: String): List<PlaylistVideoCrossRef>? {
            val removed = playlists.takeVideosFromPlaylist(PlaylistRepository.SAVED_SHORTS_ID, setOf(videoId))
            library?.let { scope.launch { it.remove(AccountList.SAVED_SHORTS, setOf(videoId)) } }
            return removed.takeIf { it.isNotEmpty() || library != null }
        }
    }
