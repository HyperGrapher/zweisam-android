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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withContext

private const val AGAIN_MS = 5000L

/** The web app's Convex backend. One function for each of its functions, see `docs/plan/backend.md`. */
class Backend(
    private val context: Context,
    private val client: ConvexClientWithAuth<Grant>,
    private val sessions: SessionStore,
) : ChatBackend {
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

    override val connected: Flow<Boolean> =
        client.webSocketStateFlow.map { it == WebSocketState.CONNECTED }.distinctUntilChanged()

    override fun newest(count: Int): Flow<MessagesPage> =
        known {
            client.subscribe<MessagesPage>(
                "messages:list",
                // The library would turn an Int into a 64-bit integer, which the backend refuses.
                mapOf("paginationOpts" to mapOf("numItems" to count.toDouble(), "cursor" to null)),
            )
        }

    override fun avatars(): Flow<Avatars> = known { client.subscribe<Avatars>("avatars:get") }

    // Both answer null.
    override suspend fun markRead(ids: List<String>) {
        client.mutation<String?>("messages:markRead", mapOf("ids" to ids))
    }

    override suspend fun rate(
        id: String,
        rating: String,
    ) {
        client.mutation<String?>("messages:rate", mapOf("id" to id, "rating" to rating))
    }

    /** Before Convex knows us every function answers "Not signed in", so a query waits for that. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> known(query: () -> Flow<Result<T>>): Flow<T> =
        client.authState
            .map { it is AuthState.Authenticated }
            .distinctUntilChanged()
            .flatMapLatest { known ->
                if (!known) {
                    emptyFlow()
                } else {
                    query()
                        // An error is left out. The next answer comes by itself.
                        .mapNotNull { it.getOrNull() }
                        .retryWhen { _, _ ->
                            delay(AGAIN_MS)
                            true
                        }
                }
            }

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
