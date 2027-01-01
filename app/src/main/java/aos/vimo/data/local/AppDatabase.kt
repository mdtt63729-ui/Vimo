package aos.vimo.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room.databaseBuilder
import androidx.room.RoomDatabase
import aos.vimo.data.local.dao.CacheDao
import aos.vimo.data.local.dao.DownloadCollectionDao
import aos.vimo.data.local.dao.DownloadDao
import aos.vimo.data.local.dao.HomeFeedCacheDao
import aos.vimo.data.local.dao.MusicGraphDao
import aos.vimo.data.local.dao.NoteDao
import aos.vimo.data.local.dao.NotificationDao
import aos.vimo.data.local.dao.PlaylistDao
import aos.vimo.data.local.dao.RecognitionHistoryDao
import aos.vimo.data.local.dao.SavedCommentDao
import aos.vimo.data.local.dao.SubscriptionGroupDao
import aos.vimo.data.local.dao.SyncLogDao
import aos.vimo.data.local.dao.SyncPeerDao
import aos.vimo.data.local.dao.VideoDao
import aos.vimo.data.local.dao.WatchHistoryDao
import aos.vimo.data.local.entity.DownloadCollectionEntity
import aos.vimo.data.local.entity.DownloadCollectionItemEntity
import aos.vimo.data.local.entity.DownloadEntity
import aos.vimo.data.local.entity.DownloadItemEntity
import aos.vimo.data.local.entity.HomeFeedCacheEntity
import aos.vimo.data.local.entity.MusicGraphAlbumEntity
import aos.vimo.data.local.entity.MusicGraphArtistEntity
import aos.vimo.data.local.entity.MusicGraphEdgeEntity
import aos.vimo.data.local.entity.MusicGraphPlaylistEntity
import aos.vimo.data.local.entity.MusicGraphTrackEntity
import aos.vimo.data.local.entity.MusicHomeCacheEntity
import aos.vimo.data.local.entity.MusicHomeChipEntity
import aos.vimo.data.local.entity.NoteEntity
import aos.vimo.data.local.entity.NotificationEntity
import aos.vimo.data.local.entity.PlaylistEntity
import aos.vimo.data.local.entity.PlaylistVideoCrossRef
import aos.vimo.data.local.entity.RecognitionHistoryEntity
import aos.vimo.data.local.entity.SavedCommentEntity
import aos.vimo.data.local.entity.SubscriptionFeedEntity
import aos.vimo.data.local.entity.SubscriptionGroupEntity
import aos.vimo.data.local.entity.SyncLogEntity
import aos.vimo.data.local.entity.SyncPeerEntity
import aos.vimo.data.local.entity.VideoEntity
import aos.vimo.data.local.entity.WatchHistoryEntity
import aos.vimo.data.local.migrations.MIGRATIONS
import aos.vimo.data.local.migrations.Migration24To25
import aos.vimo.data.profile.ProfileFiles

@Database(
    entities = [
        VideoEntity::class,
        PlaylistEntity::class,
        PlaylistVideoCrossRef::class,
        NotificationEntity::class,
        SubscriptionFeedEntity::class,
        MusicHomeCacheEntity::class,
        MusicHomeChipEntity::class,
        DownloadEntity::class,
        DownloadItemEntity::class,
        WatchHistoryEntity::class,
        HomeFeedCacheEntity::class,
        SubscriptionGroupEntity::class,
        RecognitionHistoryEntity::class,
        SyncLogEntity::class,
        SyncPeerEntity::class,
        MusicGraphTrackEntity::class,
        MusicGraphArtistEntity::class,
        MusicGraphAlbumEntity::class,
        MusicGraphPlaylistEntity::class,
        MusicGraphEdgeEntity::class,
        NoteEntity::class,
        DownloadCollectionEntity::class,
        DownloadCollectionItemEntity::class,
        SavedCommentEntity::class,
    ],
    autoMigrations = [
        AutoMigration(from = 24, to = 25, spec = Migration24To25::class),
        AutoMigration(from = 25, to = 26),
        AutoMigration(from = 26, to = 27),
        AutoMigration(from = 27, to = 28),
        AutoMigration(from = 28, to = 29),
        AutoMigration(from = 29, to = 30),
        AutoMigration(from = 30, to = 31),
        AutoMigration(from = 31, to = 32),
        AutoMigration(from = 32, to = 33),
        AutoMigration(from = 33, to = 34),
        AutoMigration(from = 34, to = 35),
        AutoMigration(from = 35, to = 36),
    ],
    version = 36,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao

    abstract fun playlistDao(): PlaylistDao

    abstract fun notificationDao(): NotificationDao

    abstract fun noteDao(): NoteDao

    abstract fun savedCommentDao(): SavedCommentDao

    abstract fun cacheDao(): CacheDao

    abstract fun downloadDao(): DownloadDao

    abstract fun downloadCollectionDao(): DownloadCollectionDao

    abstract fun watchHistoryDao(): WatchHistoryDao

    abstract fun homeFeedCacheDao(): HomeFeedCacheDao

    abstract fun subscriptionGroupDao(): SubscriptionGroupDao

    abstract fun recognitionHistoryDao(): RecognitionHistoryDao

    abstract fun syncLogDao(): SyncLogDao

    abstract fun syncPeerDao(): SyncPeerDao

    abstract fun musicGraphDao(): MusicGraphDao

    companion object {
        const val DEFAULT_NAME = "vimo_database"

        @Volatile
        private var deviceDatabase: AppDatabase? = null

        @Volatile
        private var profileDatabase: AppDatabase? = null

        /** Default's file, which also holds the download tables every profile shares. */
        fun device(context: Context): AppDatabase =
            deviceDatabase ?: synchronized(this) {
                deviceDatabase ?: open(context.applicationContext, DEFAULT_NAME).also { deviceDatabase = it }
            }

        /** The running profile's own file. With Default running it is [device]: Room must never open one file twice. */
        fun profile(context: Context): AppDatabase =
            profileDatabase ?: synchronized(this) {
                profileDatabase ?: ProfileFiles
                    .database(context, DEFAULT_NAME)
                    .let { name -> if (name == DEFAULT_NAME) device(context) else open(context.applicationContext, name) }
                    .also { profileDatabase = it }
            }

        internal fun open(
            context: Context,
            name: String,
        ): AppDatabase =
            databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(*MIGRATIONS)
                .fallbackToDestructiveMigration(false)
                .build()
    }
}
