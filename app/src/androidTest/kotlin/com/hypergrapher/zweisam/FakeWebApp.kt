package com.hypergrapher.zweisam

import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest

/** The web app's two addresses, on the phone itself. Convex's address leads here too, and gets no useful answer. */
class FakeWebApp : AutoCloseable {
    enum class Mode { Works, Broken, SignedOut }

    @Volatile var mode = Mode.Works

    @Volatile var convexWasCalled = false
        private set

    private val server =
        MockWebServer().apply {
            dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest) = answer(request)
                }
            start()
        }

    val url = server.url("").toString().removeSuffix("/")

    override fun close() = server.close()

    private fun answer(request: RecordedRequest): MockResponse {
        val path = request.url.encodedPath
        if (path.endsWith("/sync")) convexWasCalled = true
        return when {
            !path.startsWith("/api/app/") -> MockResponse(404)

            mode == Mode.Broken -> MockResponse(503, body = """{"reason":"failed"}""")

            mode == Mode.SignedOut -> MockResponse(401, body = """{"reason":"signed_out"}""")

            path.endsWith(
                "sign-in",
            ) && PASSWORD !in request.body!!.utf8() -> MockResponse(401, body = """{"reason":"wrong"}""")

            else -> MockResponse(200, body = """{"person":"burak","session":"$SESSION","token":"$TOKEN"}""")
        }
    }

    companion object {
        const val PASSWORD = "sample-only-password"
        const val SESSION = "sample-only-session"
        const val TOKEN = "sample-only-token"
    }
}
