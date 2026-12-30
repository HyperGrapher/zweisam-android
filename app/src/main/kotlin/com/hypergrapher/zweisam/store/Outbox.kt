package com.hypergrapher.zweisam.store

import com.hypergrapher.zweisam.backend.ChatBackend
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

private const val FIRST_PAUSE_MS = 2000L
private const val LONGEST_PAUSE_MS = 60_000L

/**
 * Holds messages until the server has them, and sends them in order, as `use-outbox.ts` does. They are in the database,
 * so they survive a closed app. `clientId` makes sure that nothing arrives twice.
 */
class Outbox(
    database: MessageDatabase,
) {
    private val dao = database.outbox()

    val unsent: Flow<List<UnsentRow>> = dao.unsent()

    private val failed = MutableStateFlow(false)

    /** The server refused the last try. */
    val stuck: StateFlow<Boolean> = failed.asStateFlow()

    suspend fun add(row: UnsentRow) = dao.add(row)

    /** Runs until cancelled. */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun deliver(backends: Flow<ChatBackend?>) {
        var failures = 0
        // The next one to go, once Convex knows us.
        val next =
            backends
                .flatMapLatest { backend ->
                    if (backend == null) {
                        flowOf(null)
                    } else {
                        combine(dao.unsent(), backend.ready) { rows, ready ->
                            rows.firstOrNull()?.takeIf { ready }?.let { backend to it }
                        }
                    }
                }.distinctUntilChanged()
        while (true) {
            val (backend, row) = next.filterNotNull().first()
            try {
                backend.send(row.clientId, row.original, row.translated, row.engine, row.input)
                dao.remove(row.clientId)
                failures = 0
                failed.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Convex itself waits for the connection. After a refusal we ask again later.
                failed.value = true
                failures++
                delay(minOf(FIRST_PAUSE_MS shl (failures - 1).coerceAtMost(5), LONGEST_PAUSE_MS))
            }
        }
    }
}
