package com.hypergrapher.zweisam.backend

import android.content.Context
import com.hypergrapher.zweisam.store.SessionStore
import dev.convex.android.AuthState
import dev.convex.android.ConvexClientWithAuth
import dev.convex.android.WebSocketState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

private const val AGAIN_MS = 5000L

/** The web app's Convex backend. One function for each of its functions, see `docs/plan/backend.md`. */
class Backend(
    private val context: Context,
    private val client: ConvexClientWithAuth<Grant>,
    private val sessions: SessionStore,
) {
    /** Runs as long as the app: signs in to Convex while there is a session, and out when there is none. */
    suspend fun stayConnected() {
        var wasSignedIn = false
        sessions.signedIn.collectLatest { signedIn ->
            if (signedIn != null) {
                wasSignedIn = true
                signIn()
            } else if (wasSignedIn) {
                // To the end, or the next person would find the last one's connection.
                withContext(NonCancellable) { quietly { client.logout(context) } }
            }
        }
    }

    private suspend fun signIn() {
        while (!quietly { client.loginFromCache() }) delay(AGAIN_MS)
    }

    /** Convex is there and knows us. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val live: Flow<Boolean> =
        client.authState
            .flatMapLatest { state -> if (state is AuthState.Authenticated) answers() else flowOf(false) }
            .combine(client.webSocketStateFlow) { known, socket -> known && socket == WebSocketState.CONNECTED }
            .distinctUntilChanged()

    private fun answers(): Flow<Boolean> =
        client
            .subscribe<Settings>("settings:get")
            .map { it.isSuccess }
            .onStart { emit(false) }
            .catch { emit(false) }

    /** The library throws its own errors when the connection has a problem. None of them may end the app. */
    private suspend fun quietly(block: suspend () -> Unit): Boolean =
        try {
            block()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
}

@Serializable
data class Settings(
    val engine: String,
)
