package com.hypergrapher.zweisam.notify

import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.store.SignedIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How long signing off may hold up signing out. */
private const val PATIENCE_MS = 2000L
private const val AGAIN_MS = 30_000L

/**
 * Keeps the server's idea of this phone right: signed up while somebody is signed in, wants notifications and the
 * server has them, and signed off otherwise. It all happens again at every start, which repairs what drifted apart.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Push(
    private val store: PushStore,
    private val registrar: Registrar,
    private val signedIn: StateFlow<SignedIn?>,
    private val chat: StateFlow<ChatBackend?>,
    private val allowed: () -> Boolean,
    private val cancel: () -> Unit,
) {
    /** Counted up when the phone's settings may have changed. */
    private val looked = MutableStateFlow(0)

    private val possibleState = MutableStateFlow(false)

    /** The server has notifications, so the switch makes sense. */
    val possible: StateFlow<Boolean> = possibleState.asStateFlow()

    val off: Flow<Boolean> = store.off

    private val failedState = MutableStateFlow(false)

    /** The last signing up didn't work. */
    val failed: StateFlow<Boolean> = failedState.asStateFlow()

    fun lookAgain() {
        looked.value++
    }

    /** Runs as long as the app. */
    suspend fun run() =
        coroutineScope {
            launch { register() }
            launch { subscribe() }
            // Read elsewhere: the notification has nothing left to say.
            launch {
                combine(signedIn, chat) { person, backend -> backend?.takeIf { person != null } }
                    .flatMapLatest { it?.unread() ?: flowOf() }
                    .collect { if (it == 0.0) cancel() }
            }
        }

    private suspend fun register() =
        combine(signedIn, chat, store.off, looked) { person, backend, off, _ -> Triple(person, backend, off) }
            .collectLatest { (person, backend, off) ->
                if (person == null) {
                    // The session ended by itself. Only the phone's own side is left to take down.
                    forget()
                    return@collectLatest
                }
                if (backend == null || !backend.knows()) return@collectLatest
                backend.pushKey().collect { key ->
                    possibleState.value = key != null
                    if (key != null && !off && allowed()) attempt { registrar.register(key) }
                }
            }

    private suspend fun subscribe() =
        combine(signedIn, chat, store.off, store.address) { person, backend, off, address ->
            if (person != null && backend != null && !off && address != null) backend to address else null
        }.collectLatest { now ->
            val (backend, address) = now ?: return@collectLatest
            if (!backend.knows()) return@collectLatest
            while (!quietly { backend.pushSubscribe(address) }) delay(AGAIN_MS)
        }

    /** Waits until the server knows who asks. False if it never will. */
    private suspend fun ChatBackend.knows() = ready.firstOrNull { it } != null

    /** From [PushService]. */
    suspend fun arrived(address: Address) {
        failedState.value = false
        if (signedIn.value != null) store.keep(address)
    }

    fun failed() {
        failedState.value = true
    }

    /** The push service gave up on this phone. */
    suspend fun gone() = store.keep(null)

    suspend fun switch(on: Boolean) {
        if (!on) leave()
        store.switch(on)
    }

    /** Signs off, at the server too. Before signing out, while the server still knows who asks. */
    suspend fun leave() {
        val address = store.address.first()
        val backend = chat.value
        if (address != null && backend != null) {
            withTimeoutOrNull(PATIENCE_MS) { quietly { backend.pushUnsubscribe(address.endpoint) } }
        }
        forget()
    }

    private suspend fun forget() {
        cancel()
        if (store.address.first() == null) return
        attempt { registrar.unregister() }
        store.keep(null)
    }

    private fun attempt(work: () -> Unit) =
        try {
            work()
        } catch (e: Exception) {
            // A phone without Google's services, or a key it can't read.
            if (e is CancellationException) throw e
            failedState.value = true
        }

    private suspend fun quietly(work: suspend () -> Unit): Boolean =
        try {
            work()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
}
