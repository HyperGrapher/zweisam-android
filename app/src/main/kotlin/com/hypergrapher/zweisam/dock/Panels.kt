package com.hypergrapher.zweisam.dock

import android.content.ClipData
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.backend.Progress
import com.hypergrapher.zweisam.ui.GhostButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.Logo
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.ProblemNote
import com.hypergrapher.zweisam.ui.ProgressBar
import com.hypergrapher.zweisam.ui.SwitchOfTwo
import com.hypergrapher.zweisam.ui.WarnNote
import com.hypergrapher.zweisam.ui.Zweisam
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val COPIED_MS = 2000L

private fun Person.locale() = LocaleList(if (lang == Lang.Turkish) "tr" else "de")

private fun Person.otherLocale() = LocaleList(if (lang == Lang.Turkish) "de" else "tr")

@Composable
private fun label() = Zweisam.type.label.copy(color = Zweisam.colors.mutedForeground)

@Composable
internal fun ColumnScope.Translating(
    state: DockState,
    progress: Progress?,
    me: Person,
) {
    val t = LocalCopy.current
    Row(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Logo(24.dp, talking = true)
        Text(t.translating, fontWeight = FontWeight.Bold)
    }
    if (progress != null && progress.total > 0) {
        val done = progress.done.toInt()
        val total = progress.total.toInt()
        ProgressBar(maxOf(done.toFloat(), 0.15f) / total, t.translating)
        Text(t.parts(done, total), color = Zweisam.colors.mutedForeground)
    } else {
        val pulse by rememberInfiniteTransition()
            .animateFloat(1f, 0.45f, infiniteRepeatable(tween(800), RepeatMode.Reverse))
        Text(
            state.text,
            Modifier.graphicsLayer { alpha = pulse },
            color = Zweisam.colors.mutedForeground,
            style = Zweisam.type.body.copy(localeList = me.locale()),
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ColumnScope.Preview(
    state: DockState,
    me: Person,
    events: DockEvents,
) {
    val t = LocalCopy.current
    val colors = Zweisam.colors
    val translated = state.results[state.engine].orEmpty()
    val check = state.checks[state.engine]
    val long = isLong(translated) || isLong(state.text)
    state.usedUp?.let { WarnNote(if (it == Engine.Gemma) t.usedUp.gemma else t.usedUp.deepl) }
    if (state.keptOld) ProblemNote(t.translateFailed)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(t.willRead, Modifier.weight(1f), style = label())
        SwitchOfTwo(
            t.engine,
            Engine.Gemma.title,
            Engine.DeepL.title,
            state.engine == Engine.Gemma,
            firstBlocked = state.usedUp == Engine.Gemma,
            secondBlocked = state.usedUp == Engine.DeepL,
            onChoose = { gemma -> events.choose(if (gemma) Engine.Gemma else Engine.DeepL) },
        )
    }
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // As the bubble it is about to become.
        val bubble = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 7.dp)
        Text(
            translated,
            Modifier.fillMaxWidth().background(colors.mine.fill, bubble).padding(horizontal = 14.dp, vertical = 12.dp),
            color = colors.onFill,
            style =
                if (long) {
                    Zweisam.type.body.copy(fontSize = 17.sp, lineHeight = 25.5.sp, localeList = me.otherLocale())
                } else {
                    Zweisam.type.body.copy(fontSize = 19.sp, lineHeight = 26.2.sp, localeList = me.otherLocale())
                },
        )
        if (check != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colors.muted, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(t.checkBackTitle, style = label())
                when (check) {
                    is CheckBack.Loading -> Dots(t.translating)
                    CheckBack.Failed -> Text(t.translateFailed, style = Zweisam.type.small)
                    is CheckBack.Done -> Text(check.text, style = Zweisam.type.small.copy(localeList = me.locale()))
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(
            state.text,
            Modifier.weight(1f),
            color = colors.mutedForeground,
            style = Zweisam.type.small.copy(localeList = me.locale()),
            maxLines = if (long) 1 else 3,
            overflow = TextOverflow.Ellipsis,
        )
        GhostButton(t.edit, events.write, icon = Icons.Pen)
    }
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (check == null || check == CheckBack.Failed) Chip(t.checkBack, events.checkBack)
        if (state.usedUp != Engine.Gemma) Chip(t.differently, events.differently)
        if (state.usedUp == null) Chip(t.compare, events.compare)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Copy(translated)
        PrimaryButton(t.send, events.send, Modifier.weight(1f), icon = Icons.Send)
    }
}

/** Copies, and says so for a moment, because Android 8 says nothing. */
@Composable
private fun Copy(text: String) {
    val t = LocalCopy.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copies by remember { mutableIntStateOf(0) }
    LaunchedEffect(copies) {
        if (copies > 0) {
            delay(COPIED_MS)
            copies = 0
        }
    }
    OutlineButton(
        if (copies > 0) t.copied else t.copy,
        {
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Zweisam", text)))
                copies++
            }
        },
        icon = if (copies > 0) Icons.Check else Icons.Copy,
    )
}

@Composable
private fun Chip(
    text: String,
    onClick: () -> Unit,
) = Box(Modifier.chip(onClick), Alignment.Center) {
    Text(text, color = Zweisam.colors.primary, style = Zweisam.type.small.copy(fontWeight = FontWeight.SemiBold))
}

@Composable
internal fun ColumnScope.Comparing(
    state: DockState,
    me: Person,
    events: DockEvents,
) {
    val t = LocalCopy.current
    Text(t.compareTitle, style = label())
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Engine.entries.forEach { engine ->
            val text = state.results[engine]
            // One that failed is left out, the other one is still a choice.
            if (text != null || engine in state.waiting) {
                val shape = RoundedCornerShape(16.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .border(1.dp, Zweisam.colors.border, shape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (text == null) {
                        Dots(t.translating)
                    } else {
                        Text(
                            text,
                            style =
                                TextStyle(localeList = me.otherLocale()).merge(
                                    Zweisam.type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
                                ),
                        )
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(engine.title, style = label())
                        if (text != null) OutlineButton(t.take, { events.choose(engine) })
                    }
                }
            }
        }
    }
}

@Composable
internal fun ColumnScope.Failed(
    state: DockState,
    events: DockEvents,
) {
    val t = LocalCopy.current
    val other = state.engine.other
    ProblemNote(t.translateFailed)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        OutlineButton(t.tryAgain, events.again)
        PrimaryButton(
            if (other == Engine.Gemma) t.tryWith.gemma else t.tryWith.deepl,
            { events.choose(other) },
            Modifier.weight(1f),
        )
    }
    GhostButton(t.edit, events.write, icon = Icons.Pen)
}

/** Three dots that take turns, where a text is about to appear. */
@Composable
private fun Dots(name: String) =
    Row(
        Modifier.padding(vertical = 8.dp).semantics { contentDescription = name },
        Arrangement.spacedBy(6.dp),
    ) {
        val turns = rememberInfiniteTransition()
        repeat(3) { index ->
            val shown by turns.animateFloat(
                0.25f,
                1f,
                infiniteRepeatable(tween(550), RepeatMode.Reverse, StartOffset(index * 140)),
            )
            Box(
                Modifier
                    .graphicsLayer { alpha = shown }
                    .size(7.dp)
                    .background(Zweisam.colors.primary, RoundedCornerShape(50)),
            )
        }
    }

/** "Text deleted", with a way back. */
@Composable
fun Discarded(onUndo: () -> Unit) {
    val t = LocalCopy.current
    Row(
        Modifier
            .clip(CircleShape)
            .background(Zweisam.colors.foreground)
            .padding(start = 16.dp, end = 4.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        val color = Zweisam.colors.background
        Text(
            t.discarded,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = color,
            style = Zweisam.type.small.copy(fontWeight = FontWeight.SemiBold),
        )
        Box(
            Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onUndo)
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp),
            Alignment.Center,
        ) {
            Text(
                t.undo,
                color = color,
                style =
                    Zweisam.type.small.copy(
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline,
                    ),
            )
        }
    }
}
