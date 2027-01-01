package com.hypergrapher.zweisam.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.store.MessageRow
import com.hypergrapher.zweisam.text.timeLabel
import com.hypergrapher.zweisam.ui.Avatar
import com.hypergrapher.zweisam.ui.DecorativeIcon
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.Zweisam

/** Taller bubbles open their menu at the finger, because they are taller than what is left of the screen. */
private val TALL = 280.dp
private val PADDING = 12.dp
private val FACE = 32.dp
private val INSET = 10.dp
private val BESIDE = 40.dp
private const val FADE_MS = 900

/** One thing the menu offers, also to a screen reader. */
class MenuEntry(
    val name: String,
    val choose: () -> Unit,
)

/**
 * One message: the reader's own language large and whole, the other one below, at first two lines of it.
 *
 * [onToggle] gets how much higher the bubble becomes, or 0 when it shrinks. [onPick] gets where in a tall bubble the
 * finger was.
 */
@Composable
fun Bubble(
    message: MessageRow,
    me: Person,
    /** The one before, or after, is by the same person on the same day: the bubbles belong together. */
    joinedAbove: Boolean,
    joinedBelow: Boolean,
    picture: String?,
    maxWidth: Dp,
    waiting: Boolean,
    picked: Boolean,
    /** It came in and was unread. */
    highlighted: Boolean,
    open: Boolean,
    actions: List<MenuEntry>,
    onToggle: (grows: Int) -> Unit,
    onPick: (finger: Int?) -> Unit,
    modifier: Modifier = Modifier,
    menu: @Composable () -> Unit = {},
) = Box(modifier.fillMaxWidth()) {
    val t = LocalCopy.current
    val colors = Zweisam.colors
    val mine = message.author == me.id
    val own = if (mine) message.original else message.translated
    val other = if (mine) message.translated else message.original
    val otherLang = if (me.lang == Lang.Turkish) Lang.German else Lang.Turkish
    // Sent without a translation, or one that reads the same: shown once.
    val asIs = message.original == message.translated
    val corners = Corners(mine, joinedAbove)
    val shape =
        RoundedCornerShape(
            topStart = corners.topStart,
            topEnd = corners.topEnd,
            bottomEnd = corners.bottomEnd,
            bottomStart = corners.bottomStart,
        )
    val background =
        when {
            !mine -> SolidColor(colors.partner.bubble)
            waiting -> SolidColor(colors.card)
            else -> colors.mine.fill
        }
    val ink = if (mine && !waiting) colors.onFill else colors.foreground
    val field =
        when {
            !mine -> colors.partner.field
            waiting -> colors.muted
            else -> Color.Black.copy(alpha = 0.16f)
        }
    // On the last one of a row. One that is still on its way has only its dashes.
    val tail = (if (mine) colors.mine.to else colors.partner.bubble).takeIf { !joinedBelow && !waiting }
    var height by remember { mutableIntStateOf(0) }
    val light by animateFloatAsState(if (highlighted) 1f else 0f, tween(FADE_MS))
    val haptic = LocalHapticFeedback.current
    val tall = with(LocalDensity.current) { TALL.toPx() }
    val pick by rememberUpdatedState { at: Offset?, long: Boolean ->
        if (long) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onPick(at?.y?.toInt()?.takeIf { height > tall })
    }

    Box(
        Modifier
            .align(if (mine) Alignment.CenterEnd else Alignment.CenterStart)
            // Only the other one has a picture beside the messages: mine would only take room from the text.
            .padding(start = if (mine) 0.dp else BESIDE),
    ) {
        Column(
            Modifier
                .widthIn(max = maxWidth)
                .width(IntrinsicSize.Max)
                .onSizeChanged { height = it.height }
                .drawWithContent {
                    drawContent()
                    if (light > 0f) ring(colors.primary, corners, light)
                    if (picked) outline(colors.primary, corners)
                }.shadow(if (waiting) 0.dp else 2.dp, shape, clip = false)
                .drawBehind { if (tail != null) tail(tail, mine) }
                .background(background, shape)
                .drawBehind { if (waiting) dashes(colors.primary, corners) }
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { pick(it, true) }, onTap = { pick(it, false) })
                }.semantics(mergeDescendants = true) {
                    onClick {
                        pick(null, false)
                        true
                    }
                    customActions =
                        actions.map { entry ->
                            CustomAccessibilityAction(entry.name) {
                                entry.choose()
                                true
                            }
                        }
                    if (waiting) stateDescription = t.waiting
                    if (highlighted) stateDescription = t.newMessage
                }.padding(start = PADDING, end = PADDING, top = 9.dp, bottom = 7.dp),
        ) {
            val big = Zweisam.type.body.copy(fontSize = 16.5.sp, lineHeight = 22.8.sp)
            Text(own.inLanguage(if (asIs && !mine) otherLang else me.lang), color = ink, style = big)
            if (!asIs) Other(other.inLanguage(otherLang), ink, field, maxWidth - (PADDING + INSET) * 2, open, onToggle)
            Row(
                Modifier.align(Alignment.End).padding(top = 4.dp),
                Arrangement.spacedBy(6.dp),
                Alignment.CenterVertically,
            ) {
                val faded = ink.copy(alpha = 0.9f)
                // Also on mine: what the other one thought of the translation.
                when (message.rating) {
                    "good" -> Icon(Icons.Good, t.good, Modifier.size(14.dp), faded)
                    "odd" -> Icon(Icons.Odd, t.odd, Modifier.size(14.dp), faded)
                }
                if (message.input == "voice") DecorativeIcon(Icons.Mic, 14.dp, faded)
                Text(
                    if (waiting) t.waiting else timeLabel(message.createdAt),
                    color = faded,
                    style =
                        Zweisam.type.body.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.9.sp,
                            fontFeatureSettings = "tnum",
                        ),
                )
                // One check mark once the server has it, two once the other one has seen it. One without an id is
                // still on its way.
                if (mine && !waiting && message.id.isNotEmpty()) {
                    if (message.readAt == null) {
                        Icon(Icons.Check, t.sent, Modifier.size(15.dp), ink.copy(alpha = 0.85f))
                    } else {
                        Icon(Icons.Checks, t.seen, Modifier.size(17.dp), ink)
                    }
                }
            }
        }
        if (!mine && !joinedBelow) {
            Avatar(
                Person.entries.first { it != me },
                FACE,
                picture,
                Modifier.align(Alignment.BottomStart).offset(x = -BESIDE),
            )
        }
        menu()
    }
}

/** The other language: 2 lines, and a button only if that cuts something off. */
@Composable
private fun Other(
    text: AnnotatedString,
    ink: Color,
    field: Color,
    width: Dp,
    open: Boolean,
    onToggle: (grows: Int) -> Unit,
) {
    val t = LocalCopy.current
    val style = Zweisam.type.body.copy(fontSize = 14.sp, lineHeight = 19.3.sp)
    val measurer = rememberTextMeasurer()
    val space = Constraints(maxWidth = with(LocalDensity.current) { width.roundToPx() })

    fun measure(lines: Int) =
        measurer.measure(text, style, TextOverflow.Ellipsis, maxLines = lines, constraints = space)
    // Measured before it is drawn, so the bubble has its height at once and the list finds its place.
    val short = remember(text, style, space) { measure(2) }
    // The other language sits in a field of its own, so it is clear which is which.
    Column(
        Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .background(field, RoundedCornerShape(12.dp))
            .padding(start = INSET, end = INSET, top = 6.dp, bottom = if (short.hasVisualOverflow) 0.dp else 6.dp),
    ) {
        Text(
            text,
            color = ink.copy(alpha = 0.92f),
            style = style,
            maxLines = if (open) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (short.hasVisualOverflow) {
            Row(
                Modifier
                    .heightIn(min = 40.dp)
                    .clickable(role = Role.Button) {
                        onToggle(if (open) 0 else measure(Int.MAX_VALUE).size.height - short.size.height)
                    },
                Arrangement.spacedBy(4.dp),
                Alignment.CenterVertically,
            ) {
                Text(
                    if (open) t.otherShort else t.otherWhole,
                    color = ink,
                    style = Zweisam.type.label,
                )
                DecorativeIcon(Icons.Down, 16.dp, ink, Modifier.rotate(if (open) 180f else 0f))
            }
        }
    }
}

/** Where bubbles of one run touch, the corners on the speaker's side are tighter. At the last one the tail is there. */
private class Corners(
    mine: Boolean,
    joinedAbove: Boolean,
) {
    val topStart = if (!mine && joinedAbove) 7.dp else 20.dp
    val topEnd = if (mine && joinedAbove) 7.dp else 20.dp
    val bottomStart = if (mine) 20.dp else 7.dp
    val bottomEnd = if (mine) 7.dp else 20.dp
}

/** So that a screen reader pronounces it right, and Turkish letters are drawn as such. */
private fun String.inLanguage(lang: Lang) =
    AnnotatedString.Builder().let { builder ->
        builder.withStyle(SpanStyle(localeList = LocaleList(if (lang == Lang.Turkish) "tr" else "de"))) {
            append(this@inLanguage)
        }
        builder.toAnnotatedString()
    }

/** The outline of a bubble, [out] further out on every side. */
private fun DrawScope.around(
    corners: Corners,
    out: Float,
): Path {
    fun round(corner: Dp) = CornerRadius(corner.toPx() + out)
    return Path().apply {
        addRoundRect(
            RoundRect(
                -out,
                -out,
                size.width + out,
                size.height + out,
                topLeftCornerRadius = round(corners.topStart),
                topRightCornerRadius = round(corners.topEnd),
                bottomRightCornerRadius = round(corners.bottomEnd),
                bottomLeftCornerRadius = round(corners.bottomStart),
            ),
        )
    }
}

private val hook by lazy {
    PathParser().parsePathString("M0 0h6c0 8 2 13.5 6 16.6-2.6 1.9-7 1.6-12-.6z").toPath()
}

/** A small hook at the lower corner on the speaker's side, 6 wider than the bubble. */
private fun DrawScope.tail(
    color: Color,
    mine: Boolean,
) {
    val unit = density
    withTransform({
        translate(if (mine) size.width else 0f, size.height)
        scale(if (mine) unit else -unit, unit, Offset.Zero)
        translate(-6f, -18f)
    }) { drawPath(hook, color) }
}

/** A ring and a soft light in a bubble that was unread. Inside, so bubbles close together stay apart. */
private fun DrawScope.ring(
    color: Color,
    corners: Corners,
    strength: Float,
) {
    drawPath(around(corners, -4.dp.toPx()), color.copy(alpha = 0.22f * strength), style = Stroke(4.dp.toPx()))
    drawPath(around(corners, -1.dp.toPx()), color.copy(alpha = strength), style = Stroke(2.dp.toPx()))
}

private fun DrawScope.outline(
    color: Color,
    corners: Corners,
) = drawPath(around(corners, 3.5.dp.toPx()), color, style = Stroke(3.dp.toPx()))

private fun DrawScope.dashes(
    color: Color,
    corners: Corners,
) {
    val dash = 4.dp.toPx()
    drawPath(
        around(corners, -0.5.dp.toPx()),
        color,
        style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
    )
}
