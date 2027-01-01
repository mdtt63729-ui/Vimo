package aos.vimo.platform.memory

import android.os.Debug
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import dagger.Lazy
import aos.vimo.data.local.WatchProgressStore
import aos.vimo.data.music.MusicCache
import aos.vimo.data.repository.YouTubeRepository
import aos.vimo.di.ApplicationScope
import aos.vimo.innertube.YouTube
import aos.vimo.player.factory.LoadControlFactory
import aos.vimo.player.factory.PlayerBuffers
import aos.vimo.player.sabr.integration.SabrSegmentBuffer
import aos.vimo.utils.VimoCrashHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * While Vimo is on screen, checks the Java heap every 30 s, or every 5 s while it is over 60 % full,
 * and then adds a crash breadcrumb naming what holds memory and what the collector did since the last
 * check. An OutOfMemoryError report also gets both at the moment of the crash, so it shows what grew
 * (#2204, #2542, #2580).
 */
@Singleton
class HeapSampler
    @Inject
    constructor(
        private val gauges: MemoryGauges,
        private val youTubeRepository: Lazy<YouTubeRepository>,
        private val watchProgressStore: Lazy<WatchProgressStore>,
        private val imageLoader: Lazy<ImageLoader>,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private class GcSample(
            val stats: GcStats,
            val atMs: Long,
        )

        @Volatile
        private var lastGc: GcSample? = null

        fun install() {
            VimoCrashHandler.holdingsReader = { HeapPressure.describeHoldings(holdings(), gcSince(lastGc, readGc())) }
            scope.launch(Dispatchers.Main.immediate) {
                ProcessLifecycleOwner.get().lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    // A fresh baseline, so no window spans the time Vimo spent in the background.
                    lastGc = readGc()
                    var high = false
                    while (true) {
                        delay(HeapPressure.nextSampleDelayMs(high))
                        high = sample()
                    }
                }
            }
        }

        private fun sample(): Boolean {
            val gc = readGc()
            val previous = lastGc
            lastGc = gc
            val runtime = Runtime.getRuntime()
            val used = runtime.totalMemory() - runtime.freeMemory()
            val max = runtime.maxMemory()
            if (!HeapPressure.isHigh(used, max)) return false
            VimoCrashHandler.recordPhase("heap", HeapPressure.describe(used, max, holdings(), gcSince(previous, gc)))
            return true
        }

        private fun readGc() = GcSample(GcStats.parse(Debug::getRuntimeStat), SystemClock.elapsedRealtime())

        private fun gcSince(
            previous: GcSample?,
            now: GcSample,
        ): String? = now.stats.describeSince(previous?.stats, now.atMs - (previous?.atMs ?: 0L))

        @OptIn(UnstableApi::class)
        private fun holdings(): Map<String, Int> {
            val music = MusicCache.getCacheStats()
            return gauges.snapshot() +
                mapOf(
                    "watch" to youTubeRepository.get().watchCacheEntries(),
                    "bufferMb" to (PlayerBuffers.heldBytes() / BYTES_PER_MB).toInt(),
                    "sabrKb" to (SabrSegmentBuffer.queuedBytes() / BYTES_PER_KB).toInt(),
                    "progressRows" to watchProgressStore.get().heldRows,
                    "musicLists" to music.trendingCount + music.genreCount + music.searchCount + music.relatedCount,
                    "innertube" to YouTube.responsesInFlight,
                    "channelKb" to (YouTube.channelBrowseChars / BYTES_PER_KB).toInt(),
                    "coilMb" to ((imageLoader.get().memoryCache?.size ?: 0L) / BYTES_PER_MB).toInt(),
                    "bufferTargetMb" to LoadControlFactory.videoTargetBufferBytes / BYTES_PER_MB,
                )
        }

        private companion object {
            const val BYTES_PER_MB = 1024 * 1024
            const val BYTES_PER_KB = 1024
        }
    }
