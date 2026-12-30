package com.hypergrapher.zweisam

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.core.graphics.createBitmap
import com.github.takahirom.roborazzi.captureRoboImage
import com.hypergrapher.zweisam.backend.Characters
import com.hypergrapher.zweisam.backend.Phrase
import com.hypergrapher.zweisam.backend.Score
import com.hypergrapher.zweisam.backend.Summary
import com.hypergrapher.zweisam.dock.Engine
import com.hypergrapher.zweisam.notify.NotifyQuestion
import com.hypergrapher.zweisam.settings.NamesPage
import com.hypergrapher.zweisam.settings.Notify
import com.hypergrapher.zweisam.settings.PhotoPage
import com.hypergrapher.zweisam.settings.SettingsEvents
import com.hypergrapher.zweisam.settings.SettingsPage
import com.hypergrapher.zweisam.settings.SettingsState
import com.hypergrapher.zweisam.settings.WordForm
import com.hypergrapher.zweisam.speech.SpeedRow
import com.hypergrapher.zweisam.ui.SheetContent
import com.hypergrapher.zweisam.ui.Zweisam
import com.hypergrapher.zweisam.ui.ZweisamTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The settings, names and photo pages at the size of the S7 Edge. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class SettingsScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val words =
        listOf(
            Phrase("aşkım", "mein Schatz", "Sadece Susi için"),
            Phrase("canım", "Liebling"),
            Phrase("Çukurova", "Çukurova"),
            Phrase("Susi", "Susi"),
        )
    private val state =
        SettingsState(
            Engine.Gemma,
            Summary(Score(18.0, 3.0), Score(15.0, 2.0), Characters(12480.0, 1_000_000.0)),
            phrases = words,
        )

    @Test fun settings() =
        shoot("settings") {
            SettingsPage(state, Person.Burak, SpeedRow.Idle(1.4), "0.1.12", SettingsEvents(), Notify(on = true))
        }

    /** The whole page is longer than the screen. */
    @Config(qualifiers = "w360dp-h900dp-xhdpi")
    @Test
    fun settingsWhole() =
        shoot("settings-whole") {
            SettingsPage(state, Person.Burak, SpeedRow.Idle(1.4), "0.1.12", SettingsEvents(), Notify(on = true))
        }

    @Config(qualifiers = "w360dp-h900dp-xhdpi")
    @Test
    fun settingsNotifyOff() =
        shoot("settings-notify-off") {
            SettingsPage(state, Person.Burak, SpeedRow.Idle(1.4), "0.1.12", SettingsEvents(), Notify(false, true))
        }

    @Test fun notifyAsk() =
        shoot("notify-ask") {
            Surface(color = Zweisam.colors.card, contentColor = Zweisam.colors.foreground) {
                SheetContent("Yeni mesaj gelince haber verelim mi?") { NotifyQuestion {} }
            }
        }

    @Test fun names() = shoot("names") { NamesPage(words, {}, {}) }

    @Test fun namesEmpty() = shoot("names-empty") { NamesPage(emptyList(), {}, {}) }

    @Test fun nameEdit() =
        shoot("names-edit") {
            Surface(color = Zweisam.colors.card, contentColor = Zweisam.colors.foreground) {
                SheetContent("İsimler ve sözler") { WordForm(words[0], { _, _, _ -> }, {}, {}) }
            }
        }

    @Test fun photo() =
        shoot("photo") {
            val picture = createBitmap(600, 800)
            picture.eraseColor(0xFF7A8B99.toInt())
            PhotoPage(picture, false, {}, {})
        }

    private fun shoot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        rule.setContent { ZweisamTheme { content() } }
        rule.onRoot().captureRoboImage("screenshots/$name.png")
    }
}
