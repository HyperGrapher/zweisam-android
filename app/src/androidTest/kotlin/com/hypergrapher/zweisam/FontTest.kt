package com.hypergrapher.zweisam

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.width
import com.hypergrapher.zweisam.ui.ButtonWeight
import com.hypergrapher.zweisam.ui.ZweisamTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Android 8 is the first version that can use one font file for all weights. */
class FontTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun everyWeightIsItsOwn() {
        // The same letters, and spaces to tell them apart. Bolder letters of this font are wider.
        val weights = listOf(FontWeight.Normal, FontWeight.SemiBold, ButtonWeight, FontWeight.Bold)
        rule.setContent {
            ZweisamTheme {
                Column {
                    weights.forEachIndexed {
                        i,
                        weight,
                        ->
                        Text("$i ığüşöç hamburg", fontWeight = weight, softWrap = false)
                    }
                }
            }
        }
        val widths =
            weights.indices.map {
                rule
                    .onNodeWithText("$it ığüşöç hamburg")
                    .getUnclippedBoundsInRoot()
                    .width.value
            }
        assertEquals("$widths", weights.size, widths.distinct().size)
    }
}
