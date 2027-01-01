package aos.vimo.data.music.moved

import android.util.Log
import aos.vimo.VimoApplication
import aos.vimo.innertube.YouTube
import aos.vimo.innertube.models.SongItem
import aos.vimo.innertube.models.response.PlayerResponse
import aos.vimo.player.error.PlayerDiagnostics
import aos.vimo.player.stream.MovedCandidate
import java.util.concurrent.ConcurrentHashMap

/**
 * Songs YouTube Music re-released under a new id (#2306). youtube.com only says the old id is
 * unavailable; YouTube Music's link lookup names the new one. The queue item, likes, history and
 * stats all keep the old id: the target depends on the region and can move again, and rewriting
 * synced records would remove the song on linked devices where the old id still plays.
 */
internal object MovedSongs {
    private const val TAG = "MovedSongs"

    private val asked: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val aliases by lazy { MovedSongAliases(VimoApplication.appContext) }

    /** The new id saved for [oldId] within the last [MovedSongAlias.MAX_AGE_MS]. */
    suspend fun knownTarget(
        oldId: String,
        nowMs: Long = System.currentTimeMillis(),
    ): String? =
        runCatching { aliases.get(oldId) }
            .getOrNull()
            ?.takeIf { it.isFresh(nowMs) }
            ?.newId

    suspend fun forget(oldId: String) {
        runCatching { aliases.remove(oldId) }
    }

    /** Asks YouTube Music once per process where [oldId] went, and keeps the answer only if it is the same song. */
    suspend fun find(
        oldId: String,
        candidate: MovedCandidate,
    ): String? {
        if (!asked.add(oldId)) return null
        val newId = MovedSongMatch.movedTo(oldId, YouTube.musicVideoIdBehind(oldId).getOrNull())
        if (newId == null) {
            log("no new id for $oldId")
            return null
        }
        val song = YouTube.queue(listOf(newId)).getOrNull()?.firstOrNull { it.id == newId }
        val same = song != null && MovedSongMatch.isSameSong(candidate.details.facts(), song.facts())
        log("$oldId moved to $newId, same song: $same")
        if (!same) return null
        runCatching { aliases.put(oldId, MovedSongAlias(newId, System.currentTimeMillis())) }
        return newId
    }

    private fun log(message: String) {
        Log.i(TAG, message)
        PlayerDiagnostics.logInfo(TAG, message)
    }

    private fun PlayerResponse.VideoDetails.facts(): SongFacts =
        SongFacts(title.orEmpty(), listOfNotNull(author), lengthSeconds.toIntOrNull() ?: 0)

    private fun SongItem.facts(): SongFacts = SongFacts(title, artists.map { it.name }, duration ?: 0)
}
