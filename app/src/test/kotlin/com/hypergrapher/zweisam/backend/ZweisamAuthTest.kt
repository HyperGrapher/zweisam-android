package com.hypergrapher.zweisam.backend

import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.store.FakeSeal
import com.hypergrapher.zweisam.store.SessionStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.util.Base64

private const val MINUTE = 60_000L

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ZweisamAuthTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val sessions by lazy { SessionStore(folder.root, FakeSeal()) {} }
    private val online = MutableStateFlow(true)
    private val inFront = MutableStateFlow(true)
    private val asked = mutableListOf<String>()
    private val tokens = mutableListOf<String?>()

    /** Goes on while the phone sleeps, when the timers don't. */
    private var slept = 0L
    private var answer: () -> Grant = { Grant(Person.Burak, "token-${asked.size}") }

    private fun TestScope.auth() =
        ZweisamAuth(
            object : TokenApi {
                override suspend fun token(session: String): Grant {
                    asked += session
                    return answer()
                }
            },
            sessions,
            backgroundScope,
            online,
            inFront,
        ) { testScheduler.currentTime + slept }

    /** The store works on a real thread, so virtual time alone doesn't bring its answers. */
    private fun TestScope.settle() =
        repeat(20) {
            runCurrent()
            Thread.sleep(5)
        }

    private suspend fun TestScope.signedIn(): ZweisamAuth {
        sessions.signIn(Person.Burak, "first")
        return auth().also { assertTrue(it.loginFromCache(tokens::add).isSuccess) }
    }

    @Test
    fun `renews early and keeps a new session`() =
        runTest {
            answer = { Grant(Person.Burak, "token-${asked.size}", "second") }
            signedIn()
            assertEquals("second", sessions.read())
            advanceTimeBy(8 * MINUTE + 1)
            settle()
            assertEquals(listOf("first", "second"), asked)
            assertEquals(listOf<String?>("token-2"), tokens)
        }

    @Test
    fun `waits without a network and stays signed in`() =
        runTest {
            sessions.signIn(Person.Burak, "first")
            online.value = false
            answer = { throw IOException() }
            val login = backgroundScope.async { auth().loginFromCache(tokens::add) }
            settle()
            advanceTimeBy(10 * MINUTE)
            settle()
            assertFalse(login.isCompleted)
            assertNotNull(sessions.signedIn.value)
            answer = { Grant(Person.Burak, "token") }
            online.value = true
            repeat(3) {
                advanceTimeBy(MINUTE)
                settle()
            }
            assertTrue(login.await().isSuccess)
        }

    @Test
    fun `signs out when the web app says so`() =
        runTest {
            signedIn()
            answer = { throw SignedOut() }
            advanceTimeBy(8 * MINUTE + 1)
            settle()
            assertNull(sessions.signedIn.value)
            assertEquals(listOf<String?>(null), tokens)
        }

    @Test
    fun `asks for nothing in the background`() =
        runTest {
            signedIn()
            inFront.value = false
            advanceTimeBy(60 * MINUTE)
            settle()
            assertEquals(1, asked.size)
            inFront.value = true
            settle()
            assertEquals(2, asked.size)
        }

    private fun token(seconds: Long): String {
        val body = """{"iat":1000,"exp":${1000 + seconds}}"""
        return "a.${Base64.getUrlEncoder().withoutPadding().encodeToString(body.toByteArray())}.b"
    }

    @Test
    fun `a day-long token is renewed after a day, a short one before it ends`() {
        assertEquals(24 * 60 * MINUTE, renewAfter(token(25 * 60 * 60)))
        assertEquals(8 * MINUTE, renewAfter(token(600)))
        assertEquals(8 * MINUTE, renewAfter("not a token"))
    }

    @Test
    fun `after sleeping past it, the token is renewed as soon as somebody looks`() =
        runTest {
            answer = { Grant(Person.Burak, token(25 * 60 * 60)) }
            signedIn()
            inFront.value = false
            settle()
            slept = 25 * 60 * MINUTE
            inFront.value = true
            settle()
            assertEquals(2, asked.size)
        }

    @Test
    fun `a returning network ends the pause`() =
        runTest {
            sessions.signIn(Person.Burak, "first")
            online.value = false
            answer = { if (online.value) Grant(Person.Burak, "token") else throw IOException() }
            val login = async { auth().loginFromCache(tokens::add) }
            settle()
            advanceTimeBy(20_000)
            settle()
            val before = asked.size
            online.value = true
            settle()
            assertEquals(before + 1, asked.size)
            assertTrue(login.await().isSuccess)
        }
}
