package aos.vimo.ui.screens.shorts

import android.util.Log
import aos.vimo.data.account.AccountActions
import aos.vimo.data.account.WatchKind
import aos.vimo.data.model.ShortVideo
import aos.vimo.data.model.Video
import aos.vimo.data.model.toVideo
import aos.vimo.data.recommendation.VimoNeuroEngine
import aos.vimo.data.recommendation.InteractionType
import aos.vimo.data.shorts.ShortWatchClassifier
import aos.vimo.data.shorts.ShortsWatchHistory
import aos.vimo.data.stats.VideoStatsRecorder
import aos.vimo.data.stats.ViewEvent
import aos.vimo.data.stats.ViewFormat
import aos.vimo.utils.PerformanceDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What a reel leaves behind once watched or swiped away: history, the recap's view, and the engine's signal. */
internal class ShortsWatchSignals(
    private val scope: CoroutineScope,
    private val watchHistory: ShortsWatchHistory,
    private val videoStats: VideoStatsRecorder,
    private val accountActions: AccountActions? = null,
) {
    fun recordProgress(
        short: ShortVideo,
        positionMs: Long,
        durationMs: Long,
    ) {
        scope.launch(PerformanceDispatcher.diskIO) {
            val safeDuration =
                when {
                    durationMs > 0L -> durationMs
                    short.durationMs >= 1_000L -> short.durationMs
                    else -> DEFAULT_REEL_DURATION_MS
                }
            watchHistory.save(short, positionMs.coerceAtLeast(1_000L).coerceAtMost(safeDuration), safeDuration)
        }
    }

    /**
     * Terminal signal for a short the user swiped away from before the watch threshold fired.
     * Early abandonment emits SKIPPED — the engine's main source of negative watch evidence.
     */
    fun recordAbandoned(
        short: ShortVideo,
        positionMs: Long,
        durationMs: Long,
    ) {
        accountActions?.onWatchProgress(short.id, positionMs, durationMs, WatchKind.SHORT)
        scope.launch(PerformanceDispatcher.diskIO) {
            val video = short.toVideo()
            val signal = ShortWatchClassifier.classifyAbandon(positionMs, durationMs, video.duration)
            recordView(
                video,
                positionMs,
                counted =
                    signal?.interaction != InteractionType.SKIPPED && positionMs >= ShortWatchClassifier.MIN_SHORT_WATCH_MS,
            )
            signal ?: return@launch
            runCatching {
                VimoNeuroEngine.onVideoInteraction(video.copy(isShort = true), signal.interaction, percentWatched = signal.percent)
                VimoNeuroEngine.recordSeenShorts(listOf(video.id))
            }.onFailure { e -> Log.w(TAG, "Failed to record abandoned short in VimoNeuro", e) }
        }
    }

    fun recordWatched(
        short: ShortVideo,
        positionMs: Long,
        durationMs: Long,
    ) {
        accountActions?.onWatchProgress(short.id, positionMs, durationMs, WatchKind.SHORT)
        scope.launch(PerformanceDispatcher.diskIO) {
            val video = short.toVideo()
            val signal = ShortWatchClassifier.classify(positionMs, durationMs, video.duration)
            recordView(video, signal.position, counted = signal.interaction == InteractionType.WATCHED)
            watchHistory.save(short, signal.position, signal.safeDuration)

            runCatching {
                VimoNeuroEngine.onVideoInteraction(video.copy(isShort = true), signal.interaction, percentWatched = signal.percent)
                VimoNeuroEngine.recordSeenShorts(listOf(video.id))
            }.onFailure { e -> Log.w(TAG, "Failed to record watched short in VimoNeuro", e) }
        }
    }

    private fun recordView(
        video: Video,
        watchedMs: Long,
        counted: Boolean,
    ) = videoStats.onView(
        ViewEvent(
            videoId = video.id,
            title = video.title,
            channelId = video.channelId,
            channelName = video.channelName,
            format = ViewFormat.SHORT,
            watchedMs = watchedMs,
            counted = counted,
            skipped = !counted,
            channelAvatarUrl = video.channelThumbnailUrl,
        ),
        video.copy(isShort = true),
    )

    private companion object {
        const val TAG = "ShortsViewModel"
        const val DEFAULT_REEL_DURATION_MS = 60_000L
    }
}
