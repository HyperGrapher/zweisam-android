package com.hypergrapher.zweisam.ui

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val COPIED_MS = 2000L

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
) = ZweisamButton(text, onClick, primary = true, modifier, icon, enabled, busy)

/** Only text in the person's colour. */
@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    /** In red, for what throws something away. */
    destructive: Boolean = false,
) = TextButton(
    onClick,
    modifier.heightIn(min = 48.dp),
    shape = CircleShape,
    colors =
        ButtonDefaults.textButtonColors(
            contentColor = if (destructive) Zweisam.colors.destructive else Zweisam.colors.primary,
        ),
    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
) {
    if (icon != null) {
        DecorativeIcon(icon)
        Spacer(Modifier.width(8.dp))
    }
    Text(text, style = Zweisam.type.small.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
}

/** [name] is for a screen reader. */
@Composable
fun IconButton(
    icon: ImageVector,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Zweisam.colors.foreground,
    enabled: Boolean = true,
) = IconButton(
    onClick,
    modifier.size(48.dp),
    enabled,
    colors =
        IconButtonDefaults.iconButtonColors(
            contentColor = color,
            disabledContentColor = color.copy(alpha = 0.65f),
        ),
) {
    Icon(icon, name, Modifier.size(22.dp))
}

@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) = ZweisamButton(text, onClick, primary = false, modifier, icon)

@Composable
private fun ZweisamButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean,
    modifier: Modifier,
    icon: ImageVector?,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    val colors = Zweisam.colors
    Button(
        onClick,
        modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled && !busy) 1f else 0.65f)
            .then(if (primary) Modifier.background(colors.mine.fill, CircleShape) else Modifier),
        enabled = enabled && !busy,
        shape = CircleShape,
        colors =
            if (primary) {
                ButtonDefaults.buttonColors(Color.Transparent, colors.onFill, Color.Transparent, colors.onFill)
            } else {
                ButtonDefaults.buttonColors(colors.card, colors.foreground, colors.card, colors.foreground)
            },
        elevation = null,
        border = if (primary) null else BorderStroke(1.dp, colors.border),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(
                Modifier.size(20.dp).clearAndSetSemantics {},
                color = LocalContentColor.current,
                strokeWidth = 3.dp,
                trackColor = LocalContentColor.current.copy(alpha = 0.35f),
                strokeCap = StrokeCap.Butt,
                gapSize = 0.dp,
            )
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            DecorativeIcon(icon)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Zweisam.type.button, textAlign = TextAlign.Center)
    }
}

/** Copies and says so on the button, because Android 8 says nothing. */
@Composable
fun CopyButton(
    text: String,
    content: () -> String,
    primary: Boolean,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copies by remember { mutableIntStateOf(0) }
    LaunchedEffect(copies) {
        if (copies > 0) {
            delay(COPIED_MS)
            copies = 0
        }
    }
    val copied = copies > 0
    ZweisamButton(
        if (copied) LocalCopy.current.copied else text,
        onClick = {
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Zweisam", content())))
                copies++
            }
        },
        primary,
        modifier.semantics { if (copied) liveRegion = LiveRegionMode.Polite },
        if (copied) Icons.Check else Icons.Copy,
    )
}
