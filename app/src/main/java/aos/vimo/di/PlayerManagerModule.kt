package aos.vimo.di

import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import aos.vimo.data.account.AccountWatch
import aos.vimo.data.account.resumePosition
import aos.vimo.data.local.SubscriptionRepository
import aos.vimo.data.local.ViewHistory
import aos.vimo.data.localmedia.LocalMediaIds
import aos.vimo.data.localmedia.LocalSubtitles
import aos.vimo.data.recommendation.VimoNeuroEngine
import aos.vimo.data.video.OfflineSubtitleStore
import aos.vimo.data.video.VideoDownloadManager
import aos.vimo.player.EnhancedPlayerManager
import aos.vimo.player.LocalCaptionSource
import aos.vimo.player.LocalCaptions
import aos.vimo.player.LocalCopySource
import aos.vimo.player.PlaybackResumePolicy
import aos.vimo.player.ResumePositionSource
import aos.vimo.player.VideoResumeTracker
import aos.vimo.player.WatchedSuggestions
import aos.vimo.player.WatchedSuggestionsSource
import aos.vimo.player.dlna.StreamProxyServer
import aos.vimo.player.followedChannelsExclusions
import aos.vimo.player.shorts.ShortsPlayerPool
import aos.vimo.utils.PerformanceDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import java.util.Optional
import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class NetworkIoDispatcher

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/**
 * Transitional providers around the player-path singletons so consumers can inject them instead of
 * reaching for the static accessors. Every provider delegates to the existing singleton, so object
 * identity and first-creation timing are unchanged (see CLAUDE.md, DI rule 10).
 */
@Module
@InstallIn(SingletonComponent::class)
object PlayerManagerModule {
    @Provides
    fun provideEnhancedPlayerManager(
        videoDownloadManager: VideoDownloadManager,
        neuroEngine: Lazy<VimoNeuroEngine>,
        subscriptionRepository: Lazy<SubscriptionRepository>,
        localSubtitles: Lazy<LocalSubtitles>,
        offlineSubtitleStore: Lazy<OfflineSubtitleStore>,
        watchedSuggestions: Lazy<WatchedSuggestions>,
        viewHistory: Lazy<ViewHistory>,
        videoResume: VideoResumeTracker,
        accountWatch: Optional<Lazy<AccountWatch>>,
    ): EnhancedPlayerManager =
        EnhancedPlayerManager.getInstance().also {
            it.localCopySource =
                LocalCopySource { videoId ->
                    LocalMediaIds.videoUri(videoId)?.toString() ?: videoDownloadManager.localCopyPath(videoId)
                }
            it.localCaptionSource =
                LocalCaptionSource { videoId, path ->
                    val subtitles = localSubtitles.get()
                    val own =
                        if (LocalMediaIds.isLocal(videoId)) subtitles.beside(path) else offlineSubtitleStore.get().load(videoId)
                    LocalCaptions(own + subtitles.picked(videoId), subtitles.offsetMs(videoId))
                }
            it.feedExclusionsSource =
                followedChannelsExclusions(
                    exclusions = { neuroEngine.get().feedExclusions() },
                    subscribed = { subscriptionRepository.get().getAllSubscriptionIds() },
                )
            it.watchedSuggestionsSource = WatchedSuggestionsSource { videos -> watchedSuggestions.get().watchedAmong(videos) }
            it.videoPlaceListener = videoResume
            it.resumePositionSource =
                ResumePositionSource { videoId ->
                    val history = viewHistory.get()
                    PlaybackResumePolicy.resolveStartPosition(
                        savedPosition =
                            accountWatch.orElse(null)?.let { history.resumePosition(videoId, it.get()) }
                                ?: history.getSavedPosition(videoId),
                        durationMs = history.getSavedDuration(videoId),
                        resumeAllowed = true,
                    )
                }
        }

    @Provides
    fun provideShortsPlayerPool(): ShortsPlayerPool = ShortsPlayerPool.getInstance()

    /** Transitional: the cast proxy is still a legacy singleton, shared with DLNA casting. */
    @Provides
    fun provideStreamProxyServer(): StreamProxyServer = StreamProxyServer.getInstance()

    @Provides
    @NetworkIoDispatcher
    fun provideNetworkIoDispatcher(): CoroutineDispatcher = PerformanceDispatcher.networkIO

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = PerformanceDispatcher.diskIO
}
