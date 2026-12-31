package com.hypergrapher.zweisam.store

import kotlinx.coroutines.CancellationException

/**
 * Saves on the phone, if it can. A full phone must not close the app: Room and DataStore throw their own errors then.
 * False if it didn't work.
 */
inline fun saved(write: () -> Unit): Boolean =
    try {
        write()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
