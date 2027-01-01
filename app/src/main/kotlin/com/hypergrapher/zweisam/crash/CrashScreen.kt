package com.hypergrapher.zweisam.crash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hypergrapher.zweisam.ui.CopyButton
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.Zweisam

@Composable
fun CrashScreen(
    report: String,
    onClose: () -> Unit,
) {
    val t = LocalCopy.current
    Column(
        Modifier
            .fillMaxSize()
            .background(Zweisam.colors.background)
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            t.crashed,
            Modifier.padding(top = 10.dp).semantics { heading() },
            style = Zweisam.type.body.copy(fontSize = 20.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold),
        )
        Text(t.crashedText, color = Zweisam.colors.mutedForeground)
        // Only the details scroll, so the buttons stay where they are.
        SelectionContainer(
            Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Zweisam.colors.muted)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                report,
                Modifier.padding(12.dp),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                lineHeight = 18.75.sp,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton(t.close, onClose)
            CopyButton(t.copyDetails, { report }, primary = true, Modifier.weight(1f))
        }
    }
}
