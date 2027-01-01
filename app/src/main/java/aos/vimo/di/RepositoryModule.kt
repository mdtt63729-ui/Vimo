package aos.vimo.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import aos.vimo.data.local.PlayerPreferences
import aos.vimo.data.repository.YouTubeRepository
import aos.vimo.platform.memory.DeviceTier
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides
    @Singleton
    fun provideYouTubeRepository(
        playerPreferences: PlayerPreferences,
        deviceTier: DeviceTier,
    ): YouTubeRepository = YouTubeRepository.getInstance(playerPreferences).also { it.limitWatchCache(deviceTier.watchCacheEntries) }

    @Provides
    @Singleton
    fun provideSubscriptionRepository(
        @ApplicationContext context: Context,
    ): aos.vimo.data.local.SubscriptionRepository =
        aos.vimo.data.local.SubscriptionRepository
            .getInstance(context)

    @Provides
    @Singleton
    fun provideLikedVideosRepository(
        @ApplicationContext context: Context,
    ): aos.vimo.data.local.LikedVideosRepository =
        aos.vimo.data.local.LikedVideosRepository
            .getInstance(context)

    @Provides
    @Singleton
    fun provideViewHistory(
        @ApplicationContext context: Context,
    ): aos.vimo.data.local.ViewHistory =
        aos.vimo.data.local.ViewHistory
            .getInstance(context)

    @Provides
    @Singleton
    fun provideHomeFeedCacheRepository(
        @ApplicationContext context: Context,
    ): aos.vimo.data.local.HomeFeedCacheRepository =
        aos.vimo.data.local
            .HomeFeedCacheRepository(context)

    @Provides
    @Singleton
    fun provideMusicPlaylistRepository(
        @ApplicationContext context: Context,
    ): aos.vimo.data.music.PlaylistRepository =
        aos.vimo.data.music
            .PlaylistRepository(context)

    // VideoDownloadManager is now @Singleton @Inject — Hilt provides it automatically
    @Provides
    @Singleton
    fun providePlayerPreferences(
        @ApplicationContext context: Context,
    ): aos.vimo.data.local.PlayerPreferences =
        aos.vimo.data.local
            .PlayerPreferences(context)

    /** Transitional: the music player manager still reaches the queue store through getInstance, so this hands injected consumers the same instance. */
    @Provides
    @Singleton
    fun provideQueuePersistence(
        @ApplicationContext context: Context,
    ): aos.vimo.data.local.QueuePersistence =
        aos.vimo.data.local.QueuePersistence
            .getInstance(context)

    /**
     * Transitional: [aos.vimo.data.local.BackupRepository] still builds its own
     * collaborators, so it is provided here rather than injected through its constructor. One
     * instance serves the whole app.
     */
    @Provides
    @Singleton
    fun provideBackupRepository(
        @ApplicationContext context: Context,
    ): aos.vimo.data.local.BackupRepository =
        aos.vimo.data.local
            .BackupRepository(context)
}
