package aos.vimo.data.local

import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What Deep Vimo and paused watch history allow to be recorded. Writers ask here instead of reading
 * the preferences themselves, so every one of them follows the same rules.
 */
@Singleton
class PrivacyGate internal constructor(
    private val deepVimoActive: suspend () -> Boolean,
    private val watchHistoryPaused: suspend () -> Boolean,
    private val scrobbleDuringDeepVimo: suspend () -> Boolean,
) {
    @Inject
    constructor(preferences: PlayerPreferences) : this(
        deepVimoActive = preferences::isDeepVimoCurrentlyActive,
        watchHistoryPaused = { preferences.watchHistoryPaused.first() },
        scrobbleDuringDeepVimo = { preferences.deepVimoScrobble.first() },
    )

    /** Deep Vimo is on and its timer has not run out. */
    suspend fun isDeepVimoActive(): Boolean = deepVimoActive()

    suspend fun isWatchHistoryPaused(): Boolean = watchHistoryPaused()

    /** Listens go to scrobbling services unless Deep Vimo is on and the user kept them private. */
    suspend fun allowsScrobbling(): Boolean = !deepVimoActive() || scrobbleDuringDeepVimo()

    /**
     * Songs go into the recently played list that music recommendations read only while Deep Vimo is
     * off and watch history runs. "Save to watch history" in Deep Vimo keeps history without teaching
     * recommendations, so it does not open this list.
     */
    suspend fun allowsListeningHistory(): Boolean = !deepVimoActive() && !watchHistoryPaused()

    /** Searches stay out of history during Deep Vimo, whatever the watch history switch says. */
    suspend fun allowsSearchHistory(): Boolean = !deepVimoActive()
}
