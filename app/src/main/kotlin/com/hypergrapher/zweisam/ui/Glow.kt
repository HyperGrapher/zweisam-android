package com.hypergrapher.zweisam.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import kotlin.math.hypot

/** The background with both colours from two corners. [strength] is how much of them there is. */
@Composable
fun Modifier.glow(strength: Float = 1f): Modifier {
    val colors = Zweisam.colors
    return drawBehind {
        drawRect(colors.background)
        val reach = 0.58f * hypot(size.width, size.height)
        for ((color, corner) in listOf(
            colors.turquoisePale to Offset.Zero,
            colors.tulipPale to Offset(size.width, size.height),
        )) {
            drawRect(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), corner, reach), alpha = strength)
        }
    }
}
