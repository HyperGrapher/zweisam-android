package com.hypergrapher.zweisam.backend

import android.content.Context
import com.hypergrapher.zweisam.store.SessionStore
import dev.convex.android.AuthProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/**
 * Gives Convex its 10-minute tokens. The sign-in page stores the session first, and then the connection calls
 * `client.loginFromCache()`, so there is no other way in.
 */
class ZweisamAuth(
    private val api: TokenApi,
    private val sessions: SessionStore,
    private val scope: CoroutineScope,
    private val online: Flow<Boolean>,
    private val inFront: Flow<Boolean>,
) : AuthProvider<Grant> {
    @Volatile private var renewal: Job? = null

    override suspend fun login(
        context: Context,
        onIdToken: (String?) -> Unit,
    ) = loginFromCache(onIdToken)

    override suspend fun loginFromCache(onIdToken: (String?) -> Unit): Result<Grant> =
        try {
            val grant = fetch()
            renewal?.cancel()
            renewal = scope.launch { renew(onIdToken) }
            Result.success(grant)
        } catch (signedOut: SignedOut) {
            Result.failure(signedOut)
        }

    override suspend fun logout(context: Context): Result<Void?> {
        renewal?.cancel()
        return Result.success(null)
    }

    override fun extractIdToken(authResult: Grant) = authResult.token

    /** Early, so that no translation is cut off by a token that runs out. Not while the app is in the background. */
    private suspend fun renew(onIdToken: (String?) -> Unit) {
        while (true) {
            delay(RENEW_AFTER_MS)
            inFront.first { it }
            try {
                onIdToken(fetch().token)
            } catch (_: SignedOut) {
                onIdToken(null)
                return
            }
        }
    }

    /** Asks until there is an answer: having no signal isn't being signed out. */
    private suspend fun fetch(): Grant {
        var wait = 1000L
        while (true) {
            val session = sessions.read() ?: throw SignedOut()
            try {
                val grant = api.token(session)
                grant.session?.let { sessions.renew(session, it) }
                return grant
            } catch (signedOut: SignedOut) {
                sessions.end(session)
                throw signedOut
            } catch (_: IOException) {
                delay(wait)
                // Goes on as soon as the phone has a network again, and tries anyway after a while.
                withTimeoutOrNull(LONGEST_WAIT_MS) { online.first { it } }
                wait = minOf(wait * 2, LONGEST_WAIT_MS)
            }
        }
    }

    private companion object {
        const val RENEW_AFTER_MS = 8 * 60_000L
        const val LONGEST_WAIT_MS = 30_000L
    }
}
