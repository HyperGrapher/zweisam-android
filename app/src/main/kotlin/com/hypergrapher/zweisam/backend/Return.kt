package com.hypergrapher.zweisam.backend

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

/** After this long away, the connection may be dead without knowing it. */
const val AWAY_MS = 60_000L

/** Runs [back] whenever somebody looks at the app again after more than [AWAY_MS]. */
suspend fun afterAway(
    inFront: Flow<Boolean>,
    clock: () -> Long,
    back: suspend () -> Unit,
) {
    var left: Long? = null
    inFront.collectLatest { front ->
        val since = left
        if (!front) {
            left = clock()
        } else if (since != null && clock() - since > AWAY_MS) {
            left = null
            back()
        }
    }
}
