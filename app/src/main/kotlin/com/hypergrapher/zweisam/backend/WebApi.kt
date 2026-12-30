package com.hypergrapher.zweisam.backend

import com.hypergrapher.zweisam.Person
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** What `/api/app/token` answers. `session` is there only when the phone has to keep a new one. */
@Serializable
class Grant(
    val person: Person,
    val token: String,
    val session: String? = null,
)

/** The web app said that the session is too old, or that the password is a new one. */
class SignedOut : Exception()

interface TokenApi {
    /** Throws [SignedOut] for that answer, and [IOException] when there was none. */
    suspend fun token(session: String): Grant
}

sealed interface SignInAnswer {
    class Welcome(
        val person: Person,
        val session: String,
    ) : SignInAnswer

    data object Wrong : SignInAnswer

    data object Locked : SignInAnswer

    /** No network, or something is broken over there. */
    data object Failed : SignInAnswer
}

/** The web app's two addresses for this app, see `docs/plan/sign-in.md`. */
class WebApi(
    private val webUrl: String,
    client: OkHttpClient,
) : TokenApi {
    // Never hands a password on to another address.
    private val http =
        client
            .newBuilder()
            .followRedirects(false)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()

    suspend fun signIn(
        email: String,
        password: String,
    ): SignInAnswer =
        try {
            val body = Json.encodeToString(SignInBody(email, password)).toRequestBody(JSON)
            val answer = post("sign-in", body)
            when (answer.reason) {
                null -> SignInAnswer.Welcome(answer.person!!, answer.session!!)
                "wrong" -> SignInAnswer.Wrong
                "locked" -> SignInAnswer.Locked
                else -> SignInAnswer.Failed
            }
        } catch (_: IOException) {
            SignInAnswer.Failed
        }

    override suspend fun token(session: String): Grant {
        val answer = post("token", "".toRequestBody(), "Bearer $session")
        if (answer.reason == "signed_out") throw SignedOut()
        if (answer.reason != null) throw IOException("No token")
        return Grant(answer.person!!, answer.token!!, answer.session)
    }

    /**
     * Goes by what the web app wrote, not by the number alone: a hotel's Wi-Fi can answer 401 too, and nobody should be
     * signed out by that.
     */
    private suspend fun post(
        path: String,
        body: RequestBody,
        authorization: String? = null,
    ): Answer =
        runInterruptible(Dispatchers.IO) {
            val request =
                try {
                    Request.Builder().url("$webUrl/api/app/$path").post(body)
                } catch (_: IllegalArgumentException) {
                    throw IOException("No address")
                }
            if (authorization != null) request.header("Authorization", authorization)
            http.newCall(request.build()).execute().use { response ->
                val answer =
                    try {
                        json.decodeFromString<Answer>(response.body.string())
                    } catch (_: SerializationException) {
                        // Without the cause: its message repeats the answer.
                        throw IOException("Not our answer")
                    }
                val complete = answer.person != null && answer.token != null
                if (response.isSuccessful != complete || complete == (answer.reason != null)) {
                    throw IOException("Not our answer")
                }
                if (path == "sign-in" && complete && answer.session == null) throw IOException("Not our answer")
                answer
            }
        }

    @Serializable
    private class SignInBody(
        val email: String,
        val password: String,
    )

    @Serializable
    private class Answer(
        val person: Person? = null,
        val token: String? = null,
        val session: String? = null,
        val reason: String? = null,
    )

    private companion object {
        val JSON = "application/json".toMediaType()
        val json = Json { ignoreUnknownKeys = true }
    }
}
