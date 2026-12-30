package com.hypergrapher.zweisam.notify

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hypergrapher.zweisam.FakeBackend
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.store.SignedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A phone that stays signed up would ring for somebody who signed out. */
@OptIn(ExperimentalCoroutinesApi::class)
class PushTest {
    @get:Rule val folder = TemporaryFolder()

    private val address = Address("https://fcm.googleapis.com/fcm/send/a", "k", "a")
    private val backend = FakeBackend().apply { key = "server-key" }
    private val signedIn = MutableStateFlow<SignedIn?>(SignedIn(Person.Burak))
    private val registered = mutableListOf<String>()
    private var unregistered = 0
    private val registrar =
        object : Registrar {
            override fun register(key: String) {
                registered += key
            }

            override fun unregister() {
                unregistered++
            }
        }

    private fun TestScope.started(): Pair<Push, PushStore> {
        val store =
            PushStore(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    File(folder.root, "push.preferences_pb")
                },
            )
        val push =
            Push(store, registrar, signedIn, MutableStateFlow<ChatBackend?>(backend), allowed = { true }, cancel = {})
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { push.run() }
        return push to store
    }

    /** The store writes on its own thread, so what follows from it is waited for. */
    private suspend fun PushStore.until(wanted: Address?) = address.first { it == wanted }

    @Test
    fun `signs up, and signing out signs off at the server too`() =
        runTest(UnconfinedTestDispatcher()) {
            val (push, store) = started()
            assertEquals(listOf("server-key"), registered)

            push.arrived(address)
            store.until(address)
            push.leave()

            assertEquals(listOf(address.endpoint), backend.unsubscribed)
            assertEquals(1, unregistered)
            assertNull(store.address.first())
        }

    @Test
    fun `a session that ends by itself takes the phone's side down`() =
        runTest(UnconfinedTestDispatcher()) {
            val (push, store) = started()
            push.arrived(address)
            store.until(address)

            signedIn.value = null
            store.until(null)

            assertEquals(1, unregistered)
        }

    @Test
    fun `switched off it does not sign up again`() =
        runTest(UnconfinedTestDispatcher()) {
            val (push, store) = started()
            push.switch(false)
            store.off.first { it }
            registered.clear()

            push.lookAgain()

            assertEquals(emptyList<String>(), registered)
        }
}
