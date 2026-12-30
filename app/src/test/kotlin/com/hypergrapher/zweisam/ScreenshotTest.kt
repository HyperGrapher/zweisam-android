package com.hypergrapher.zweisam

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.hypergrapher.zweisam.asr.Attempt
import com.hypergrapher.zweisam.asr.SpeedTest
import com.hypergrapher.zweisam.chat.ChatScreen
import com.hypergrapher.zweisam.chat.ChatState
import com.hypergrapher.zweisam.crash.CrashScreen
import com.hypergrapher.zweisam.signin.SignInProblem
import com.hypergrapher.zweisam.signin.SignInScreen
import com.hypergrapher.zweisam.signin.SignInState
import com.hypergrapher.zweisam.speech.SpeedScreen
import com.hypergrapher.zweisam.speech.SpeedState
import com.hypergrapher.zweisam.speech.SpeedState.Step
import com.hypergrapher.zweisam.speech.SpeedState.Voice
import com.hypergrapher.zweisam.ui.ZweisamTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone

/** The screens of the mockups at the size of the S7 Edge, without the phone's status bar. Pictures are in `app/screenshots`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class ScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    /** Times are shown in the phone's time zone, so the pictures need a fixed one. */
    @Before
    fun zone() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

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

    @Test fun signIn() = shoot("sign-in") { SignIn(SignInState()) }

    @Test fun signInBusy() = shoot("sign-in-busy") { SignIn(SignInState(busy = true)) }

    @Test fun signInWrong() = shoot("sign-in-wrong") { SignIn(SignInState(problem = SignInProblem.Wrong)) }

    @Test fun signInLocked() = shoot("sign-in-locked") { SignIn(SignInState(problem = SignInProblem.Locked)) }

    /** The room that the S7 Edge leaves above its keyboard. */
    @Test fun signInKeyboard() =
        shoot("sign-in-keyboard") {
            Box(
                Modifier.height(386.dp),
            ) { SignIn(SignInState(problem = SignInProblem.Wrong, wrongTries = 1), compact = true) }
        }

    @Test fun chat() = shoot("chat") { Chat(ChatState(TALK, live = true)) }

    @Test fun chatOffline() = shoot("chat-offline") { Chat(ChatState(TALK.take(2), offline = true)) }

    @Test fun chatUnread() =
        shoot("chat-unread") {
            Chat(ChatState(TALK.map { if (it.author == "susi") it.copy(readAt = null) else it }, live = true))
        }

    @Test fun chatLoading() = shoot("chat-loading") { Chat(ChatState(loading = true)) }

    @Test fun chatEmpty() = shoot("chat-empty") { Chat(ChatState(live = true)) }

    @Test fun chatWaiting() = shoot("chat-waiting") { Chat(ChatState(TALK, offline = true), waiting = setOf("m4")) }

    @Test fun chatLong() = shoot("chat-long") { Chat(ChatState(LONG, live = true)) }

    @Test fun chatLongOpen() =
        shoot(
            "chat-long-open",
        ) { Chat(ChatState(LONG, live = true), opened = mutableSetOf("m9")) }

    /** The menu is a window of its own, so this takes the whole screen. */
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun chatMenu() {
        rule.setContent { ZweisamTheme { Chat(ChatState(TALK.drop(1), live = true)) } }
        rule.onNodeWithText("Hava aydınlanınca fotoğraf çekerim.", substring = true).performClick()
        rule.waitForIdle()
        captureScreenRoboImage("screenshots/chat-menu.png")
    }

    @Composable
    private fun Chat(
        state: ChatState,
        opened: MutableSet<String> = mutableSetOf(),
        waiting: Set<String> = emptySet(),
    ) = ChatScreen(state, Person.Burak, TODAY, opened, waiting = waiting)

    @Test fun parts() = shoot("parts") { Parts() }

    @Composable
    private fun SignIn(
        state: SignInState,
        compact: Boolean = false,
    ) = SignInScreen(
        state,
        rememberTextFieldState("burak@example.com"),
        rememberTextFieldState("sample-only"),
        onSignIn = {},
        compact = compact,
    )

    private fun shoot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        rule.setContent { ZweisamTheme { content() } }
        rule.onRoot().captureRoboImage("screenshots/$name.png")
    }
}
