package com.hypergrapher.zweisam.ui

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The web app's `icons.tsx`: lines of 2 on 24 x 24. */
object Icons {
    val Copy =
        icon(
            "M11 9h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-8a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2z",
            "M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1",
        )
    val Mic =
        icon("M12 2a3 3 0 0 1 3 3v6a3 3 0 0 1-6 0V5a3 3 0 0 1 3-3z", "M5 11a7 7 0 0 0 14 0M12 18v4")
    val Check = icon("m5 13 4 4L19 7")
    val Pen = icon("M4 20h4L19 9l-4-4L4 16z")
    val Send = icon("M21 3 10 14M21 3l-7 18-4-7-7-4z")
    val Grow = icon("M14 4h6v6M20 4l-7 7M10 20H4v-6M4 20l7-7")
    val Shrink = icon("M20 10h-6V4M14 10l6-6M4 14h6v6M10 14l-6 6")

    val Good =
        icon("M7 11v9H3v-9zM7 11l4-8c2 0 3 1 3 3v4h5a2 2 0 0 1 2 2l-2 6a2 2 0 0 1-2 2H7")
    val Odd =
        icon("M12 3a9 9 0 0 1 0 18 9 9 0 0 1 0-18z", "M8 16c2-2 6 1 8-1M9 9h.01M15 9h.01")
    val SignOut = icon("M10 4H5v16h5M15 8l4 4-4 4M19 12H9")
    val Back = icon("m15 5-7 7 7 7")
    val Down = icon("m5 9 7 7 7-7")
    val Next = icon("m9 5 7 7-7 7")
    val Eye = icon("M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z", "M12 9a3 3 0 0 1 0 6 3 3 0 0 1 0-6z")
    val EyeCrossed =
        icon(
            "M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z",
            "M12 9a3 3 0 0 1 0 6 3 3 0 0 1 0-6z",
            "M4 4l16 16",
        )

    private fun icon(vararg paths: String): ImageVector =
        ImageVector
            .Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply {
                for (path in paths) {
                    addPath(
                        addPathNodes(path),
                        stroke = SolidColor(Color.Black),
                        strokeLineWidth = 2f,
                        strokeLineCap = StrokeCap.Round,
                        strokeLineJoin = StrokeJoin.Round,
                    )
                }
            }.build()
}

/** Beside a text that says the same, so a screen reader skips it. */
@Composable
fun DecorativeIcon(
    icon: ImageVector,
    size: Dp = 20.dp,
    color: Color = LocalContentColor.current,
    modifier: Modifier = Modifier,
) = Icon(icon, contentDescription = null, modifier.size(size), color)

private val turquoise = SolidColor(Color(0xFF0B6E79))
private val tulip = SolidColor(Color(0xFFBF3C2C))

private val burakBubble = bubble("M10.8 28.3A13 13 0 1 1 19 29.9L10 35z", turquoise, 1f)
private val susiBubble = bubble("M39.2 31.3A13 13 0 1 0 31 32.9L40 38z", tulip, 0.88f)

private fun bubble(
    path: String,
    colour: SolidColor,
    alpha: Float,
) = ImageVector
    .Builder(defaultWidth = 46.dp, defaultHeight = 38.dp, viewportWidth = 46f, viewportHeight = 38f)
    .addGroup(translationX = -2f, translationY = -2f)
    .addPath(
        addPathNodes(path),
        fill = colour,
        fillAlpha = alpha,
        stroke = colour,
        strokeAlpha = alpha,
        strokeLineWidth = 2f,
        strokeLineJoin = StrokeJoin.Round,
    ).clearGroup()
    .build()

private const val TURN_MS = 1100

/** Two speech bubbles, Burak's and Susi's. While something is on its way, they take turns: [talking]. */
@Composable
fun Logo(
    height: Dp,
    modifier: Modifier = Modifier,
    talking: Boolean = false,
    onHeld: (() -> Unit)? = null,
) = Box(modifier.held(onHeld).size(height * (46f / 38f), height)) {
    if (talking) {
        val turns = rememberInfiniteTransition()
        Bubble(burakBubble, turns.turn(0))
        Bubble(susiBubble, turns.turn(TURN_MS / 2))
    } else {
        Bubble(burakBubble, null)
        Bubble(susiBubble, null)
    }
}

/** The way to the speed page, only until A4. */
@Composable
fun Modifier.held(action: (() -> Unit)?): Modifier {
    if (action == null) return this
    val label = LocalCopy.current.speedTitle
    val now by rememberUpdatedState(action)
    return pointerInput(Unit) { detectTapGestures(onLongPress = { now() }) }
        .semantics {
            onLongClick(label) {
                now()
                true
            }
        }
}

/** Up and down again in the first 60 percent, then a rest. */
@Composable
private fun InfiniteTransition.turn(offset: Int) =
    animateFloat(
        0f,
        0f,
        infiniteRepeatable(
            keyframes {
                durationMillis = TURN_MS
                1f at TURN_MS * 3 / 10 using EaseInOut
                0f at TURN_MS * 6 / 10 using EaseInOut
            },
            initialStartOffset = StartOffset(offset),
        ),
    )

@Composable
private fun Bubble(
    bubble: ImageVector,
    turn: State<Float>?,
) = Image(
    bubble,
    contentDescription = null,
    Modifier.fillMaxSize().graphicsLayer {
        val up = turn?.value ?: 0f
        translationY = -2.5.dp.toPx() * up
        scaleX = 1 + 0.05f * up
        scaleY = scaleX
    },
)

/** The logo with the app's name. */
@Composable
fun Brand(
    height: Dp,
    talking: Boolean = false,
    onHeld: (() -> Unit)? = null,
) = Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    Logo(height, talking = talking, onHeld = onHeld)
    Text(LocalCopy.current.appName, style = Zweisam.type.brand)
}
