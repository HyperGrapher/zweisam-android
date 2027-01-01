package com.hypergrapher.zweisam.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser

private val turquoise = Color(0x2E268296)
private val indigo = Color(0x2E6068BE)
private val sun = Color(0x1F465AA0)
private val ink = Color(0x11C8D2FF)

/** One drawing repeats after this many dp. */
private const val TILE = 300

private class Doodle(
    val at: Offset,
    val angle: Float,
    val middle: Offset,
    val path: Path,
)

private fun doodle(
    x: Float,
    y: Float,
    angle: Float,
    middleX: Float,
    middleY: Float,
    path: String,
) = Doodle(Offset(x, y), angle, Offset(middleX, middleY), PathParser().parsePathString(path).toPath())

/** The web app's `wallpaper.svg`: small things of the two, drawn with one line. */
private val doodles by lazy {
    listOf(
        // A tulip
        doodle(
            22f,
            20f,
            -12f,
            14f,
            20f,
            "M4 6c0 12 4 18 10 18s10-6 10-18l-5 6-5-9-5 9zM14 24v18M14 38c-2-6-7-8-10-8 1 6 5 9 10 8",
        ),
        // A tea glass on its saucer
        doodle(
            118f,
            18f,
            8f,
            16f,
            18f,
            "M7 8h18c0 7-4 8-4 13s3 6 3 11H8c0-5 3-6 3-11S7 15 7 8zM2 37h28M12 3c2-2 0-3 1-5M19 3c2-2 0-3 1-5",
        ),
        // A heart
        doodle(218f, 34f, 14f, 11f, 10f, "M11 19C3 13 1 10 1 6a5 5 0 0 1 10-1 5 5 0 0 1 10 1c0 4-2 7-10 13z"),
        // Two speech bubbles
        doodle(56f, 92f, -6f, 20f, 16f, "M13 24a11 11 0 1 1 7 1l-9 4zM27 31a11 11 0 1 0 2-20"),
        // A pretzel
        doodle(
            160f,
            90f,
            -10f,
            20f,
            16f,
            "M13 27C4 24 0 17 3 10s13-7 17 2c4-9 14-9 17-2s-1 14-10 17M13 27c-3-6 2-12 7-15M27 27c3-6-2-12-7-15M13 27l-4 5M27 27l4 5",
        ),
        // A star
        doodle(262f, 112f, 0f, 0f, 0f, "M9 0c1 6 3 8 9 9-6 1-8 3-9 9-1-6-3-8-9-9 6-1 8-3 9-9z"),
        // A letter
        doodle(14f, 172f, 10f, 17f, 12f, "M2 3h30v20H2zM2 4l15 11L32 4"),
        // A coffee cup
        doodle(
            104f,
            176f,
            -9f,
            16f,
            16f,
            "M4 12h22v10a9 9 0 0 1-9 9h-4a9 9 0 0 1-9-9zM26 15h2a5 5 0 0 1 0 10h-3M11 6c2-2-1-3 1-6M18 6c2-2-1-3 1-6",
        ),
        // A moon
        doodle(208f, 172f, -18f, 12f, 12f, "M19 19A11 11 0 1 1 15 2a9 9 0 0 0 4 17z"),
        // Waves of the sea
        doodle(40f, 252f, 0f, 0f, 0f, "M0 6c6-7 11-7 17 0s11 7 17 0 11-7 17 0M7 16c5-6 9-6 14 0s9 6 14 0"),
        // A small heart
        doodle(146f, 256f, -16f, 7f, 6f, "M7 12C2 8 1 6 1 4a3 3 0 0 1 6-1 3 3 0 0 1 6 1c0 2-1 4-6 8z"),
        // A flower
        doodle(
            232f,
            244f,
            0f,
            0f,
            0f,
            "M12 8a4 4 0 1 1 0 8 4 4 0 0 1 0-8zM12 8C8 0 16 0 12 8M16 12c8-4 8 4 0 0M12 16c4 8-4 8 0 0M8 12c-8 4-8-4 0 0",
        ),
    )
}

private val dots =
    listOf(
        Offset(84f, 40f),
        Offset(186f, 62f),
        Offset(282f, 58f),
        Offset(30f, 118f),
        Offset(128f, 138f),
        Offset(236f, 140f),
        Offset(70f, 210f),
        Offset(178f, 228f),
        Offset(286f, 212f),
        Offset(112f, 284f),
        Offset(280f, 288f),
    )

/**
 * What everything else lies on: light in both colours and small drawings. It stands still while the page moves, so it
 * is painted once into a layer of its own, and scrolling only has to copy it.
 */
@Composable
fun Wallpaper(
    alignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) = Box(Modifier.fillMaxSize(), alignment) {
    val background = Zweisam.colors.background
    Spacer(
        Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind {
                drawRect(background)
                aura(sun, Offset(0.1f, 1f), Size(1.3f, 0.6f), 0.65f)
                aura(indigo, Offset(1f, 0.42f), Size(1.1f, 0.65f), 0.62f)
                aura(turquoise, Offset.Zero, Size(1.2f, 0.7f), 0.62f)
                drawDoodles()
            },
    )
    content()
}

/** An ellipse of light around [center] with the radii [reach], both as a share of the page. */
private fun DrawScope.aura(
    color: Color,
    center: Offset,
    reach: Size,
    end: Float,
) {
    val middle = Offset(center.x * size.width, center.y * size.height)
    val radius = reach.width * size.width * end
    val flat = reach.height * size.height / (reach.width * size.width)
    val light = Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), middle, radius)
    withTransform({ scale(1f, flat, middle) }) {
        drawCircle(light, radius, middle)
    }
}

private fun DrawScope.drawDoodles() {
    val line = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val unit = density
    val tile = TILE * unit
    for (top in 0..(size.height / tile).toInt()) {
        for (left in 0..(size.width / tile).toInt()) {
            withTransform({
                translate(left * tile, top * tile)
                scale(unit, unit, Offset.Zero)
            }) {
                for (doodle in doodles) {
                    withTransform({
                        translate(doodle.at.x, doodle.at.y)
                        rotate(doodle.angle, doodle.middle)
                    }) { drawPath(doodle.path, ink, style = line) }
                }
                for (dot in dots) drawCircle(ink, 1.5f, dot)
            }
        }
    }
}
