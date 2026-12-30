package com.hypergrapher.zweisam.ui

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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
) = ZweisamButton(text, onClick, primary = true, modifier, icon)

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
) {
    val colors = Zweisam.colors
    Button(
        onClick,
        modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors =
            if (primary) {
                ButtonDefaults.buttonColors(colors.primary, colors.onPrimary)
            } else {
                ButtonDefaults.buttonColors(colors.card, colors.foreground)
            },
        elevation = null,
        border = if (primary) null else BorderStroke(1.dp, colors.border),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
    ) {
        if (icon != null) {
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
