package com.hypergrapher.zweisam.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hypergrapher.zweisam.ui.Header
import com.hypergrapher.zweisam.ui.IconButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.Logo
import com.hypergrapher.zweisam.ui.Zweisam

/** Still without messages, they come with A2. While the logo's bubbles take turns, there is no connection yet. */
@Composable
fun ChatPage(
    live: Boolean,
    onSignOut: () -> Unit,
    onLogoHeld: () -> Unit,
) {
    val t = LocalCopy.current
    Column(Modifier.fillMaxSize().background(Zweisam.colors.background)) {
        Header(
            t.partner,
            start = { Logo(32.dp, Modifier.padding(start = 10.dp), onHeld = onLogoHeld) },
            subtitle = t.reading,
            // Only until A5, when the settings take this place.
            end = { IconButton(Icons.SignOut, t.signOut, onSignOut) },
        )
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            Column(
                Modifier.widthIn(max = 270.dp).semantics(mergeDescendants = true) {
                    if (!live) stateDescription = t.loading
                },
                Arrangement.spacedBy(8.dp),
                Alignment.CenterHorizontally,
            ) {
                Logo(56.dp, talking = !live)
                Text(t.emptyTitle, style = Zweisam.type.title, textAlign = TextAlign.Center)
                Text(t.emptyText, color = Zweisam.colors.mutedForeground, textAlign = TextAlign.Center)
            }
        }
    }
}
