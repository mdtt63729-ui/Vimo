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

/**
 * A lasting "not this" (#907): a card is held back while its title is about what a title turned
 * down with Not interested was about, unless the viewer played something that is nearer to it.
 * That keeps both halves of "this show, not the product that shares its name": the word alone
 * cannot tell the two apart, what the whole titles are about can.
 *
 * On the owner's marked search cards the held cards were unwanted 93 to 99 times in 100 across
 * different searches; among the results of the turned-down card's own search it tells nothing,
 * and that search is rested by Home anyway.
 */
internal class NeuroTurnedDown(
    private val turnedDown: List<FloatArray>,
    private val played: List<FloatArray>,
) {
    val isEmpty: Boolean get() = turnedDown.isEmpty()

    fun holds(vector: FloatArray): Boolean {
        val down = turnedDown.maxOfOrNull { NeuroTitleVectors.cosine(vector, it) } ?: return false
        if (down < NEAR) return false
        val play = played.maxOfOrNull { NeuroTitleVectors.cosine(vector, it) } ?: return true
        return down >= play + CLEARLY
    }

    companion object {
        val NONE = NeuroTurnedDown(emptyList(), emptyList())

        /** How long one Not interested is held against cards like it. */
        const val LASTS_MS = 90L * 86_400_000L

        /** From here up two titles are about the same thing; from 0.5 to 0.8 the marks moved little. */
        const val NEAR = 0.6

        /** How much nearer to the turned-down title than to any played one; without it half the held cards were wanted. */
        const val CLEARLY = 0.05
    }
}
