package com.hypergrapher.zweisam.backend

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** How long the server may take to take over a change. */
const val ANSWER_MS = 15_000L

/**
 * Whether the server answered in time. Without a connection Convex keeps a call back without a word, and the library
 * throws its own errors.
 */
suspend fun answered(
    within: Long = ANSWER_MS,
    call: suspend () -> Unit,
): Boolean =
    try {
        withTimeoutOrNull(within) { call() } != null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
