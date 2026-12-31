package com.hypergrapher.zweisam.backend

import android.content.Context
import com.hypergrapher.zweisam.notify.Address
import com.hypergrapher.zweisam.store.SessionStore
import dev.convex.android.AuthState
import dev.convex.android.ConvexClient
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
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

private const val AGAIN_MS = 5000L
private const val PROBE_MS = 3000L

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

    /**
     * Whether the server still answers. It is asked something it can't have answered before, so what the library keeps
     * doesn't count.
     */
    suspend fun alive(): Boolean =
        withTimeoutOrNull(PROBE_MS) {
            progress(UUID.randomUUID().toString()).first()
            true
        } == true

    /** For a connection that is replaced. */
    fun close() {
        // The library has no `close`, and keeps its native client to itself. `proguard-rules.pro` keeps the name.
        quietlyNow { (ConvexClient::class.java.getMethod("getFfiClient").invoke(client) as? AutoCloseable)?.close() }
    }

    private fun quietlyNow(block: () -> Unit) =
        try {
            block()
        } catch (_: Exception) {
            // It is thrown away anyway.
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

    override fun phrases(): Flow<List<Phrase>> = known { client.subscribe<List<Phrase>>("phrases:list") }

    override suspend fun savePhrase(
        id: String?,
        tr: String,
        de: String,
        note: String?,
    ) {
        val args = mapOf("tr" to tr, "de" to de)
        val known = if (id == null) args else args + ("id" to id)
        client.mutation<String?>("phrases:save", if (note == null) known else known + ("note" to note))
    }

    override suspend fun removePhrase(id: String) {
        client.mutation<String?>("phrases:remove", mapOf("id" to id))
    }

    override fun summary(): Flow<Summary> = known { client.subscribe<Summary>("usage:summary") }

    override suspend fun refreshUsage() {
        client.mutation<String?>("usage:refresh", emptyMap<String, Any>())
    }

    // The library sends a ByteArray as Convex's bytes.
    override suspend fun uploadAvatar(image: ByteArray) {
        client.action<String?>("avatars:upload", mapOf("image" to image))
    }

    override suspend fun removeAvatar() {
        client.mutation<String?>("avatars:remove", emptyMap<String, Any>())
    }

    override val ready: Flow<Boolean> =
        client.authState.map { it is AuthState.Authenticated }.distinctUntilChanged()

    override fun engine(): Flow<String> = known { client.subscribe<Settings>("settings:get") }.map { it.engine }

    override suspend fun setEngine(engine: String) {
        client.mutation<String?>("settings:setEngine", mapOf("engine" to engine))
    }

    override suspend fun translate(
        text: String,
        engine: String,
        jobId: String,
        direction: String,
        avoid: String?,
    ): Translation {
        val args = mapOf("text" to text, "engine" to engine, "jobId" to jobId, "direction" to direction)
        return client.action<Translation>("translate:run", if (avoid == null) args else args + ("avoid" to avoid))
    }

    override fun progress(jobId: String): Flow<Progress?> =
        known { client.subscribe<Progress?>("translate:progress", mapOf("jobId" to jobId)) }

    override suspend fun send(
        clientId: String,
        original: String,
        translated: String,
        engine: String,
        input: String,
    ) {
        // Answers the message's id.
        client.mutation<String>(
            "messages:send",
            mapOf(
                "clientId" to clientId,
                "original" to original,
                "translated" to translated,
                "engine" to engine,
                "input" to input,
            ),
        )
    }

    // Both answer null.
    override suspend fun markRead(ids: List<String>) {
        client.mutation<String?>("messages:markRead", mapOf("ids" to ids))
    }

    override suspend fun clearMessages() {
        // Some at a time, true while there are more.
        do {
            val more = client.mutation<Boolean>("messages:clear", emptyMap<String, Any>())
        } while (more)
    }

    override fun pushKey(): Flow<String?> =
        known { client.subscribe<PushConfig>("push:config") }.map { it.key }.distinctUntilChanged()

    override suspend fun pushSubscribe(address: Address) {
        client.mutation<String?>(
            "push:subscribe",
            mapOf("endpoint" to address.endpoint, "p256dh" to address.p256dh, "auth" to address.auth),
        )
    }

    override suspend fun pushUnsubscribe(endpoint: String) {
        client.mutation<String?>("push:unsubscribe", mapOf("endpoint" to endpoint))
    }

    override fun unread(): Flow<Double> = known { client.subscribe<Double>("messages:unread") }

    override suspend fun rate(
        id: String,
        rating: String,
    ) {
        client.mutation<String?>("messages:rate", mapOf("id" to id, "rating" to rating))
    }

    /** Before Convex knows us every function answers "Not signed in", so a query waits for that. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> known(query: () -> Flow<Result<T>>): Flow<T> =
        ready
            .flatMapLatest { known ->
                if (!known) {
                    emptyFlow()
                } else {
                    query()
                        // An error is left out. The next answer comes by itself.
                        .filter { it.isSuccess }
                        .map { it.getOrThrow() }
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
