package com.hypergrapher.zweisam.dock

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.backend.Progress
import com.hypergrapher.zweisam.speech.SpeechEvents
import com.hypergrapher.zweisam.speech.SpeechPanel
import com.hypergrapher.zweisam.speech.SpeechState
import com.hypergrapher.zweisam.ui.DecorativeIcon
import com.hypergrapher.zweisam.ui.GhostButton
import com.hypergrapher.zweisam.ui.Header
import com.hypergrapher.zweisam.ui.IconButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.WarnNote
import com.hypergrapher.zweisam.ui.Zweisam

/** What the dock can ask for. */
class DockEvents(
    val open: () -> Unit = {},
    val full: (Boolean) -> Unit = {},
    val discard: () -> Unit = {},
    val translate: () -> Unit = {},
    val choose: (Engine) -> Unit = {},
    val again: () -> Unit = {},
    val differently: () -> Unit = {},
    val compare: () -> Unit = {},
    val checkBack: () -> Unit = {},
    val write: () -> Unit = {},
    val send: () -> Unit = {},
    val sendAsIs: () -> Unit = {},
    /** The microphone. The text goes to the place given, or replaces what is there. */
    val talk: (Selection?) -> Unit = {},
)

/** From this many characters on, the box counts them. */
private const val COUNT_FROM = 7000
private val corners = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/**
 * Everything between writing and copying happens here, without a new page. The full-height editor is [Editor], which
 * covers the conversation instead. While nothing is being written, there is no card: the box and the microphone float.
 */
@Composable
fun Dock(
    state: DockState,
    field: TextFieldState,
    progress: Progress?,
    focus: Int,
    me: Person,
    events: DockEvents,
    modifier: Modifier = Modifier,
    speech: SpeechState = SpeechState.Off,
    speechEvents: SpeechEvents = SpeechEvents(),
) = Column(
    modifier
        .fillMaxWidth()
        .graphicsLayer {
            shadowElevation = if (floats(state, speech)) 0f else 16.dp.toPx()
            shape = corners
            clip = true
        }.background(if (floats(state, speech)) Color.Transparent else Zweisam.colors.card)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
        .animateContentSize(tween(200))
        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    // While something is said or written down, that is all there is to see.
    if (speech != SpeechState.Off) {
        SpeechPanel(speech, speechEvents)
        return@Column
    }
    when (state.mode) {
        Mode.Idle -> Idle(state.text, events)
        Mode.Typing -> Writer(state, field, focus, me, events)
        Mode.Translating -> Translating(state, progress, me)
        Mode.Preview -> Preview(state, me, events)
        Mode.Compare -> Comparing(state, me, events)
        Mode.Error -> Failed(state, events)
    }
}

private fun floats(
    state: DockState,
    speech: SpeechState,
) = state.mode == Mode.Idle && speech == SpeechState.Off

@Composable
private fun Idle(
    text: String,
    events: DockEvents,
) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
    val t = LocalCopy.current
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier
            .weight(1f)
            .shadow(6.dp, shape)
            .background(Zweisam.colors.card)
            .border(1.dp, Zweisam.colors.border, shape)
            .clickable(role = Role.Button, onClick = events.open)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text.ifEmpty { t.write },
            color = if (text.isEmpty()) Zweisam.colors.mutedForeground else Zweisam.colors.foreground,
            style = Zweisam.type.field,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    // Unfinished text stays, the speech is added to it.
    val end = Selection(text.length, text.length).takeIf { text.isNotEmpty() }
    Box(
        Modifier
            .size(56.dp)
            .shadow(6.dp, CircleShape)
            .background(Zweisam.colors.mine.fill)
            .clickable(role = Role.Button) { events.talk(end) }
            .semantics { contentDescription = t.speak },
        Alignment.Center,
    ) { DecorativeIcon(Icons.Mic, 24.dp, Zweisam.colors.onFill) }
}

@Composable
private fun ColumnScope.Writer(
    state: DockState,
    field: TextFieldState,
    focus: Int,
    me: Person,
    events: DockEvents,
) {
    val t = LocalCopy.current
    val touches = remember { MutableInteractionSource() }
    val focused by touches.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    // What was spoken may have been heard wrong, so it can be said again.
    if (state.voice) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(t.checkText, color = Zweisam.colors.mutedForeground, style = Zweisam.type.label)
            GhostButton(t.speakAgain, { events.talk(null) }, icon = Icons.Mic)
        }
    }
    Box(
        Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .background(Zweisam.colors.background, shape)
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused) Zweisam.colors.primary else Zweisam.colors.border,
                shape,
            ),
    ) {
        Writing(
            field,
            t.write,
            focus,
            me,
            Zweisam.type.field,
            TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 52.dp, top = 12.dp, bottom = 12.dp),
            touches,
        )
        Box(Modifier.align(Alignment.TopEnd)) {
            IconButton(Icons.Grow, t.fullScreen, { events.full(true) })
        }
    }
    Limit(state.text)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        GhostButton(t.cancel, events.discard)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (offersAsIs(state.text)) GhostButton(t.sendAsIs, events.sendAsIs)
            Submit(state.text, events)
        }
    }
}

/** Translates. Without words there is nothing to translate, and it is just sent. */
@Composable
private fun Submit(
    text: String,
    events: DockEvents,
    modifier: Modifier = Modifier,
) {
    val t = LocalCopy.current
    if (text.isBlank() || hasWords(text)) {
        PrimaryButton(t.translate, events.translate, modifier, enabled = canTranslate(text))
    } else {
        PrimaryButton(t.send, events.sendAsIs, modifier, icon = Icons.Send, enabled = canTranslate(text))
    }
}

/** Words can also go out as they are. */
private fun offersAsIs(text: String) = hasWords(text) && canTranslate(text)

/** The text over the whole height. Text, cursor and undo are the same as in the small box. */
@Composable
fun Editor(
    state: DockState,
    field: TextFieldState,
    focus: Int,
    me: Person,
    events: DockEvents,
    modifier: Modifier = Modifier,
) = Column(modifier.fillMaxSize().background(Zweisam.colors.background)) {
    val t = LocalCopy.current
    Header(
        t.editText,
        start = { IconButton(Icons.Shrink, t.shrink, { events.full(false) }) },
        subtitle = t.words(countWords(state.text)),
    )
    Writing(
        field,
        t.editText,
        focus,
        me,
        Zweisam.type.field.copy(fontSize = 17.sp, lineHeight = 26.4.sp),
        TextFieldLineLimits.MultiLine(),
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        remember { MutableInteractionSource() },
    )
    Column(
        Modifier
            .fillMaxWidth()
            .background(Zweisam.colors.card, corners)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            ).padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Limit(state.text)
        // Over the full height there is no room for all three in a row.
        val asIs = offersAsIs(state.text)
        val talkMore = { events.talk(Selection(field.selection.min, field.selection.max)) }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            if (asIs) {
                GhostButton(t.speakMore, talkMore, icon = Icons.Mic)
                GhostButton(t.sendAsIs, events.sendAsIs)
            } else {
                OutlineButton(t.speakMore, talkMore, icon = Icons.Mic)
                Submit(state.text, events, Modifier.weight(1f).padding(start = 10.dp))
            }
        }
        if (asIs) Submit(state.text, events, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Writing(
    field: TextFieldState,
    name: String,
    focus: Int,
    me: Person,
    style: TextStyle,
    lines: TextFieldLineLimits,
    modifier: Modifier,
    touches: MutableInteractionSource,
) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(focus) { if (focus > 0) requester.requestFocus() }
    BasicTextField(
        field,
        Modifier.focusRequester(requester).semantics { contentDescription = name }.then(modifier),
        textStyle = style.copy(color = Zweisam.colors.foreground),
        cursorBrush = SolidColor(Zweisam.colors.primary),
        lineLimits = lines,
        interactionSource = touches,
        // So the keyboard suggests words of the right language.
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                hintLocales = LocaleList(if (me.lang == Lang.Turkish) "tr" else "de"),
            ),
        decorator = { text ->
            Box {
                if (field.text.isEmpty()) {
                    Text(LocalCopy.current.write, color = Zweisam.colors.mutedForeground, style = style)
                }
                text()
            }
        },
    )
}

/** How close the text is to the most that can be translated. */
@Composable
private fun Limit(text: String) {
    val length = text.trim().length
    if (length > MAX_TEXT) {
        WarnNote(LocalCopy.current.tooLong)
    } else if (length >= COUNT_FROM) {
        Text(
            "$length / $MAX_TEXT",
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            color = Zweisam.colors.mutedForeground,
            style = Zweisam.type.label.copy(fontFeatureSettings = "tnum"),
        )
    }
}

private fun canTranslate(text: String) = text.isNotBlank() && text.trim().length <= MAX_TEXT

private val word = Regex("\\S+")

fun countWords(text: String) = word.findAll(text).count()

/** A small button in the dock's card, in a muted shape of its own. */
@Composable
internal fun Modifier.chip(onClick: () -> Unit) =
    clip(RoundedCornerShape(50))
        .background(Zweisam.colors.muted)
        .clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 44.dp)
        .padding(horizontal = 14.dp)
