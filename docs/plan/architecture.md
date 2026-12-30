# Architecture

Small on purpose: one developer, one phone, four pages.

## Modules

| Module | What is in it |
|---|---|
| `:app` | Everything except speech |
| `:asr` | TinyASR, the bridge, `SpeechEngine`. Knows nothing about messages |

Both are Android modules. Don't add a plain Kotlin/JVM module: Android lint doesn't check those for calls that Android 8 lacks, and exactly that has crashed an app on this phone before.

```
app/src/main/kotlin/com/hypergrapher/zweisam/
  App.kt, AppContainer.kt, MainActivity.kt
  backend/     Convex client, one function per backend function, models, ZweisamAuth, WebApi
  store/       Room (messages, outbox), DataStore (draft, switches, speed), SessionStore
  text/        Copy.kt with Turkish and German, dates, numbers
  ui/          theme, buttons, fields, sheets, icons, logo
  signin/ chat/ dock/ speech/ names/ settings/ profile/ push/
asr/
  native/tinyasr/  native/bridge/  src/main/kotlin/.../asr/
```

`AppContainer` makes every long-lived object once and is the only place that does. Tests pass their own container with fakes. That is enough here, so no Hilt.

## Pages

`Page` is an enum: `SignIn`, `Chat`, `Names`, `Settings`, `Photo`. `MainActivity` shows one of them, and `BackHandler` goes back. The conversation's state lives in a `ViewModel`, so unfinished text, a translation or a download is still there after a visit to the settings, as in the web app. The state survives turning the phone, and the draft also survives a closed app.

## Conversation

```
Convex messages:list --> Room "messages" --> Flow --> LazyColumn(reverseLayout = true)
                         Room "outbox"  -->
```

- What the screen shows always comes from Room. So the last messages are there at once, also without a connection.
- An answer replaces the stored messages that are newer than its oldest one. Keep the newest 200 on the phone.
- `clientId` is the key of a row, so a sent message changes from waiting to sent without a jump.
- The outbox follows `use-outbox.ts`: first in Room, then sent in order, pauses of 2 to 60 seconds after a refusal, removed when the server has it.

## Dock

The web app's `features/dock/reducer.ts` is a pure function. Rewrite it in Kotlin with the same states and actions, and carry over every test in `reducer.test.ts`. Whatever surrounds it follows `use-dock.ts`.

The text itself lives in one `TextFieldState`. The small box and the full-height editor are two views of it. So the cursor, the undo history and the text stay the same when it changes size.

## Libraries

These build together today, on GitHub and for this phone.

| | Version |
|---|---|
| Gradle, Android Gradle plugin | 9.9.4, 9.5.3 |
| Kotlin, KSP | 2.4.21, 2.3.15 |
| compileSdk | 37.1 |
| Compose BOM, Material 3 from it | 2026.12.00 |
| activity-compose, lifecycle, splashscreen | 1.13.0, 2.11.1, 1.2.0 |
| coroutines, serialization | 1.11.0, 1.13.0 |
| Room, DataStore | 2.8.5, 1.3.0 |
| Coil with OkHttp (pictures) | 3.7.0 |
| OkHttp (speech model) | 5.5.1 |
| exifinterface | 1.4.2 |
| `dev.convex:android-convexmobile`, as `@aar` with `isTransitive = true` | 0.9.0 |
| UnifiedPush connector, embedded FCM distributor (A6) | 3.3.6, 3.1.0 |
| Robolectric, Roborazzi, JUnit | 4.18.1, 1.82.0, 4.13.2 |
| Spotless with ktlint | 8.12.0, 1.8.0 |

Nothing else without a reason in `progress.md`.

## Android 8

Things that look normal and don't work, or work differently, on API 26:

- `java.time` is there, but only as it was in Java 8. Later additions such as `LocalDate.EPOCH` are missing.
- `ImageDecoder` needs API 28. Read pictures with `BitmapFactory` and turn them with `ExifInterface`.
- Blur needs API 31.
- The keyboard's height reaches Compose only with `android:windowSoftInputMode="adjustResize"`. Use `enableEdgeToEdge()` and `imePadding()`, and test both text boxes.
- The phone has real buttons for back and home, so there is no bar at the bottom. Newer phones have one: use `safeDrawing` insets everywhere.
- There is no dark mode in the system. The app is dark on every phone, so it doesn't ask.
- The photo picker opens the older file picker instead. That is fine.
- `foregroundServiceType`, notification permission and exact alarms don't exist yet. Guard them by version.

## Tests

Only what matters, because every test costs development and CI time. Burak asked for that on 30 December 2026.

| What | How |
|---|---|
| Reducer, outbox, dates, words, sign-in | JUnit in the module |
| Every screen in the mockups | Roborazzi at 360 × 640, dark, Turkish. The pictures are committed |
| Everything on real Android 8 | One instrumented test in CI on an API 26 emulator, see [ci.md](ci.md) |
| Speech | On the same emulator: the Turkish clip gives the sentence in the web app's `public/asr/clips/README.md` |
| Phone | Burak, with the steps in the PR |
