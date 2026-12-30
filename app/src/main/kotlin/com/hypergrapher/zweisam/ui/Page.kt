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

/** A header and below it a page that scrolls. */
@Composable
fun Page(
    title: String,
    start: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = Zweisam.colors
    val sides = WindowInsetsSides.Horizontal
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(colors.card)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(sides + WindowInsetsSides.Top))
                .heightIn(min = 65.dp)
                .padding(start = 6.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            start()
            Text(title, Modifier.weight(1f).semantics { heading() }, style = Zweisam.type.pageTitle)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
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
) = Column(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(Zweisam.colors.destructiveTint)
        .padding(horizontal = 14.dp, vertical = 12.dp)
        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
) {
    val style = Zweisam.type.body.copy(fontSize = 15.sp, lineHeight = 21.75.sp, color = Zweisam.colors.destructive)
    Text(title, style = style.copy(fontWeight = FontWeight.Bold))
    if (text != null) Text(text, style = style)
}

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
            .background(Zweisam.colors.primary),
    )
}
