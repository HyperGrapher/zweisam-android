package com.hypergrapher.zweisam.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hypergrapher.zweisam.backend.Phrase
import com.hypergrapher.zweisam.ui.DecorativeIcon
import com.hypergrapher.zweisam.ui.GhostButton
import com.hypergrapher.zweisam.ui.IconButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LineField
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.Page
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.Rows
import com.hypergrapher.zweisam.ui.WarnNote
import com.hypergrapher.zweisam.ui.Zweisam

/** Names and words of both of us. [onOpen] gets null for a new one. */
@Composable
fun NamesPage(
    phrases: List<Phrase>?,
    onBack: () -> Unit,
    onOpen: (Phrase?) -> Unit,
) {
    val t = LocalCopy.current
    val full = (phrases?.size ?: 0) >= MAX_PHRASES
    Page(
        t.names,
        onBack,
        action = {
            if (!phrases.isNullOrEmpty() && !full) IconButton(Icons.Plus, t.add, { onOpen(null) })
        },
    ) {
        if (phrases?.isEmpty() == true) {
            Column(
                Modifier.fillMaxWidth().padding(top = 96.dp),
                Arrangement.spacedBy(8.dp),
                Alignment.CenterHorizontally,
            ) {
                Text(t.noNames, style = Zweisam.type.title, textAlign = TextAlign.Center)
                Text(
                    t.noNamesText,
                    Modifier.widthIn(max = 270.dp),
                    color = Zweisam.colors.mutedForeground,
                    textAlign = TextAlign.Center,
                )
                PrimaryButton(t.add, { onOpen(null) }, icon = Icons.Plus)
            }
            return@Page
        }
        Text(t.namesIntro, color = Zweisam.colors.mutedForeground)
        if (full) WarnNote(t.listFull)
        if (phrases == null) {
            Text(t.loading, color = Zweisam.colors.mutedForeground)
        } else {
            Rows(*phrases.map { phrase -> @Composable { Word(phrase) { onOpen(phrase) } } }.toTypedArray())
        }
    }
}

@Composable
private fun Word(
    phrase: Phrase,
    onClick: () -> Unit,
) = Row(
    Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 60.dp)
        .padding(horizontal = 14.dp, vertical = 10.dp),
    Arrangement.spacedBy(10.dp),
    Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(phrase.tr, fontWeight = FontWeight.SemiBold)
        Text(phrase.de, color = Zweisam.colors.mutedForeground, style = Zweisam.type.small)
        phrase.note?.let {
            Text(
                it,
                color = Zweisam.colors.mutedForeground,
                style = Zweisam.type.small.copy(fontStyle = FontStyle.Italic),
            )
        }
    }
    DecorativeIcon(Icons.Pen, 18.dp, Zweisam.colors.primary)
}

/** In the sheet: a new word, or [phrase] to change or delete. */
@Composable
fun WordForm(
    phrase: Phrase?,
    onSave: (tr: String, de: String, note: String) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    /** On its way to the server. */
    busy: Boolean = false,
) {
    val t = LocalCopy.current
    val tr = remember { TextFieldState(phrase?.tr.orEmpty()) }
    val de = remember { TextFieldState(phrase?.de.orEmpty()) }
    val note = remember { TextFieldState(phrase?.note.orEmpty()) }
    val complete = tr.text.isNotBlank() && de.text.isNotBlank()
    LineField(tr, t.turkish, "tr", MAX_PHRASE)
    LineField(de, t.german, "de", MAX_PHRASE)
    LineField(note, t.note, null, MAX_PHRASE)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        if (phrase != null) GhostButton(t.delete, onDelete, destructive = true)
        OutlineButton(t.cancel, onCancel)
        PrimaryButton(
            t.save,
            { onSave(tr.text.toString(), de.text.toString(), note.text.toString()) },
            Modifier.weight(1f),
            enabled = complete,
            busy = busy,
        )
    }
}

/** "Deleted", with a way back. */
@Composable
fun Deleted(onUndo: () -> Unit) {
    val t = LocalCopy.current
    Row(
        Modifier
            .clip(CircleShape)
            .background(Zweisam.colors.foreground)
            .padding(start = 16.dp, end = 4.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        val color = Zweisam.colors.background
        val style = Zweisam.type.small.copy(fontWeight = FontWeight.SemiBold)
        Text(t.wordDeleted, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = color, style = style)
        Box(
            Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onUndo)
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp),
            Alignment.Center,
        ) { Text(t.undo, color = color, style = style.copy(fontWeight = FontWeight.Bold)) }
    }
}
