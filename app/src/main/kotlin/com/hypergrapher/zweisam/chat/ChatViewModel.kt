package com.hypergrapher.zweisam.chat

import androidx.compose.runtime.mutableStateSetOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.backend.MessagesPage
import com.hypergrapher.zweisam.backend.answered
import com.hypergrapher.zweisam.store.MessageRow
import com.hypergrapher.zweisam.store.MessageStore
import com.hypergrapher.zweisam.store.saved
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** How many messages are loaded at once. */
const val PAGE = 30

/** Short gaps, such as while the app starts, are not worth a notice. */
const val NOTICE_AFTER_MS = 3000L

/** A message that is on its way for longer doesn't look sent. */
const val LATE_AFTER_MS = 2000L

/** The most that can be marked as read at once. */
private const val MARKS = 100

data class ChatState(
    /** Newest first. */
    val messages: List<MessageRow> = emptyList(),
    /** Nothing is kept, and there was no answer yet. */
    val loading: Boolean = false,
    /** There are older ones to load. */
    val more: Boolean = false,
    val offline: Boolean = false,
    val pictures: Map<Person, String> = emptyMap(),
    /** The backend has answered since the conversation was opened. */
    val live: Boolean = false,
    /** Sent from here, not arrived, and not on the way right now: no connection, or the server refused. */
    val waiting: Set<String> = emptySet(),
    /** Messages that signing out would lose. */
    val unsent: Boolean = false,
)

/** The conversation of one person, from signing in until signing out. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val store: MessageStore,
    backends: Flow<ChatBackend?>,
    online: Flow<Boolean>,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    /** What the outbox still holds, oldest first. */
    unsent: Flow<List<MessageRow>> = flowOf(emptyList()),
    stuck: Flow<Boolean> = flowOf(false),
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val owner = store.owner
    private val backend = MutableStateFlow<ChatBackend?>(null)

    /** How many of the newest messages are shown and asked for. */
    private val window = MutableStateFlow(PAGE)

    /** For how many the last answer was, and whether that was all. */
    private val answer = MutableStateFlow<Pair<Int, Boolean>?>(null)

    /** Which long messages are open. Only while the app is open. */
    val opened = mutableStateSetOf<String>()

    private val marked = mutableSetOf<String>()

    private val failed = Channel<Unit>(Channel.CONFLATED)

    /** Something didn't reach the server. */
    val notSaved: Flow<Unit> = failed.receiveAsFlow()

    private val arrivals = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** Who wrote, each time the backend sends messages newer than all before. The first answer counts as known. */
    val arrived: SharedFlow<String> = arrivals.asSharedFlow()

    /** The time of the newest message the backend has sent. Null before its first answer. */
    private var newest: Double? = null

    private val connected = backend.flatMapLatest { it?.connected ?: flowOf(false) }

    /** At once without a network, and after a while if Convex can't be reached. */
    private val offline =
        combine(online, connected) { network, convex -> network to convex }
            .distinctUntilChanged()
            .transformLatest { (network, convex) ->
                if (!network) {
                    emit(true)
                } else {
                    if (!convex) {
                        emit(false)
                        delay(NOTICE_AFTER_MS)
                    }
                    emit(!convex)
                }
            }.distinctUntilChanged()

    private val rows = window.flatMapLatest { asked -> store.newest(asked) }

    /** Those the server has sent by now. They are not shown a second time when they have scrolled out. */
    private val sent = mutableSetOf<String>()

    /**
     * What was ever waiting. A message leaves the outbox a moment before the server's copy is kept, and it must not
     * disappear in between.
     */
    private val pending =
        unsent.runningFold(emptyList<MessageRow>() to emptyList<MessageRow>()) { (before, _), now ->
            (before + now).distinctBy { it.clientId } to now
        }

    /** Those that are on their way for so long that they must not look sent, whatever the connection says. */
    private val late: Flow<Set<String>> =
        unsent
            .transformLatest { rows ->
                while (true) {
                    val old = now() - LATE_AFTER_MS
                    emit(rows.filter { it.createdAt <= old }.mapTo(mutableSetOf()) { it.clientId })
                    val next = rows.filter { it.createdAt > old }.minOfOrNull { it.createdAt } ?: break
                    delay((next - old).toLong().coerceAtLeast(1))
                }
            }.distinctUntilChanged()

    private val kept =
        combine(rows, answer, offline, store.avatars, window) { messages, answer, offline, pictures, asked ->
            ChatState(
                messages = messages,
                loading = messages.isEmpty() && answer == null,
                // Only while there is a way to get them.
                more = messages.size >= asked && answer != null && !answer.second && !offline,
                offline = offline,
                pictures = pictures,
                live = answer != null,
            )
        }

    /** Null until what is kept has been read. */
    val state: StateFlow<ChatState?> =
        combine(kept, pending, stuck, late) { state, (all, inOutbox), stuck, late ->
            sent += state.messages.map { it.clientId }
            val extra = all.filter { it.clientId !in sent }
            state.copy(
                messages = extra.asReversed() + state.messages,
                loading = state.loading && extra.isEmpty(),
                waiting =
                    extra
                        .map { it.clientId }
                        .filterTo(mutableSetOf()) { state.offline || stuck || it in late },
                unsent = inOutbox.isNotEmpty(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch { withContext(io) { saved { store.trim() } } }
        viewModelScope.launch { backends.filterNotNull().collect { backend.value = it } }
        viewModelScope.launch {
            backend
                .filterNotNull()
                .flatMapLatest { backend ->
                    window.flatMapLatest { asked ->
                        flow { backend.newest(asked).collect { emit(asked to it) } }
                    }
                }.collect { (asked, page) ->
                    note(page)
                    withContext(io) { saved { store.keep(owner, page, asked) } }
                    answer.value = asked to page.isDone
                }
        }
        viewModelScope.launch {
            backend.filterNotNull().flatMapLatest { it.avatars() }.collect {
                withContext(io) { saved { store.keep(owner, it) } }
            }
        }
    }

    private fun note(page: MessagesPage) {
        val before = newest
        if (before != null) {
            page.page
                .filter { it._creationTime > before }
                .map { it.author }
                .distinct()
                .forEach { arrivals.tryEmit(it) }
        }
        newest = maxOf(before ?: 0.0, page.page.firstOrNull()?._creationTime ?: 0.0)
        // Also while no screen looks, or a deleted message would come back from what was waiting.
        sent += page.page.map { it.clientId }
    }

    /** The oldest one shown comes near: 30 more, once the ones before have arrived. */
    fun loadOlder() {
        val asked = window.value
        val (answered, done) = answer.value ?: return
        if (answered == asked && !done) window.value = asked + PAGE
    }

    /** Messages that are on screen while somebody looks. */
    fun read(ids: Collection<String>) {
        val backend = backend.value ?: return
        val new = ids.filter { it !in marked }
        if (new.isEmpty()) return
        marked += new
        viewModelScope.launch {
            for (some in new.chunked(MARKS)) {
                try {
                    backend.markRead(some)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    marked -= some.toSet()
                }
            }
        }
    }

    fun rate(
        id: String,
        rating: String,
    ) {
        val backend = backend.value ?: return
        viewModelScope.launch {
            if (!answered { backend.rate(id, rating) }) failed.trySend(Unit)
        }
    }
}
