package com.hypergrapher.zweisam.backend

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.store.FakeSeal
import com.hypergrapher.zweisam.store.SessionStore
import dev.convex.android.ConvexClientWithAuth
import dev.convex.android.testing.FakeFfiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What goes to Convex and what comes back, with the library's own stand-in for the connection. */
@RunWith(RobolectricTestRunner::class)
class BackendTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val ffi = FakeFfiClient()

    @After
    fun stop() = scope.cancel()

    @Test
    fun `asks with the backend's names and sends numbers as doubles`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val sessions = SessionStore(folder.root, FakeSeal()) {}
            sessions.signIn(Person.Burak, "session")
            val api =
                object : TokenApi {
                    override suspend fun token(session: String) = Grant(Person.Burak, "token")
                }
            val auth = ZweisamAuth(api, sessions, scope, flowOf(true), flowOf(true))
            val client = ConvexClientWithAuth("https://example.invalid", auth, scope) { _, _, _ -> ffi }
            val backend = Backend(context, client, sessions)
            scope.launch { backend.stayConnected() }

            var page: MessagesPage? = null
            val listening = scope.launch { page = backend.newest(30).first() }
            val args = mapOf("paginationOpts" to mapOf("numItems" to 30.0, "cursor" to null))
            withTimeout(10_000) { while (!ffi.hasSubscriptionFor("messages:list", args)) yield() }
            // As the web app's `returns` says, with the fields that are only sometimes there left out once.
            ffi.sendSubscriptionData(
                "messages:list",
                args,
                """{"isDone":true,"continueCursor":"c","page":[{"_id":"id1","_creationTime":1798618320000.5,
                "clientId":"m1","author":"susi","sourceLang":"de","original":"Hallo","translated":"Merhaba",
                "engine":"gemma","input":"voice","readAt":1798618330000,"rating":"good"}]}""",
            )
            withTimeout(10_000) { listening.join() }
            assertEquals(1798618320000.5, page!!.page.single()._creationTime, 0.0)
            assertEquals("good", page!!.page.single().rating)

            backend.markRead(listOf("id1", "id2"))
            backend.rate("id1", "odd")
            assertEquals(mapOf("ids" to """["id1","id2"]"""), ffi.mutations["messages:markRead"])
            assertEquals(mapOf("id" to "\"id1\"", "rating" to "\"odd\""), ffi.mutations["messages:rate"])

            backend.setEngine("deepl")
            assertEquals(mapOf("engine" to "\"deepl\""), ffi.mutations["settings:setEngine"])
            // The stand-in answers nothing that could be read, only what went out counts.
            runCatching { backend.send("c1", "Merhaba", "Hallo", "gemma", "typed") }
            assertEquals(
                setOf("clientId", "original", "translated", "engine", "input"),
                ffi.mutations["messages:send"]?.keys,
            )
            runCatching { backend.translate("Merhaba", "gemma", "job", "send") }
            assertEquals(setOf("text", "engine", "jobId", "direction"), ffi.actions["translate:run"]?.keys)
        }
}
