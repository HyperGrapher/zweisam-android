package com.hypergrapher.zweisam.backend

import com.hypergrapher.zweisam.Person
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException

class WebApiTest {
    private val server = MockWebServer()
    private val api by lazy { WebApi(server.url("").toString().removeSuffix("/"), OkHttpClient()) }

    @Before fun open() = server.start()

    @After fun close() = server.close()

    private fun answer(
        code: Int,
        body: String,
    ) = server.enqueue(MockResponse(code, body = body))

    @Test
    fun `signs in and understands every refusal`() =
        runBlocking {
            answer(200, """{"person":"burak","session":"s1","token":"t1"}""")
            val welcome = api.signIn("burak@example.com", "a \"b\"") as SignInAnswer.Welcome
            assertEquals(Person.Burak to "s1", welcome.person to welcome.session)
            val sent = server.takeRequest()
            assertEquals("POST /api/app/sign-in", "${sent.method} ${sent.url.encodedPath}")
            assertEquals("""{"email":"burak@example.com","password":"a \"b\""}""", sent.body?.utf8())

            answer(401, """{"reason":"wrong"}""")
            assertEquals(SignInAnswer.Wrong, api.signIn("a", "b"))
            answer(429, """{"reason":"locked"}""")
            assertEquals(SignInAnswer.Locked, api.signIn("a", "b"))
            for ((code, body) in listOf(503 to """{"reason":"failed"}""", 404 to "<html>", 200 to "{}")) {
                answer(code, body)
                assertEquals(SignInAnswer.Failed, api.signIn("a", "b"))
            }
        }

    @Test
    fun `only the web app itself can sign out`() {
        answer(401, """{"reason":"signed_out"}""")
        assertThrows(SignedOut::class.java) { runBlocking { api.token("s1") } }
        assertEquals("Bearer s1", server.takeRequest().headers["Authorization"])
        // A hotel's Wi-Fi, for example.
        for ((code, body) in listOf(
            401 to "Please pay",
            401 to "{}",
            302 to "",
            200 to """{"reason":"signed_out"}""",
        )) {
            answer(code, body)
            val error = assertThrows(IOException::class.java) { runBlocking { api.token("s1") } }
            assertFalse("pay" in error.stackTraceToString())
        }
    }
}
