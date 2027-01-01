package aos.vimo.auth.di

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import aos.vimo.auth.account.AuthRequestSigner
import aos.vimo.auth.account.YouTubeAccountIdentity
import aos.vimo.auth.comments.YouTubeCommentAccount
import aos.vimo.auth.feed.YouTubeAccountFeeds
import aos.vimo.auth.history.WatchProgressSync
import aos.vimo.auth.inbox.YouTubeInbox
import aos.vimo.auth.library.YouTubeLibrary
import aos.vimo.auth.livechat.YouTubeLiveChatAccount
import aos.vimo.auth.playback.PremiumAudio
import aos.vimo.auth.playlists.YouTubePlaylistEditor
import aos.vimo.auth.session.SessionManager
import aos.vimo.auth.store.KeystoreSessionStore
import aos.vimo.auth.sync.YouTubeAccountActions
import aos.vimo.auth.sync.YouTubeAccountSync
import aos.vimo.auth.ui.YouTubeAccountPrompts
import aos.vimo.auth.ui.YouTubeProfileEntry
import aos.vimo.data.account.AccountActions
import aos.vimo.data.account.AccountAudio
import aos.vimo.data.account.AccountFeeds
import aos.vimo.data.account.AccountIdentity
import aos.vimo.data.account.AccountInbox
import aos.vimo.data.account.AccountLibrary
import aos.vimo.data.account.AccountPlaylists
import aos.vimo.data.account.AccountSync
import aos.vimo.data.account.AccountWatch
import aos.vimo.data.profile.ActiveProfile
import aos.vimo.data.profile.ProfileFiles
import aos.vimo.innertube.RequestSigner
import aos.vimo.ui.components.profiles.AccountPrompts
import aos.vimo.ui.components.profiles.ProfileSheetEntry
import aos.vimo.ui.components.shared.CommentAccount
import aos.vimo.ui.components.videoplayer.sheet.LiveChatAccount
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds
    abstract fun requestSigner(signer: AuthRequestSigner): RequestSigner

    @Binds
    abstract fun profileSheetEntry(entry: YouTubeProfileEntry): ProfileSheetEntry

    @Binds
    abstract fun accountFeeds(feeds: YouTubeAccountFeeds): AccountFeeds

    @Binds
    abstract fun accountActions(actions: YouTubeAccountActions): AccountActions

    @Binds
    abstract fun accountLibrary(library: YouTubeLibrary): AccountLibrary

    @Binds
    abstract fun accountAudio(audio: PremiumAudio): AccountAudio

    @Binds
    abstract fun accountInbox(inbox: YouTubeInbox): AccountInbox

    @Binds
    abstract fun accountPlaylists(editor: YouTubePlaylistEditor): AccountPlaylists

    @Binds
    abstract fun commentAccount(account: YouTubeCommentAccount): CommentAccount

    @Binds
    abstract fun liveChatAccount(account: YouTubeLiveChatAccount): LiveChatAccount

    companion object {
        /** One session per Vimo profile, in that profile's never-backed-up folder, under a key only it uses. */
        @Provides
        @Singleton
        fun sessionManager(
            @ApplicationContext context: Context,
        ): SessionManager {
            val profile = ActiveProfile.get(context).id
            val store = KeystoreSessionStore(File(ProfileFiles.noBackupRoot(context), "youtube_session.bin"), "flow_yt_session_v1_$profile")
            return SessionManager(store, epochSeconds = { System.currentTimeMillis() / 1000 })
        }
    }

    @Binds
    abstract fun accountIdentity(identity: YouTubeAccountIdentity): AccountIdentity

    @Binds
    abstract fun accountSync(sync: YouTubeAccountSync): AccountSync

    @Binds
    abstract fun accountPrompts(prompts: YouTubeAccountPrompts): AccountPrompts

    @Binds
    abstract fun accountWatch(progress: WatchProgressSync): AccountWatch
}
