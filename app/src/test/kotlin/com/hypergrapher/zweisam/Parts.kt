package com.hypergrapher.zweisam

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.hypergrapher.zweisam.ui.DecorativeIcon
import com.hypergrapher.zweisam.ui.EmailField
import com.hypergrapher.zweisam.ui.GhostButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.ListRow
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.Page
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.Rows
import com.hypergrapher.zweisam.ui.SheetContent
import com.hypergrapher.zweisam.ui.SwitchOfTwo
import com.hypergrapher.zweisam.ui.Toast
import com.hypergrapher.zweisam.ui.WarnNote
import com.hypergrapher.zweisam.ui.Zweisam
import com.hypergrapher.zweisam.ui.sheetShape

/** Every shared part once, for one picture. */
@Composable
fun Parts() {
    val t = LocalCopy.current
    Box(Modifier.fillMaxSize()) {
        Page(t.settings, {}) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                SwitchOfTwo(t.engine, "Gemma", "DeepL", firstChosen = true) {}
                GhostButton(t.undo, {})
            }
            Rows(
                { ListRow(t.names, onClick = {}) { DecorativeIcon(Icons.Next) } },
                { ListRow("Gemma", t.score(41, 3)) },
            )
            WarnNote(t.offline)
            Toast(t.copied, Icons.Check)
        }
        Column(Modifier.align(Alignment.BottomCenter).clip(sheetShape).background(Zweisam.colors.card)) {
            SheetContent(t.unsentLost) {
                EmailField(rememberTextFieldState("burak@example.com"), t.email)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineButton(t.cancel, {})
                    PrimaryButton(t.signOut, {}, Modifier.weight(1f))
                }
            }
        }
    }
}
