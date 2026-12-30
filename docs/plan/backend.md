# Backend

The web app's Convex deployment, unchanged. The functions below are the ones in `zweisam-stt/convex/` at `063b2a7`. Everything about messages, translation and push happens there.

```
S7 Edge                                   Vercel (web app)
  sign-in, token  ---- https --------->   POST /api/app/sign-in, /api/app/token
  speech files    ---- https --------->   /asr/c2e03f2/...
  everything else ---- websocket ----->   Convex  --> Gemma, DeepL
  notifications   <--- Google push ----   Convex
```

## Functions

Names are written `file:function`. All of them need a signed-in person and take the author from the token.

| Function | Kind | Arguments | Answer |
|---|---|---|---|
| `messages:list` | query | `paginationOpts: { numItems, cursor }` | `{ page, isDone, continueCursor }`, newest first |
| `messages:unread` | query | | number, at most 99 |
| `messages:send` | mutation | `clientId`, `original`, `translated`, `engine`, `input` | the message's id. The same `clientId` twice is one message |
| `messages:markRead` | mutation | `ids`, at most 100 | null |
| `messages:rate` | mutation | `id`, `rating` | null. The same rating again removes it |
| `messages:clear` | mutation | | Deletes every message, only for Burak. `true` while there are more |
| `translate:run` | action | `text`, `engine`, `jobId`, `direction`, `avoid?` | `{ text, engine, switchedFrom? }` or `{ error }` |
| `translate:progress` | query | `jobId` | null or `{ done, total }` |
| `settings:get` | query | | `{ engine }` |
| `settings:setEngine` | mutation | `engine` | null |
| `phrases:list` | query | | up to 200 of `{ _id, tr, de, note? }` |
| `phrases:save` | mutation | `id?`, `tr`, `de`, `note?` | null. 80 characters each |
| `phrases:remove` | mutation | `id` | null |
| `usage:summary` | query | | `{ gemma: { good, odd }, deepl: { good, odd }, characters: null or { used, limit } }` |
| `usage:refresh` | mutation | | null |
| `avatars:get` | query | | `{ burak, susi }`, each an address or null |
| `avatars:upload` | action | `image` (bytes), a JPEG of at most 300,000 bytes | null |
| `avatars:remove` | mutation | | null |
| `push:config` | query | | `{ key, started }`, `key` is null without notifications |
| `push:subscribe` | mutation | `endpoint`, `p256dh`, `auth` | null |
| `push:unsubscribe` | mutation | `endpoint` | null |

Values: `engine` is `gemma` or `deepl`. `input` is `voice` or `typed`. `rating` is `good` or `odd`. `direction` is `send` (my language into the other) or `check` (the other into mine). `error` is `limit`, `busy`, `timeout`, `bad_answer` or `unavailable`.

A text has at most 8,000 characters, a translation 16,000.

## Rules for the Convex library

These come from reading the code of version 0.9.0. Each one costs hours if it is found on the phone.

- **Send every number as a `Double`.** The library turns an `Int` or `Long` into a 64-bit integer, and Convex refuses that where the function wants `v.number()`. Numbers also arrive as `Double`.
- **Don't go below 0.9.0.** Older versions sign the app out when a token can't be renewed while the phone is offline, and can show a wrong connection state.
- **One client for the whole app**, made once. It opens the connection with the first call.
- **There is no paging helper, and pages can tear.** After a reconnect the library forgets where a page ended. So don't stitch pages together. Subscribe to the newest N messages with `cursor = null`, and to N + 30 to load older ones. Keep the old list on screen until the bigger one is there.
- **Mutations are sent again after a lost connection, actions are not.** A translation that was on its way fails. That is the web app's error state with "Tekrar dene".
- **A call without a connection waits and doesn't fail.** Ask the phone first if it has a network, and give every translation 120 seconds, as `use-dock.ts` does.
- **Subscribe only after `AuthState.Authenticated`.** Before that every function answers "Not signed in".
- **`AuthState` is not "signed in".** It is also unauthenticated or loading without a network. Whether somebody is signed in is decided by the stored session, see [sign-in.md](sign-in.md).
- After a lost connection the library waits up to 15 seconds between two tries. After the phone slept, it can take up to 30 seconds until it notices a dead connection. A2 checks how that feels.
- The library brings no rules for R8. Keep `com.sun.jna.**` and `dev.convex.android.**`.

This part compiles with 0.9.0, reads an answer of the backend's shape and sends `numItems` as `30.0`:

```kotlin
@Serializable
data class Message(
    val _id: String,
    val _creationTime: Double,
    val clientId: String,
    val author: String,
    val sourceLang: String,
    val original: String,
    val translated: String,
    val engine: String,
    val input: String,
    val readAt: Double? = null,
    val rating: String? = null,
)

@Serializable
data class Page(val page: List<Message>, val isDone: Boolean, val continueCursor: String)

/** The newest [count] messages, live. To load older ones, subscribe again with a bigger count. */
fun ConvexClient.newest(count: Int): Flow<Result<Page>> =
    subscribe(
        "messages:list",
        mapOf("paginationOpts" to mapOf("numItems" to count.toDouble(), "cursor" to null)),
    )
```

## Tests

The coding agent can't reach the real backend and doesn't need to. The library ships `dev.convex.android.testing.FakeFfiClient`, which stands in for the connection. Put one real-looking answer per function into the tests, written from the `returns` in the web repository.

The APKs use the **production** backend, also the ones from pull requests. Test messages really arrive at Susi's phone.
