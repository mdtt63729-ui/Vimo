/*
 * Copyright (C) 2025-2026 Vimo | mdtt63729-ui
 *
 * This file is part of Vimo (https://github.com/mdtt63729-ui/Vimo).
 */

package aos.vimo.ui.screens.home

import java.util.concurrent.ConcurrentHashMap

/**
 * Not interested on a card a search brought rests that search (#2735): no deeper page of it is
 * fetched and the engine skips it for its stale window. Undo brings it back.
 */
internal class HomeRestedSearches(
    private val forgetPages: suspend (query: String) -> Unit,
    private val setStale: suspend (query: String, stale: Boolean) -> Unit,
) {
    private val rested = ConcurrentHashMap<String, String>()

    suspend fun onTurnedDown(
        videoId: String,
        origin: HomeCardOrigin?,
    ) {
        val query = origin?.takeIf { it.kind == HomeCardOrigin.Kind.SEARCH }?.detail ?: return
        rested[videoId] = query
        forgetPages(query)
        setStale(query, true)
    }

    suspend fun onRestored(videoId: String) {
        val query = rested.remove(videoId) ?: return
        setStale(query, false)
    }
}
