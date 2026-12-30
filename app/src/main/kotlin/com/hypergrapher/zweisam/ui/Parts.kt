package com.hypergrapher.zweisam.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One of two, such as the translator. [name] says what is being chosen. */
@Composable
fun SwitchOfTwo(
    name: String,
    first: String,
    second: String,
    firstChosen: Boolean,
    /** The one that can't be chosen, if any. */
    firstBlocked: Boolean = false,
    secondBlocked: Boolean = false,
    onChoose: (first: Boolean) -> Unit,
) = Row(
    Modifier
        .clip(RoundedCornerShape(12.dp))
        .background(Zweisam.colors.muted)
        .padding(3.dp)
        .selectableGroup()
        .semantics { contentDescription = name },
) {
    Choice(first, firstChosen, firstBlocked) { onChoose(true) }
    Choice(second, !firstChosen, secondBlocked) { onChoose(false) }
}

@Composable
private fun Choice(
    text: String,
    chosen: Boolean,
    blocked: Boolean,
    onClick: () -> Unit,
) = Box(
    Modifier
        .alpha(if (blocked) 0.45f else 1f)
        .clip(RoundedCornerShape(9.dp))
        .background(if (chosen) Zweisam.colors.card else Color.Transparent)
        .selectable(chosen, enabled = !blocked, role = Role.RadioButton, onClick = onClick)
        .heightIn(min = 42.dp)
        .padding(horizontal = 13.dp),
    contentAlignment = Alignment.Center,
) {
    Text(
        text,
        color = if (chosen) Zweisam.colors.foreground else Zweisam.colors.mutedForeground,
        style = Zweisam.type.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
    )
}

/** A list with a border, as in the settings. */
@Composable
fun Rows(vararg rows: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Zweisam.colors.card)
            .border(1.dp, Zweisam.colors.border, shape),
    ) {
        rows.forEachIndexed { index, row ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Zweisam.colors.border))
            row()
        }
    }
}

@Composable
fun ListRow(
    title: String,
    text: String? = null,
    onClick: (() -> Unit)? = null,
    /** For a row that is a switch, where it stands. */
    switched: Boolean? = null,
    end: @Composable RowScope.() -> Unit = {},
) = Row(
    Modifier
        .fillMaxWidth()
        .then(
            when {
                onClick == null -> Modifier
                switched == null -> Modifier.clickable(role = Role.Button, onClick = onClick)
                else -> Modifier.toggleable(switched, role = Role.Switch) { onClick() }
            },
        ).heightIn(min = 56.dp)
        .padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    Column(Modifier.weight(1f)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        if (text != null) {
            Text(
                text,
                color = Zweisam.colors.mutedForeground,
                style = Zweisam.type.body.copy(fontSize = 14.sp, lineHeight = 20.3.sp),
            )
        }
    }
    end()
}

/** What just happened, for a moment. */
@Composable
fun Toast(
    text: String,
    icon: ImageVector? = null,
) = Row(
    Modifier
        .clip(RoundedCornerShape(12.dp))
        .background(Zweisam.colors.foreground)
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    val color = Zweisam.colors.background
    if (icon != null) DecorativeIcon(icon, 18.dp, color)
    Text(text, color = color, style = Zweisam.type.small.copy(fontWeight = FontWeight.SemiBold))
}

/** Comes up from below, over everything else. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(
    title: String,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) = ModalBottomSheet(
    onClose,
    sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    shape = sheetShape,
    containerColor = Zweisam.colors.card,
    contentColor = Zweisam.colors.foreground,
    scrimColor = Color(0x730A141E),
    dragHandle = null,
) { SheetContent(title, content) }

val sheetShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

@Composable
fun SheetContent(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    // With the keyboard up, what doesn't fit is scrolled to.
    Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 18.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
) {
    Text(title, Modifier.semantics { heading() }, style = Zweisam.type.title)
    content()
}
