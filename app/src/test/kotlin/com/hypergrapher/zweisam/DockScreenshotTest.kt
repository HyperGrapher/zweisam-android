package com.hypergrapher.zweisam

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.hypergrapher.zweisam.backend.Progress
import com.hypergrapher.zweisam.chat.ChatScreen
import com.hypergrapher.zweisam.chat.ChatState
import com.hypergrapher.zweisam.chat.DockUi
import com.hypergrapher.zweisam.chat.Losing
import com.hypergrapher.zweisam.dock.CheckBack
import com.hypergrapher.zweisam.dock.DockState
import com.hypergrapher.zweisam.dock.Engine
import com.hypergrapher.zweisam.dock.Mode
import com.hypergrapher.zweisam.speech.SpeechState
import com.hypergrapher.zweisam.speech.SpeechState.Download.Step
import com.hypergrapher.zweisam.speech.SpeechState.Problem.What
import com.hypergrapher.zweisam.ui.SheetContent
import com.hypergrapher.zweisam.ui.Zweisam
import com.hypergrapher.zweisam.ui.ZweisamTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone

private const val TEXT = "Yarın sabah erken kalkıp pazara gideceğim. Sen de gelir misin?"
private const val GERMAN = "Ich stehe morgen früh auf und gehe auf den Markt. Kommst du auch mit?"
private const val DEEPL = "Morgen früh stehe ich auf und gehe zum Markt. Kommst du auch?"

/** The room that the S7 Edge leaves above its keyboard. */
private const val ABOVE_KEYBOARD = 386

/** Every state of the dock in the mockups, at the size of the S7 Edge. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class DockScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Before
    fun zone() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    private val typing = DockState(Mode.Typing, TEXT)
    private val preview =
        DockState(Mode.Preview, TEXT, results = mapOf(Engine.Gemma to GERMAN, Engine.DeepL to DEEPL))
    private val long = "Bu sabah bahçeye çıktım, hava çok güzeldi ve aklıma sen geldin. ".repeat(9).trim()
    private val longGerman = "Heute Morgen war ich im Garten, das Wetter war schön und ich dachte an dich. ".repeat(9)

    @Test fun idle() = shoot("dock-idle") { Chat(DockState()) }

    @Test fun idleDraft() = shoot("dock-idle-draft") { Chat(DockState(Mode.Idle, TEXT)) }

    @Test fun typing() = shoot("dock-typing") { Chat(typing) }

    @Test fun typingEmoji() = shoot("dock-typing-emoji") { Chat(DockState(Mode.Typing, "❤️❤️")) }

    @Test fun typingKeyboard() = shoot("dock-typing-keyboard") { Short { Chat(typing) } }

    @Test fun typingLong() = shoot("dock-typing-long") { Chat(DockState(Mode.Typing, long)) }

    @Test fun limit() = shoot("dock-limit") { Short { Chat(DockState(Mode.Typing, "uzun ".repeat(1700))) } }

    @Test fun editor() = shoot("dock-editor") { Chat(DockState(Mode.Typing, long, full = true)) }

    @Test fun editorKeyboard() =
        shoot(
            "dock-editor-keyboard",
        ) { Short { Chat(DockState(Mode.Typing, long, full = true)) } }

    @Test fun translating() =
        shoot("dock-translating") { Chat(DockState(Mode.Translating, TEXT, waiting = mapOf(Engine.Gemma to "1"))) }

    @Test fun translatingLong() =
        shoot("dock-translating-long") { Chat(DockState(Mode.Translating, long), Progress(2.0, 3.0)) }

    @Test fun preview() = shoot("dock-preview") { Chat(preview) }

    @Test fun previewDeepl() = shoot("dock-preview-deepl") { Chat(preview.copy(engine = Engine.DeepL)) }

    @Test fun previewLong() =
        shoot("dock-preview-long") {
            Chat(DockState(Mode.Preview, long, results = mapOf(Engine.Gemma to longGerman)))
        }

    @Test fun previewUsedUp() =
        shoot("dock-preview-used-up") { Chat(preview.copy(engine = Engine.DeepL, usedUp = Engine.Gemma)) }

    @Test fun checkBack() =
        shoot("dock-check-back") {
            Chat(preview.copy(checks = mapOf(Engine.Gemma to CheckBack.Done(TEXT))))
        }

    @Test fun compare() =
        shoot("dock-compare") {
            Chat(DockState(Mode.Compare, TEXT, results = preview.results))
        }

    @Test fun comparing() =
        shoot("dock-compare-waiting") {
            Chat(
                DockState(
                    Mode.Compare,
                    TEXT,
                    results = mapOf(Engine.Gemma to GERMAN),
                    waiting = mapOf(Engine.DeepL to "2"),
                ),
            )
        }

    @Test fun error() = shoot("dock-error") { Chat(DockState(Mode.Error, TEXT)) }

    @Test fun discarded() = shoot("dock-discarded") { Chat(DockState(), undo = {}) }

    @Test fun offline() =
        shoot("dock-offline") {
            Chat(DockState(), chat = ChatState(TALK, offline = true, waiting = setOf("m4")))
        }

    @Test fun signOutWaiting() =
        shoot("sign-out-waiting") {
            Surface(color = Zweisam.colors.card, contentColor = Zweisam.colors.foreground) {
                SheetContent("Çıkış yap") { Losing({}, {}) }
            }
        }

    private val levels =
        listOf(18, 40, 66, 34, 80, 100, 58, 30, 72, 92, 46, 24, 60, 84, 38, 20, 52, 76, 44, 22).map { it / 100f }

    private fun speaking(
        name: String,
        speech: SpeechState,
        dock: DockState = DockState(),
    ) = shoot(name) { Chat(dock, speech = speech) }

    @Test fun modelDownload() = speaking("speech-download", SpeechState.Download(16_000_000, 40_000_000, Step.Loading))

    @Test fun modelReady() = speaking("speech-ready", SpeechState.Download(40_000_000, 40_000_000, Step.Ready))

    @Test fun modelFailed() = speaking("speech-download-failed", SpeechState.Download(0, 40_000_000, Step.Failed))

    @Test fun recording() = speaking("speech-recording", SpeechState.Recording(6, levels))

    @Test fun recordingLast() = speaking("speech-recording-last", SpeechState.Recording(288, levels))

    @Test fun writing() = speaking("speech-writing", SpeechState.Writing(0f, 9f))

    @Test fun writingLong() = speaking("speech-writing-long", SpeechState.Writing(160f, 190f))

    @Test fun heard() = shoot("speech-heard") { Chat(typing.copy(voice = true)) }

    @Test fun nothingHeard() = speaking("speech-nothing", SpeechState.Problem(What.Nothing))

    @Test fun micBlocked() = speaking("speech-blocked", SpeechState.Problem(What.Blocked))

    @Test fun recovered() = speaking("speech-recovered", SpeechState.Recovered(130))

    @Test fun copied() {
        rule.setContent { ZweisamTheme { Chat(preview) } }
        rule.onNodeWithText("Kopyala").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("screenshots/dock-copied.png")
    }

    @Composable
    private fun Short(content: @Composable () -> Unit) = Box(Modifier.height(ABOVE_KEYBOARD.dp)) { content() }

    @Composable
    private fun Chat(
        dock: DockState,
        progress: Progress? = null,
        undo: (() -> Unit)? = null,
        chat: ChatState = ChatState(TALK, live = true),
        speech: SpeechState = SpeechState.Off,
    ) = ChatScreen(
        chat,
        Person.Burak,
        TODAY,
        mutableSetOf(),
        dock = DockUi(dock, TextFieldState(dock.text), progress, undo = undo, speech = speech),
    )

    private fun shoot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        rule.setContent { ZweisamTheme { content() } }
        rule.onRoot().captureRoboImage("screenshots/$name.png")
    }
}
