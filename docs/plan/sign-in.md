# Sign-in

Same two people, same passwords, no registration.

The web app keeps a session in a cookie and gives the browser 10-minute tokens for Convex, through functions that only its own pages can call. The Android app can't use those. So the web app gets two addresses, in [web-changes.md](../prompts/web-changes.md):

| Address | Send | Answer |
|---|---|---|
| `POST /api/app/sign-in` | JSON `{ email, password }` | 200 `{ person, session, token }`. 401 `{ reason: "wrong" }`. 429 `{ reason: "locked" }`. 400 or 503 `{ reason: "failed" }` |
| `POST /api/app/token` | header `Authorization: Bearer <session>` | 200 `{ person, token, session? }`. 401 `{ reason: "signed_out" }` |

- `token` is for Convex and lasts 10 minutes.
- `session` lasts 90 days. When it is older than 7 days, the answer has a new one. Store it.
- A new password ends the session, on this phone too.
- The limit of 5 wrong tries is the web app's. Both count together.

## On the phone

- **Session:** encrypted with an AES key from the Android Keystore, in a file in `noBackupFilesDir`. Beside it, unencrypted, who it is (`burak` or `susi`). If decrypting fails, which old Samsung phones sometimes do after an update, delete both and show the sign-in page.
- **Token:** in memory only.
- `android:allowBackup="false"` in the manifest.
- **Signed in** means: there is a stored session. Without a network the app opens the conversation from the phone and waits.
- **Signed out** happens only when `/api/app/token` answers 401, or by the button. Then: push off, session deleted, cached messages, draft, outbox and the kept recording deleted, sign-in page.
- If an outbox still has messages, "Çıkış yap" would lose them. Send them first, or ask. No mockup shows this. Use a sheet like the ones in the web app, with "Bekleyen mesajlar silinecek" / "Wartende Nachrichten werden gelöscht".
- The password field allows autofill: `ContentType.EmailAddress` and `ContentType.Password`.

## Token for Convex

Use `ConvexClientWithAuth` with the class below. The sign-in page calls `/api/app/sign-in`, stores the session and then calls `client.loginFromCache()`. App start with a stored session calls only `loginFromCache()`.

It asks for a new token after 8 minutes, before the old one ends. Otherwise the connection breaks every 10 minutes and takes a running translation with it. While the app is in the background it asks for nothing.

It compiles with 0.9.0 and was tried with the library's stand-in: it renews early and stores a new session, waits without a network and stays signed in, signs out on a 401, and asks for nothing in the background. Write these four cases as tests again.

```kotlin
package com.hypergrapher.zweisam.backend

import android.content.Context
import dev.convex.android.AuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What `/api/app/token` answers. `session` is there only when the phone has to keep a new one. */
data class Grant(val person: String, val token: String, val session: String? = null)

/** The web app said 401: the session is too old, or the password is a new one. */
class SignedOut : Exception()

interface TokenApi {
    /** Throws [SignedOut] for 401 and any other exception when there was no answer. */
    suspend fun token(session: String): Grant
}

interface SessionStore {
    suspend fun read(): String?
    suspend fun write(session: String?)
}

/**
 * Gives Convex its 10-minute tokens. The sign-in screen stores the session first and then calls
 * `client.loginFromCache()`, so there is no other way in.
 */
class ZweisamAuth(
    private val api: TokenApi,
    private val sessions: SessionStore,
    private val scope: CoroutineScope,
    private val online: Flow<Boolean>,
    private val inFront: Flow<Boolean>,
) : AuthProvider<Grant> {
    private var renewal: Job? = null

    override suspend fun login(context: Context, onIdToken: (String?) -> Unit) = loginFromCache(onIdToken)

    override suspend fun loginFromCache(onIdToken: (String?) -> Unit): Result<Grant> =
        try {
            val grant = fetch()
            renewal?.cancel()
            renewal = scope.launch { renew(onIdToken) }
            Result.success(grant)
        } catch (signedOut: SignedOut) {
            sessions.write(null)
            Result.failure(signedOut)
        }

    override suspend fun logout(context: Context): Result<Void?> {
        renewal?.cancel()
        sessions.write(null)
        return Result.success(null)
    }

    override fun extractIdToken(authResult: Grant) = authResult.token

    /** Early, so that no translation is cut off by a token that runs out. Not while the app is in the background. */
    private suspend fun renew(onIdToken: (String?) -> Unit) {
        while (true) {
            delay(RENEW_AFTER_MS)
            inFront.first { it }
            try {
                onIdToken(fetch().token)
            } catch (_: SignedOut) {
                sessions.write(null)
                onIdToken(null)
                return
            }
        }
    }

    /** Asks until there is an answer: having no signal isn't being signed out. */
    private suspend fun fetch(): Grant {
        var wait = 1000L
        while (true) {
            val session = sessions.read() ?: throw SignedOut()
            try {
                val grant = api.token(session)
                grant.session?.let { sessions.write(it) }
                return grant
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (signedOut: SignedOut) {
                throw signedOut
            } catch (_: Exception) {
                delay(wait)
                // Goes on as soon as the phone has a network again, and tries anyway after a while.
                withTimeoutOrNull(30_000) { online.first { it } }
                wait = minOf(wait * 2, 30_000)
            }
        }
    }

    private companion object {
        const val RENEW_AFTER_MS = 8 * 60_000L
    }
}
```

`online` comes from `ConnectivityManager.registerDefaultNetworkCallback`, `inFront` from `ProcessLifecycleOwner`.

## Done when

- Right password, wrong password, locked and no connection show the web app's words.
- Flight mode, then opening the app: the conversation, not the sign-in page.
- A 401 for the token leads to the sign-in page and leaves nothing private on the phone.
- No password, session or token in logcat or in the crash report.
