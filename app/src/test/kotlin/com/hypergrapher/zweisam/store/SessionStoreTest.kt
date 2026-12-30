package com.hypergrapher.zweisam.store

import com.hypergrapher.zweisam.Person
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.security.GeneralSecurityException

/** Turns the text around instead of encrypting it. */
class FakeSeal : Seal {
    var broken = false

    override fun close(text: String) = text.reversed()

    override fun open(sealed: String) = if (broken) throw GeneralSecurityException() else sealed.reversed()
}

@RunWith(RobolectricTestRunner::class)
class SessionStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val seal = FakeSeal()
    private var forgotten = 0

    private fun store() = SessionStore(folder.root, seal) { forgotten++ }

    @Test
    fun `stays signed in after a restart, and the session is not readable`() =
        runTest {
            store().signIn(Person.Burak, "secret-session")
            val again = store()
            assertEquals(Person.Burak, again.signedIn.value?.person)
            assertEquals("secret-session", again.read())
            assertFalse(
                folder.root
                    .walk()
                    .filter { it.isFile }
                    .any { "secret-session" in it.readText() },
            )
        }

    @Test
    fun `without its key it forgets everything and asks to sign in`() =
        runTest {
            store().signIn(Person.Burak, "session")
            seal.broken = true
            val again = store()
            assertNull(again.read())
            assertNull(again.signedIn.value)
            assertEquals(1, forgotten)
            assertNull(store().signedIn.value)
        }

    @Test
    fun `what comes too late does not bring a session back or end a new one`() =
        runTest {
            val store = store()
            store.signIn(Person.Burak, "old")
            store.signOut()
            store.renew("old", "renewed")
            assertNull(store.signedIn.value)
            store.signIn(Person.Burak, "new")
            store.end("old")
            assertEquals("new", store.read())
        }
}
