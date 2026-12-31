package com.hypergrapher.zweisam.dock

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.backend.Progress
import com.hypergrapher.zweisam.backend.Translation
import com.hypergrapher.zweisam.backend.answered
import com.hypergrapher.zweisam.store.Draft
import com.hypergrapher.zweisam.store.Drafts
import com.hypergrapher.zweisam.store.Outbox
import com.hypergrapher.zweisam.store.UnsentRow
import com.hypergrapher.zweisam.store.saved
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/** Longer than the slowest answer, so waiting always ends. */
const val PATIENCE_MS = 120_000L

/** The most the backend translates. */
const val MAX_TEXT = 8000

/**
 * Everything between writing and copying: the state, and what talks to Convex, as `use-dock.ts`. The text itself is in
 * [field], which the small box and the editor both show.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DockViewModel(
    private val drafts: Drafts,
    private val outbox: Outbox,
    backends: Flow<ChatBackend?>,
    online: Flow<Boolean>,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    val field = TextFieldState()

    var state by mutableStateOf(DockState())
        private set

    /** Of a long text that is being translated. */
    var progress by mutableStateOf<Progress?>(null)
        private set

    /** Goes up whenever the person asks to write, so the keyboard comes. */
    var focus by mutableIntStateOf(0)
        private set

    private val backend = MutableStateFlow<ChatBackend?>(null)
    private val network = MutableStateFlow(true)

    /** As the server has it. */
    private var stored: Engine? = null

    private val failed = Channel<Unit>(Channel.CONFLATED)

    /** The message didn't fit on the phone, or the chosen translator didn't reach the server. */
    val notSaved: Flow<Unit> = failed.receiveAsFlow()
    private var progressJob: Job? = null
    private var sending = false

    /** Null until what was saved has been read, so that an empty box doesn't overwrite it. */
    private val draft = MutableStateFlow<Draft?>(null)

    init {
        viewModelScope.launch { backends.filterNotNull().collect { backend.value = it } }
        viewModelScope.launch { online.collect { network.value = it } }
        viewModelScope.launch {
            var kept = Draft()
            saved { kept = drafts.read() }
            if (kept.text.isNotEmpty() && field.text.isEmpty()) dispatch(DockAction.Restore(kept.text, kept.voice))
            draft.value = Draft(state.text, state.voice)
            draft.filterNotNull().collect { saved { drafts.save(it) } }
        }
        viewModelScope.launch { snapshotFlow { field.text.toString() }.collect { dispatch(DockAction.Edit(it)) } }
        // Every tap on the switch is saved, and the settings change it as well.
        viewModelScope.launch {
            backend.filterNotNull().flatMapLatest { it.engine() }.collect { id ->
                Engine.of(id)?.let {
                    stored = it
                    dispatch(DockAction.Prefer(it))
                }
            }
        }
    }

    private fun dispatch(action: DockAction) {
        val next = reduce(state, action)
        if (next.text != field.text.toString()) field.setTextAndPlaceCursorAtEnd(next.text)
        state = next
        if (draft.value != null) draft.value = Draft(next.text, next.voice)
    }

    /** What was typed a moment ago counts too. */
    private fun sync() = dispatch(DockAction.Edit(field.text.toString()))

    fun open() {
        dispatch(DockAction.Open)
        focus++
    }

    fun full(full: Boolean) {
        dispatch(DockAction.Full(full))
        focus++
    }

    fun write() {
        dispatch(DockAction.Write)
        focus++
    }

    /** Returns what was thrown away, to bring it back with [restore]. */
    fun discard(): Draft? {
        sync()
        val old = Draft(state.text, state.voice)
        dispatch(DockAction.Discard)
        return old.takeIf { it.text.isNotBlank() }
    }

    fun restore(old: Draft) {
        dispatch(DockAction.Restore(old.text, old.voice))
        focus++
    }

    /**
     * Spoken text. At [at] it joins the text, without it replaces it. A long one that replaces is read from its
     * beginning.
     */
    fun heard(
        text: String,
        at: Selection? = null,
    ) {
        sync()
        val within =
            at?.let {
                Selection(it.start.coerceIn(0, state.text.length), it.end.coerceIn(0, state.text.length))
            }
        val cursor =
            if (within != null) {
                insert(state.text, text, within).cursor
            } else {
                if (isLong(text)) 0 else text.length
            }
        dispatch(DockAction.Heard(text, within))
        field.edit { selection = TextRange(cursor) }
    }

    /** The phone's back button: one step, and never throws a text away. */
    fun back() {
        when {
            state.mode == Mode.Typing -> dispatch(if (state.full) DockAction.Full(false) else DockAction.Fold)
            state.mode == Mode.Compare && state.engine in state.results -> dispatch(DockAction.Show(state.engine))
            state.mode != Mode.Idle -> write()
        }
    }

    fun translate() {
        sync()
        if (state.text.isBlank() || state.text.trim().length > MAX_TEXT) return
        if (state.engine in state.results) {
            dispatch(DockAction.Show(state.engine))
        } else {
            request(if (state.engine == state.usedUp) state.engine.other else state.engine)
        }
    }

    /** Shows this engine's translation, and asks for it only if there is none. */
    fun choose(engine: Engine) {
        remember(engine)
        if (engine in state.results) dispatch(DockAction.Show(engine)) else request(engine)
    }

    fun again() = request(state.engine)

    /** DeepL has no second wording, so Gemma looks for one. */
    fun differently() = request(Engine.Gemma, avoid = state.results[state.engine])

    fun compare() {
        val requests = Engine.entries.filter { it !in state.results && state.usedUp != it }.associateWith { newId() }
        dispatch(DockAction.Compare(requests))
        requests.forEach { (engine, id) -> ask(engine, id) }
    }

    fun checkBack() {
        val engine = state.engine
        val translated = state.results[engine] ?: return
        val id = newId()
        dispatch(DockAction.Check(engine, id))
        viewModelScope.launch {
            dispatch(DockAction.Checked(engine, id, answer(translated, engine, id, "check")?.text))
        }
    }

    fun send() {
        val translated = state.results[state.engine] ?: return
        if (state.mode == Mode.Preview) keep(state.text.trim(), translated)
    }

    /**
     * Sends what is written, without a translation. The server wants one, so it gets the same text twice, which is
     * shown once.
     */
    fun sendAsIs() {
        sync()
        val written = state.text.trim()
        if (state.mode == Mode.Typing && written.isNotEmpty() && written.length <= MAX_TEXT) keep(written, written)
    }

    private fun keep(
        original: String,
        translated: String,
    ) {
        if (sending) return
        sending = true
        val row =
            UnsentRow(
                newId(),
                now().toDouble(),
                original,
                translated,
                state.engine.id,
                if (state.voice) "voice" else "typed",
            )
        // First kept, then cleared, so that nothing is lost in between.
        viewModelScope.launch {
            try {
                // The text stays where it is if the phone can't keep the message.
                if (saved { outbox.add(row) }) dispatch(DockAction.Discard) else failed.trySend(Unit)
            } finally {
                sending = false
            }
        }
    }

    private fun request(
        engine: Engine,
        avoid: String? = null,
    ) {
        val id = newId()
        dispatch(DockAction.Request(engine, id))
        watch(id)
        ask(engine, id, avoid)
    }

    /** Only a long text is translated in parts. */
    private fun watch(jobId: String) {
        progressJob?.cancel()
        progress = null
        val backend = backend.value ?: return
        if (!isLong(state.text)) return
        progressJob = viewModelScope.launch { backend.progress(jobId).collect { progress = it } }
    }

    private fun ask(
        engine: Engine,
        id: String,
        avoid: String? = null,
    ) {
        val text = state.text
        viewModelScope.launch {
            val answer = answer(text, engine, id, "send", avoid)
            val translated = answer?.text
            dispatch(
                if (translated == null) {
                    DockAction.Fail(id, engine)
                } else {
                    val by = Engine.of(answer.engine) ?: engine
                    DockAction.Answer(id, engine, by, translated, Engine.of(answer.switchedFrom))
                },
            )
        }
    }

    /** Null if it didn't work: no connection, it got lost on the way, too slow, or the server says so. */
    private suspend fun answer(
        text: String,
        engine: Engine,
        jobId: String,
        direction: String,
        avoid: String? = null,
    ): Translation? {
        val asked = backend.value ?: return null
        if (!network.value) return null
        return try {
            withTimeoutOrNull(PATIENCE_MS) {
                merge(
                    flow<Translation?> { emit(asked.translate(text, engine.id, jobId, direction, avoid)) },
                    network.filter { !it }.map { null },
                    // The connection was replaced, and the old one won't answer any more.
                    backend.filter { it !== asked }.map { null },
                ).first()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun remember(engine: Engine) {
        dispatch(DockAction.Prefer(engine))
        val backend = backend.value ?: return
        if (engine == stored) return
        viewModelScope.launch {
            if (!answered { backend.setEngine(engine.id) }) failed.trySend(Unit)
        }
    }

    private fun newId() = UUID.randomUUID().toString()
}
