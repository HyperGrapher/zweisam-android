package com.hypergrapher.zweisam.signin

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.SignInAnswer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SignInViewModelTest {
    private var answer: SignInAnswer = SignInAnswer.Locked
    private var asked = 0
    private var full = false
    private val model by lazy {
        SignInViewModel(
            { _, _ ->
                asked++
                answer
            },
            { _, _ -> if (full) throw IOException() },
        ).apply {
            email.setTextAndPlaceCursorAtEnd("burak@example.com")
            password.setTextAndPlaceCursorAtEnd("sample-only")
        }
    }

    @Before fun before() = Dispatchers.setMain(StandardTestDispatcher())

    @After fun after() = Dispatchers.resetMain()

    @Test
    fun `a pause ends after 15 minutes or with another email`() =
        runTest {
            model.signIn()
            runCurrent()
            assertTrue(model.state.locked)
            model.signIn()
            runCurrent()
            assertEquals(1, asked)
            advanceTimeBy(15 * 60_000L + 1)
            assertFalse(model.state.locked)

            model.signIn()
            runCurrent()
            assertTrue(model.state.locked)
            model.email.setTextAndPlaceCursorAtEnd("susi@example.com")
            Snapshot.sendApplyNotifications()
            runCurrent()
            assertFalse(model.state.locked)
        }

    @Test
    fun `keeps no password after signing in, and says when the session can't be kept`() =
        runTest {
            answer = SignInAnswer.Welcome(Person.Burak, "session")
            full = true
            model.signIn()
            runCurrent()
            assertEquals(SignInState(problem = SignInProblem.Failed), model.state)
            full = false
            model.signIn()
            runCurrent()
            assertEquals(SignInState(), model.state)
            assertEquals("", model.password.text.toString())
        }
}
