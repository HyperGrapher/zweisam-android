package com.hypergrapher.zweisam.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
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
) = Icon(icon, contentDescription = null, Modifier.size(size))

private val turquoise = SolidColor(Color(0xFF0B6E79))
private val tulip = SolidColor(Color(0xFFBF3C2C))

private val logo =
    ImageVector
        .Builder(defaultWidth = 46.dp, defaultHeight = 38.dp, viewportWidth = 46f, viewportHeight = 38f)
        .addGroup(translationX = -2f, translationY = -2f)
        .addPath(
            addPathNodes("M10.8 28.3A13 13 0 1 1 19 29.9L10 35z"),
            fill = turquoise,
            stroke = turquoise,
            strokeLineWidth = 2f,
            strokeLineJoin = StrokeJoin.Round,
        ).addPath(
            addPathNodes("M39.2 31.3A13 13 0 1 0 31 32.9L40 38z"),
            fill = tulip,
            fillAlpha = 0.88f,
            stroke = tulip,
            strokeAlpha = 0.88f,
            strokeLineWidth = 2f,
            strokeLineJoin = StrokeJoin.Round,
        ).clearGroup()
        .build()

/** Two speech bubbles, Burak's and Susi's. */
@Composable
fun Logo(height: Dp) = Image(logo, contentDescription = null, Modifier.size(height * (46f / 38f), height))
