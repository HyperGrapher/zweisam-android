package com.hypergrapher.zweisam.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.hypergrapher.zweisam.ui.DecorativeIcon
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.Zweisam

/** One line of the menu. [checked] is null where there is nothing to check. */
class MenuLine(
    val icon: ImageVector,
    val name: String,
    val checked: Boolean?,
    val choose: () -> Unit,
)

/**
 * Below its bubble, or above if there is no room. In a tall one at the [finger].
 *
 * The two groups have a line between them: copying, and on received messages the ratings.
 */
@Composable
fun MessageMenu(
    received: Boolean,
    finger: Int?,
    groups: List<List<MenuLine>>,
    onClose: () -> Unit,
) {
    val (gap, margin) = with(LocalDensity.current) { 10.dp.roundToPx() to 12.dp.roundToPx() }
    val place = remember(received, finger, gap, margin) { Beside(received, finger, gap, margin) }
    val shape = RoundedCornerShape(20.dp)
    Popup(place, onClose, PopupProperties(focusable = true)) {
        val shown = remember { Animatable(0f) }
        LaunchedEffect(Unit) { shown.animateTo(1f, tween(160)) }
        Column(
            Modifier
                .graphicsLayer {
                    alpha = shown.value
                    scaleX = 0.92f + 0.08f * shown.value
                    scaleY = scaleX
                }.width(260.dp)
                .shadow(12.dp, shape)
                .clip(shape)
                .background(Zweisam.colors.popover)
                .border(1.dp, Zweisam.colors.border, shape)
                .verticalScroll(rememberScrollState())
                .padding(6.dp),
        ) {
            groups.forEachIndexed { index, lines ->
                if (index > 0) {
                    Box(
                        Modifier
                            .padding(vertical = 6.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Zweisam.colors.border),
                    )
                }
                for (line in lines) {
                    Line(line) {
                        line.choose()
                        onClose()
                    }
                }
            }
        }
    }
}

@Composable
private fun Line(
    line: MenuLine,
    onClick: () -> Unit,
) = Row(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .semantics { if (line.checked != null) selected = line.checked }
        .heightIn(min = 46.dp)
        .padding(horizontal = 12.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    DecorativeIcon(line.icon)
    Text(line.name, Modifier.weight(1f), fontWeight = FontWeight(550))
    if (line.checked == true) DecorativeIcon(Icons.Check, 18.dp, Zweisam.colors.primary)
}

private class Beside(
    private val atStart: Boolean,
    private val finger: Int?,
    private val gap: Int,
    private val margin: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = if (atStart) anchorBounds.left else anchorBounds.right - popupContentSize.width
        val below = (finger?.let { anchorBounds.top + it } ?: anchorBounds.bottom) + gap
        val above = (finger?.let { anchorBounds.top + it } ?: anchorBounds.top) - gap - popupContentSize.height
        val lowest = windowSize.height - popupContentSize.height - margin
        return IntOffset(
            x.coerceAtMost(windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin),
            (if (below <= lowest) below else above).coerceAtMost(lowest).coerceAtLeast(margin),
        )
    }
}
