package com.hypergrapher.zweisam.dock

/** The web app's `features/dock/reducer.ts`, with the same states and actions. */
enum class Mode { Idle, Typing, Translating, Preview, Compare, Error }

enum class Engine(
    val id: String,
    val title: String,
) {
    Gemma("gemma", "Gemma"),
    DeepL("deepl", "DeepL"),
    ;

    val other: Engine get() = if (this == Gemma) DeepL else Gemma

    companion object {
        fun of(id: String?): Engine? = entries.find { it.id == id }
    }
}

/** The translation, translated back. */
sealed interface CheckBack {
    data class Loading(
        val id: String,
    ) : CheckBack

    data class Done(
        val text: String,
    ) : CheckBack

    data object Failed : CheckBack
}

data class DockState(
    val mode: Mode = Mode.Idle,
    val text: String = "",
    /** At least a part of the text was spoken. */
    val voice: Boolean = false,
    /** The text takes the full height. Only while typing. */
    val full: Boolean = false,
    /** Whose translation is shown or asked for. */
    val engine: Engine = Engine.Gemma,
    /** The one chosen in the settings. Every new text starts with it. */
    val saved: Engine = Engine.Gemma,
    /** Finished translations of exactly this text. */
    val results: Map<Engine, String> = emptyMap(),
    /** Requests we still want an answer to. Any other answer is ignored. */
    val waiting: Map<Engine, String> = emptyMap(),
    val checks: Map<Engine, CheckBack> = emptyMap(),
    /** This engine's free allowance is used up. */
    val usedUp: Engine? = null,
    /** A new wording didn't come, so the old translation is shown again. */
    val keptOld: Boolean = false,
)

/** A place in the text, or a marked part of it. */
data class Selection(
    val start: Int,
    val end: Int,
)

sealed interface DockAction {
    data object Open : DockAction

    data object Fold : DockAction

    data object Discard : DockAction

    data class Restore(
        val text: String,
        val voice: Boolean = false,
    ) : DockAction

    /** Spoken text, at the cursor or, without [at], instead of the old text. */
    data class Heard(
        val text: String,
        val at: Selection? = null,
    ) : DockAction

    data class Edit(
        val text: String,
    ) : DockAction

    data class Full(
        val full: Boolean,
    ) : DockAction

    data object Write : DockAction

    data class Prefer(
        val engine: Engine,
    ) : DockAction

    data class Request(
        val engine: Engine,
        val id: String,
    ) : DockAction

    data class Show(
        val engine: Engine,
    ) : DockAction

    data class Compare(
        val requests: Map<Engine, String>,
    ) : DockAction

    data class Answer(
        val id: String,
        val asked: Engine,
        val engine: Engine,
        val text: String,
        val switchedFrom: Engine? = null,
    ) : DockAction

    data class Fail(
        val id: String,
        val asked: Engine,
    ) : DockAction

    data class Check(
        val engine: Engine,
        val id: String,
    ) : DockAction

    data class Checked(
        val engine: Engine,
        val id: String,
        val text: String?,
    ) : DockAction
}

private const val LONG_CHARACTERS = 240
private const val LONG_LINES = 6

/** More than the small box shows at once. */
fun isLong(text: String) = text.length > LONG_CHARACTERS || text.count { it == '\n' } >= LONG_LINES

data class Inserted(
    val text: String,
    val cursor: Int,
)

/** Emoji, numbers and marks read the same in both languages. */
fun hasWords(text: String) = text.any(Char::isLetter)

/** Puts spoken text into a written one, with spaces where they belong. */
fun insert(
    text: String,
    spoken: String,
    at: Selection,
): Inserted {
    val before = text.substring(0, at.start)
    val after = text.substring(at.end)
    val left = if (before.isNotEmpty() && !before.last().isWhitespace()) "$before " else before
    val upTo = left + spoken
    val joined = if (after.firstOrNull()?.isLetterOrDigit() == true) "$upTo $after" else upTo + after
    return Inserted(joined, upTo.length)
}

/** A text that was not finished last time is there again. */
fun startState(
    draft: String,
    voice: Boolean = false,
) = DockState(
    mode = if (draft.isEmpty()) Mode.Idle else Mode.Typing,
    text = draft,
    voice = voice && draft.isNotEmpty(),
)

/** Without the translations of an older text. */
private fun DockState.changed() =
    copy(results = emptyMap(), waiting = emptyMap(), checks = emptyMap(), usedUp = null, keptOld = false)

fun reduce(
    state: DockState,
    action: DockAction,
): DockState =
    when (action) {
        DockAction.Open -> {
            state.copy(mode = Mode.Typing)
        }

        DockAction.Fold -> {
            state.copy(mode = Mode.Idle, full = false)
        }

        DockAction.Discard -> {
            DockState(engine = state.saved, saved = state.saved)
        }

        is DockAction.Restore -> {
            // Something new may have been written in the meantime.
            if (state.text.isNotEmpty()) {
                state
            } else {
                state.copy(mode = Mode.Typing, text = action.text, voice = action.voice)
            }
        }

        is DockAction.Heard -> {
            val text = action.at?.let { insert(state.text, action.text, it).text } ?: action.text
            state
                .changed()
                .copy(
                    engine = state.saved,
                    mode = Mode.Typing,
                    text = text,
                    voice = true,
                    full =
                        state.full || isLong(text),
                )
        }

        is DockAction.Edit -> {
            if (action.text == state.text) {
                state
            } else {
                // An emptied box starts from the beginning.
                state.changed().copy(
                    engine = state.saved,
                    text = action.text,
                    voice =
                        state.voice && action.text.isNotEmpty(),
                )
            }
        }

        is DockAction.Full -> {
            if (state.mode == Mode.Typing) state.copy(full = action.full) else state
        }

        DockAction.Write -> {
            state.copy(mode = Mode.Typing, full = isLong(state.text), waiting = emptyMap(), keptOld = false)
        }

        is DockAction.Prefer -> {
            // What is shown only changes before there is something to look at.
            val before = state.mode == Mode.Idle || state.mode == Mode.Typing
            state.copy(engine = if (before) action.engine else state.engine, saved = action.engine)
        }

        is DockAction.Request -> {
            state.copy(
                mode = Mode.Translating,
                full = false,
                engine = action.engine,
                waiting = mapOf(action.engine to action.id),
                keptOld = false,
            )
        }

        is DockAction.Show -> {
            if (action.engine !in state.results) {
                state
            } else {
                state.copy(mode = Mode.Preview, engine = action.engine, waiting = emptyMap(), keptOld = false)
            }
        }

        is DockAction.Compare -> {
            state.copy(mode = Mode.Compare, waiting = action.requests, keptOld = false)
        }

        is DockAction.Answer -> {
            answered(state, action)
        }

        is DockAction.Fail -> {
            failed(state, action)
        }

        is DockAction.Check -> {
            state.copy(checks = state.checks + (action.engine to CheckBack.Loading(action.id)))
        }

        is DockAction.Checked -> {
            if ((state.checks[action.engine] as? CheckBack.Loading)?.id != action.id) {
                state
            } else {
                val check = action.text?.let { CheckBack.Done(it) } ?: CheckBack.Failed
                state.copy(checks = state.checks + (action.engine to check))
            }
        }
    }

private fun answered(
    state: DockState,
    action: DockAction.Answer,
): DockState {
    if (state.waiting[action.asked] != action.id) return state
    // While comparing, the other engine's own answer counts, not this one.
    val isExtra = state.mode == Mode.Compare && action.engine != action.asked
    val next =
        state.copy(
            waiting = state.waiting - action.asked,
            results =
                if (isExtra && action.engine in state.results) {
                    state.results
                } else {
                    state.results + (action.engine to action.text)
                },
            checks = state.checks - action.engine,
            usedUp = action.switchedFrom ?: state.usedUp,
        )
    return if (state.mode == Mode.Translating) next.copy(mode = Mode.Preview, engine = action.engine) else next
}

private fun failed(
    state: DockState,
    action: DockAction.Fail,
): DockState {
    if (state.waiting[action.asked] != action.id) return state
    val waiting = state.waiting - action.asked
    val next = state.copy(waiting = waiting)
    if (state.mode == Mode.Translating) {
        return if (action.asked in state.results) {
            next.copy(mode = Mode.Preview, keptOld = true)
        } else {
            next.copy(mode = Mode.Error)
        }
    }
    val other = action.asked.other
    val nothingLeft = other !in waiting && other !in state.results && action.asked !in state.results
    return if (nothingLeft) next.copy(mode = Mode.Error) else next
}
