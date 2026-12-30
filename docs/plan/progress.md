# Progress

Update this in every milestone PR: the date, the PR, anything done differently from the plan, and what is still open.

| Milestone | State | PR | Notes |
|---|---|---|---|
| A0 Foundation and speed check | built, waiting for the phone test | [2](https://github.com/HyperGrapher/zweisam-android/pull/2) | 30 December 2026. Burak's numbers decide whether A1 starts |
| Web changes | not started | | |
| A1 Look and sign-in | not started | | |
| A2 Conversation | not started | | |
| A3 Write, translate, send | not started | | |
| A4 Voice | not started | | |
| A5 Names, settings, photo | not started | | |
| A6 Notifications | not started | | |
| A7 Android extras | optional | | |

## Speed on the S7 Edge

Seconds for 10 seconds of speech, with the same clip. The first line is "Hız testi" in the web app's settings.

| | Seconds |
|---|---|
| Web app | |
| Android, all cores: 1 / 2 / 4 threads | |
| Android, fast cores: 1 / 2 / 4 threads | |

## Differences from the plan

- **Dark only.** Burak decided on 30 December 2026 that the app has no light theme. The setting "Görünüm" in A5 is gone, and there are no light screenshots.
- `TinyAsr.kt` implements a small interface, `Recognizer`, so `SpeechEngine` can be tested without the library. The functions and `lib.rs` are unchanged.
- OkHttp 5.5.1 is a dependency of its own, for the speech model.
- Buttons have the weight 650 and 18 between them, as in the web app and in the mockups' `.btn`. The rendered `android.html` shows them thinner and further apart, because rules of the gallery page (`.app button`, `.wide`) win there.
- The speed page needs a tap before it loads 34 MB. The states before the numbers have no mockup: start, loading, failed, no address, testing, recording. They follow the web app's speech panel and are worded by us, in `Copy.kt`.
- The test stops when the app leaves the screen, because the phone then gives it only slow cores.
- The best setup is only kept until the app closes. A4 has to store it, together with `load` at the opening of the conversation.
- The recorder writes `recording.pcm` already. Nothing reads it yet, that is `a4/recovered`.
- Class and function names stay readable in the APK (`-dontobfuscate`). Line numbers in a crash report need the `map-<tag>.txt.gz` of the same release: `retrace <map> <report>`, from the Android command-line tools.
- `android-8` serves the model from the runner, so the test covers the real download. It also installs a second build over the first one and opens the shrunk release build. Convex joins in A1.
- `WEB_URL` is stored as a repository secret, not a variable. The workflow reads both.

## Open for Burak

- The numbers of the phone test, in the table above, and the decision about A1.
