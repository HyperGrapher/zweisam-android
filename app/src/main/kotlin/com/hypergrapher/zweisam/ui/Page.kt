package com.hypergrapher.zweisam.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

private val sides = WindowInsetsSides.Horizontal
private val headerShape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)

/** The bar at the top: something before the title, the title, and what else fits behind it. */
@Composable
fun Header(
    title: String,
    start: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    end: @Composable () -> Unit = {},
) = Box(
    modifier
        // Over what scrolls below it, so its shadow falls on that.
        .zIndex(1f)
        .fillMaxWidth()
        .shadow(8.dp, headerShape)
        .background(Zweisam.colors.card),
) {
    Row(
        Modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(sides + WindowInsetsSides.Top))
            .heightIn(min = 64.dp)
            .padding(start = 6.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        start()
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(title, style = Zweisam.type.pageTitle)
            if (subtitle != null) {
                Text(
                    subtitle,
                    color = Zweisam.colors.mutedForeground,
                    style =
                        Zweisam.type.pageTitle.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 16.2.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                )
            }
        }
        end()
    }
}

/** A page over the conversation: title, back button, and below it what scrolls. */
@Composable
fun Page(
    title: String,
    onBack: () -> Unit,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = Wallpaper {
    Column(Modifier.fillMaxSize()) {
        Header(title, start = { IconButton(Icons.Back, LocalCopy.current.back, onBack) }, end = action)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(sides + WindowInsetsSides.Bottom))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            content = content,
        )
    }
}

/** What went wrong, read out at once. */
@Composable
fun Problem(
    title: String,
    text: String? = null,
) = Note(Zweisam.colors.destructiveTint, LiveRegionMode.Assertive) {
    val style = Zweisam.type.small.copy(color = Zweisam.colors.destructive)
    Text(title, style = style.copy(fontWeight = FontWeight.Bold))
    if (text != null) Text(text, style = style)
}

/** One plain sentence about what went wrong. */
@Composable
fun ProblemNote(text: String) =
    Note(Zweisam.colors.destructiveTint, LiveRegionMode.Assertive) {
        Text(text, color = Zweisam.colors.destructive, style = Zweisam.type.small)
    }

/** Something to know, but nothing is broken. */
@Composable
fun WarnNote(text: String) =
    Note(Zweisam.colors.warnTint, LiveRegionMode.Polite) {
        Text(text, color = Zweisam.colors.warnInk, style = Zweisam.type.small)
    }

@Composable
private fun Note(
    background: Color,
    urgency: LiveRegionMode,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(background)
        .padding(horizontal = 14.dp, vertical = 12.dp)
        .semantics(mergeDescendants = true) { liveRegion = urgency },
    content = content,
)

/** From 0 to 1. */
@Composable
fun ProgressBar(
    share: Float,
    label: String,
) = Box(
    Modifier
        .fillMaxWidth()
        .height(10.dp)
        .clip(RoundedCornerShape(5.dp))
        .background(Zweisam.colors.muted)
        .semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(share.coerceIn(0f, 1f), 0f..1f)
        },
) {
    Box(
        Modifier
            .fillMaxWidth(share.coerceIn(0f, 1f))
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Zweisam.colors.mine.bar),
    )
}
