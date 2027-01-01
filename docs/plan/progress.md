# Progress

Update this in every milestone PR: the date, the PR, anything done differently from the plan, and what is still open.

| Milestone | State | PR | Notes |
|---|---|---|---|
| A0 Foundation and speed check | done, `v0.1.1` | [2](https://github.com/HyperGrapher/zweisam-android/pull/2) | 30 December 2026. 1.4 s instead of 5 s, so Burak decided to go on |
| Web changes | live | | 30 December 2026 |
| A1 Look and sign-in | done | [3](https://github.com/HyperGrapher/zweisam-android/pull/3) | 30 December 2026 |
| A2 Conversation | phone test passed, click and rings added after it | [4](https://github.com/HyperGrapher/zweisam-android/pull/4) | 30 December 2026 |
| A3 Write, translate, send | merged | [5](https://github.com/HyperGrapher/zweisam-android/pull/5) | 30 December 2026 |
| A4 Voice | done, voice works on the phone | [6](https://github.com/HyperGrapher/zweisam-android/pull/6) | 30 December 2026 |
| A5 Names, settings, photo | merged, phone test not reported | [7](https://github.com/HyperGrapher/zweisam-android/pull/7) | 30 December 2026 |
| A6 Notifications | waiting for the phone test | [8](https://github.com/HyperGrapher/zweisam-android/pull/8) | 30 December 2026 |
| A7 Android extras | optional | | |

## Speed on the S7 Edge

Seconds for 10 seconds of speech, with the same clip. The first line is "Hız testi" in the web app's settings.

| | Seconds |
|---|---|
| Web app | 5 |
| Android, all cores: 1 / 2 / 4 threads | 2.7 / 1.7 / 2.0 |
| Android, fast cores: 1 / 2 / 4 threads | 2.7 / 1.9 / **1.4** |

Measured on 30 December 2026 with Android 8.0.0. The best setup is 4 threads on the fast cores, about 3.5 times as fast as the web app. The clip was written without a mistake. 10 seconds of Burak's own voice were written 1.1 seconds after the end.

## Waiting times on the S7 Edge

From the tap on "Bitir" until the text is there, with A4. Burak found on 30 December 2026 that dictation works well, without counting the seconds. The app doesn't show them.

| Spoken | Seconds of waiting |
|---|---|
| 10 seconds | |
| 3 minutes | |
| With music in the room | |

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
- `WEB_URL` is stored as a repository secret, not a variable. The workflow reads both, also for `CONVEX_URL`.

**A1**

- `SessionStore` is a class, not the small interface in `sign-in.md`. A renewal or a 401 that arrives late only counts for the session it was asked for. Otherwise signing out during a renewal could bring the session back. The person and the sealed session are two lines of one file, so one never exists without the other.
- A 401 signs out only with the web app's own `{ "reason": "signed_out" }`. A hotel's Wi-Fi can answer 401 too.
- While the app connects, the logo in the empty conversation takes turns, and stands still once Convex has answered `settings:get`. No mockup shows this. A2 replaces it with the messages.
- The empty conversation has no dock yet, that is A3. The button in the header signs out at once, as in the web app at that time.
- The speed page opens with a long press on the logo, also on the sign-in page, and has a back button instead of the logo in `a0/speed`.
- With the keyboard open, the brand is hidden and the title is smaller, as in `a1/sign-in-keyboard`.
- `Copy.kt` has all of the web app's texts now, except those about installing. "Bu sürümde sunucu adresleri eksik, bu yüzden giriş yapılamaz." is worded by us.
- The glow stands still, and nothing flies in, for the old phone's sake. The logo while signing in, the shake after a wrong password and the short fade between pages are there.
- The release build leaves out all of `android.util.Log`: the Convex library logs an answer it can't read, and later that could be a message.
- The Convex library makes the APK 8.7 MB instead of 2.2.

**A2**

- Burak asked on 30 December 2026 to improve on the web app and the mockups instead of copying them. What differs:
  - My own bubbles are a deeper turquoise (tulip red for Susi) with light text. The bright one glares when a long message fills the dark screen.
  - The header has the other one's picture instead of the logo, and my own messages have no picture beside them, so the text gets the width. A long press on the header's picture opens the speed page.
  - Messages of one run sit close together, the other language is in a field of its own, the day is a small label that also floats while scrolling, a button leads back to the end, a rating shows as a small sign on the bubble, and both colours glow faintly behind the list.
- Added after Burak's phone test on 30 December 2026. The web app has neither:
  - A short click when a message from the other one arrives while the app is in front. It goes by the notification volume. A closed app stays quiet until A6.
  - Unread messages from the other one have a ring. 5 seconds after they are on screen the rings fade, one after the other, the oldest first.
- No dock, as in A1. The mockups show it, A3 builds it.
- A waiting bubble is drawn and in the screenshots, but nothing waits yet: the outbox is A3.
- Days are "Pazartesi, 28 Aralık" as this plan says. The web app writes "28 Aralık Pazartesi".
- "Bugün" and "Dün" are in `Copy.kt`, and so is the new "En sona git". The web app gets the first two from the browser.
- `messages:unread` isn't used. The web app shows the number in the tab's title, and a phone's icon gets it from the notifications in A6.
- The messages are in Room without a write-ahead log, so that signing out leaves nothing in a second file. The pictures' addresses are kept there too.
- The speed with 500 messages is measured in the Android 8 test, in a debug build on the emulator. It was not measured in a release build. With 500 messages, 90 % of frames took under 2 ms of the app's own time, 99 % under 6 ms, the longest 37 ms. Drawing on the graphics chip isn't in that.

**A3**

- Improved on the web app and the mockups, as in A2:
  - The translation is shown as the bubble it is about to become. "Ne diyor?", "Başka türlü" and "Karşılaştır" are buttons with a shape, and "Gönder" takes the width beside "Kopyala".
  - While translating, the logo's bubbles take turns. A long text has a progress bar.
  - From 7,000 characters on the box counts them.
  - The keyboard is told the language, so it suggests Turkish words.
- The closed dock has no microphone, that is A4. Nothing in A3 speaks.
- The draft is in DataStore, the outbox in a new table of the message database (version 2, with a migration that keeps the messages). Signing out deletes both, and asks first if something still waits.
- The back button also leaves the comparison and the error, to the translation or the text.
- "Yazı silindi · Geri al" stays 6 seconds.
- An unsent message is a normal bubble. It turns into a waiting one only without a connection or after the server refused it, as in the web app.
- The Android 8 test writes, translates and sends with a stand-in. The real `translate:run` and `messages:send` were never called from the app.

**A4**

- **A voice orb instead of bars**, asked for by Burak on 30 December 2026: while it listens, a shader draws liquid light in both colours that ripples with the voice. `app/src/main/res/raw/voice.frag` is the same file as the web app's `src/features/speech/voice.frag`: change both. The bars stay until the first picture is drawn, where the phone can't draw it, and with animations turned off. The screenshots show the bars.
- Also improved: the microphone has a soft ring and sits beside the field.
- The speed page is gone, with the long press that opened it. The speed test runs once by itself, after the model is there and while the app is on the screen. A recording stops it.
- A recording that was found is written down with one slow core. If the app closes during that too, it is not offered again.
- The back button leaves the speech panels and the download, which goes on. While it listens or writes, it does nothing.
- "Ayarları aç" shows once the system no longer asks for the microphone.
- Not tried: a real voice, the orb's speed on the S7 Edge, a phone call during a recording.

**A5**

- The settings button sits where the sign-out button was. Signing out is at the end of the settings.
- Improved on the web app: my photo sits at the top with a ring and a camera sign, the number of words shows on their row, a note is in italics, and "Sil" is red.
- No "Görünüm" (dark only) and no row for notifications (A6).
- Without a connection nothing is saved or deleted, and the app says so. Convex would otherwise hold it back without a word.
- "Hız testi" keeps its result with the setup. A phone that measured before A5 shows the number after the next test.
- Not tried: the phone's own gallery, and the real `phrases:save`, `avatars:upload` and `usage:summary`.

- Asked for after the A5 pull request: "Tüm sohbetleri sil" at the end of the settings deletes the whole conversation, for both, to clear away test chats. It needs `messages:clear`, a change in the web repository that only Burak's account can call. Only the app has the button.

**A6**

- As described in notifications.md: the backend's web push through the UnifiedPush libraries. Nothing changes on the server.
- The switch shows only when the server has notifications. Off in the phone's settings, a tap on it opens those.
- Checked at 1.3 times the font size: nothing is cut off. TalkBack was not tried: there is no phone here.
- Only the phone can show that a message arrives. Susi's phone must not be locked out of the test: the messages are real.

**Code review of 31 December, the medium findings**

- M1 to M10 are fixed. The low findings are open.
- After more than a minute away, the app asks the server something new. Only without an answer in 3 seconds it makes a new Convex client, so a translation that is on its way isn't cut off for nothing.
- A kept recording is written down or deleted before a new one can start. It moved to `noBackupFilesDir`.
- A Convex token is renewed about once a day. The app reads its lifetime, so it works before and after the web app's change to 25 hours.
- Not tried: a full phone, a key store that fails, and replacing a dead connection with the real library.

**Sent and seen**

- Asked for after the review fixes: my own messages show one check mark once the server has them, two once the other one has seen them. The web app does the same.

**Sending without a translation**

- Asked for by Burak, for replies such as a lone emoji. The writing box has "Çevirmeden gönder" / "So senden" beside the translate button, and a text without letters (emoji, numbers) just has "Gönder" / "Senden". The server wants a translation, so both fields get the same text, and such a message is shown once and can't be rated. No server change. The web app does the same.

**The web app's second design**

- Asked for by Burak on 1 January 2027: the app has the design the web app got after A6. Colours, wallpaper, bubbles with a tail, the header's ring, pills, cards and the floating writing box. design.md has the new numbers. Still dark only.
- Different from the web app: the bars for progress and scores get brighter towards their end, and the chosen translator is in the person's colour. Both are easier to see in the dark.
- The wallpaper is painted once into its own layer, so scrolling only copies it. How smooth that is on the S7 Edge, only the phone can tell.
- The start screen and the app's icon have the dark background too.

## Open for Burak

- The A5 phone test in its pull request.
- A short phone test of the click and the rings.
- After an hour in the pocket, a new message should show within 3 seconds.
