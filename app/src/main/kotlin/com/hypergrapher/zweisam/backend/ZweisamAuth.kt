package com.hypergrapher.zweisam.backend

import android.content.Context
import android.os.SystemClock
import com.hypergrapher.zweisam.store.SessionStore
import dev.convex.android.AuthProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.IOException
import java.util.Base64
import kotlin.coroutines.cancellation.CancellationException

/** When to ask for the next token: a while before this one ends, by what it says itself. */
fun renewAfter(token: String): Long =
    try {
        val body = Base64.getUrlDecoder().decode(token.split('.')[1]).decodeToString()
        val claims = Json.parseToJsonElement(body).jsonObject
        val life =
            (claims.getValue("exp").jsonPrimitive.long - claims.getValue("iat").jsonPrimitive.long) * MS_PER_SECOND
        life - minOf(life / 5, LONGEST_MARGIN_MS)
    } catch (_: IllegalArgumentException) {
        UNKNOWN_RENEW_AFTER_MS
    } catch (_: IndexOutOfBoundsException) {
        UNKNOWN_RENEW_AFTER_MS
    } catch (_: NoSuchElementException) {
        UNKNOWN_RENEW_AFTER_MS
    }

private const val MS_PER_SECOND = 1000L
private const val LONGEST_MARGIN_MS = 60 * 60_000L
private const val UNKNOWN_RENEW_AFTER_MS = 8 * 60_000L

/**
 * Gives Convex its tokens, about one a day. The sign-in page stores the session first, and then the connection calls
 * `client.loginFromCache()`, so there is no other way in.
 */
class ZweisamAuth(
    private val api: TokenApi,
    private val sessions: SessionStore,
    private val scope: CoroutineScope,
    private val online: Flow<Boolean>,
    private val inFront: Flow<Boolean>,
    /** Also counts while the phone sleeps, unlike `delay`. */
    private val clock: () -> Long = SystemClock::elapsedRealtime,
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
            renewal = scope.launch { renew(grant, onIdToken) }
            Result.success(grant)
        } catch (signedOut: SignedOut) {
            Result.failure(signedOut)
        }

    override suspend fun logout(context: Context): Result<Void?> {
        renewal?.cancel()
        return Result.success(null)
    }

    /** This one isn't used any more. */
    fun stop() {
        renewal?.cancel()
    }

    override fun extractIdToken(authResult: Grant) = authResult.token

    /** Early, so that no translation is cut off by a token that runs out. Not while the app is in the background. */
    private suspend fun renew(
        first: Grant,
        onIdToken: (String?) -> Unit,
    ) {
        var grant = first
        var got = clock()
        while (true) {
            inFront.first { it }
            val left = renewAfter(grant.token) - (clock() - got)
            if (left > 0) {
                // Counted again when somebody looks again, because this timer stands still while the phone sleeps.
                withTimeoutOrNull(left) { inFront.first { !it } }
                continue
            }
            try {
                grant = fetch()
                got = clock()
                onIdToken(grant.token)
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
                grant.session?.let { keep(session, it) }
                return grant
            } catch (signedOut: SignedOut) {
                sessions.end(session)
                throw signedOut
            } catch (_: IOException) {
                // Tries again after a while, and at once when the phone gets a network again.
                withTimeoutOrNull(wait) { online.dropWhile { it }.first { it } }
                wait = minOf(wait * 2, LONGEST_WAIT_MS)
            }
        }
    }

    /** If the new session can't be stored, the old one is still good for weeks. */
    private suspend fun keep(
        old: String,
        new: String,
    ) {
        try {
            sessions.renew(old, new)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The next token brings another one.
        }
    }

    private companion object {
        const val LONGEST_WAIT_MS = 30_000L
    }
}
