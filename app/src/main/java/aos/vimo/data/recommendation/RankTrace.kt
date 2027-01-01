/*
 * Copyright (C) 2025-2026 Vimo | mdtt63729-ui
 *
 * This file is part of Vimo (https://github.com/mdtt63729-ui/Vimo).
 *
 * This recommendation algorithm (VimoNeuroEngine) is the intellectual property
 * of the Vimo project. Any use of this code in other projects must
 * explicitly credit "Vimo Android Client" and link back to the original repository.
 */

package aos.vimo.data.recommendation

import java.util.concurrent.ConcurrentHashMap

/** The step of [NeuroScoring.applySmartDiversity] that placed a video. */
enum class DiversityPhase { STRICT, EXPLORATION, DEFERRED, RELAXED }

/**
 * Why each candidate of the rank passes of one Home load made it into the result, so a Home
 * snapshot can tell a video the viewer's taste chose from one that only filled a short lane. Lanes
 * rank concurrently while the snapshot reads, hence the concurrent collections.
 */
class RankTrace {
    val unrelated: MutableSet<String> = ConcurrentHashMap.newKeySet()
    val phases: MutableMap<String, DiversityPhase> = ConcurrentHashMap()

    /** Admitted although it shares nothing but common words with the viewer, by a rank pass without the lane floor. */
    fun isPadding(videoId: String): Boolean = videoId in unrelated
}
