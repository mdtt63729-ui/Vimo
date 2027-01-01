/*
 * Copyright (C) 2025-2026 Vimo | mdtt63729-ui
 *
 * This file is part of Vimo (https://github.com/mdtt63729-ui/Vimo).
 */

package aos.vimo.data.engagement

/** Below this share of a video, a view is not one the engine counts as watched. */
private const val LEARNED_FROM = 0.20f

/**
 * The share of a video Mark as watched teaches the engine (#2563): what history says was played, or
 * null when that is too little to be a watch. It used to teach a full watch every time, so marking
 * a video watched to get rid of it asked for more like it.
 */
internal fun playedFraction(
    positionMs: Long?,
    durationMs: Long?,
): Float? {
    if (positionMs == null || durationMs == null || durationMs <= 0L) return null
    val played = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    return played.takeIf { it >= LEARNED_FROM }
}
