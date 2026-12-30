package com.hypergrapher.zweisam

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.hypergrapher.zweisam.asr.Attempt
import com.hypergrapher.zweisam.asr.SpeedTest
import com.hypergrapher.zweisam.crash.CrashScreen
import com.hypergrapher.zweisam.speech.SpeedScreen
import com.hypergrapher.zweisam.speech.SpeedState
import com.hypergrapher.zweisam.speech.SpeedState.Step
import com.hypergrapher.zweisam.speech.SpeedState.Voice
import com.hypergrapher.zweisam.ui.ZweisamTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The screens of the mockups at the size of the S7 Edge, without the phone's status bar. Pictures are in `app/screenshots`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class ScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val numbers =
        SpeedTest.SETUPS.zip(listOf(4.1, 3.8, 2.7, 2.3, 2.6, 1.9)) { setup, seconds -> Attempt(setup, seconds * 1000) }
    private val spoken = Voice.Written("Yarın sabah erken kalkıp pazara gideceğim.", 10, 900)
    private val done = SpeedState(Step.Done, numbers, spoken)
    private val levels =
        listOf(18, 40, 66, 34, 80, 100, 58, 30, 72, 92, 46, 24, 60, 84, 38, 20, 52, 76, 44, 22).map { it / 100f }
    private val crash =
        """
        Zweisam 0.0-dev-pr3, SM-G935F, Android 8.0.0
        java.lang.NoSuchFieldError: No static field EPOCH of type Ljava/time/LocalDate;
          at com.hypergrapher.zweisam.chat.DaysKt.dayLabel(Days.kt:18)
          at com.hypergrapher.zweisam.chat.MessageListKt.MessageList(MessageList.kt:64)
        """.trimIndent()

    @Test fun speed() = shoot("speed") { SpeedScreen(done) }

    @Test fun speedListening() = shoot("speed-listening") { SpeedScreen(done.copy(voice = Voice.Listening(7, levels))) }

    @Test fun speedBlocked() = shoot("speed-blocked") { SpeedScreen(done.copy(voice = Voice.Blocked)) }

    @Test fun crash() = shoot("crash") { CrashScreen(crash) {} }

    private fun shoot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        rule.setContent { ZweisamTheme { content() } }
        rule.onRoot().captureRoboImage("screenshots/$name.png")
    }
}
