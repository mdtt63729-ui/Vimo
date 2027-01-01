package aos.vimo.di

import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import aos.vimo.data.account.AccountActions
import aos.vimo.data.account.AccountAudio
import aos.vimo.data.account.AccountFeeds
import aos.vimo.data.account.AccountIdentity
import aos.vimo.data.account.AccountInbox
import aos.vimo.data.account.AccountLibrary
import aos.vimo.data.account.AccountPlaylists
import aos.vimo.data.account.AccountSync
import aos.vimo.data.account.AccountWatch
import aos.vimo.innertube.RequestSigner
import aos.vimo.ui.components.profiles.AccountPrompts
import aos.vimo.ui.components.profiles.ProfileSheetEntry
import aos.vimo.ui.components.shared.CommentAccount
import aos.vimo.ui.components.videoplayer.sheet.LiveChatAccount

/** Hooks a build with sign-in fills. Every other build binds none of them, and each caller treats that as absent. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AccountSeamsModule {
    @BindsOptionalOf
    abstract fun requestSigner(): RequestSigner

    @BindsOptionalOf
    abstract fun profileSheetEntry(): ProfileSheetEntry

    @BindsOptionalOf
    abstract fun accountFeeds(): AccountFeeds

    @BindsOptionalOf
    abstract fun accountActions(): AccountActions

    @BindsOptionalOf
    abstract fun accountLibrary(): AccountLibrary

    @BindsOptionalOf
    abstract fun accountAudio(): AccountAudio

    @BindsOptionalOf
    abstract fun accountInbox(): AccountInbox

    @BindsOptionalOf
    abstract fun accountPlaylists(): AccountPlaylists

    @BindsOptionalOf
    abstract fun commentAccount(): CommentAccount

    @BindsOptionalOf
    abstract fun liveChatAccount(): LiveChatAccount

    @BindsOptionalOf
    abstract fun accountIdentity(): AccountIdentity

    @BindsOptionalOf
    abstract fun accountSync(): AccountSync

    @BindsOptionalOf
    abstract fun accountPrompts(): AccountPrompts

    @BindsOptionalOf
    abstract fun accountWatch(): AccountWatch
}
