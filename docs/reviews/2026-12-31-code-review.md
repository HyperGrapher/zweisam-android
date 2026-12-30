# Code review, 31 December 2026

The whole app at `4984f05` (`v0.1.7`, milestones A0 to A6): the Kotlin code, the connection to TinyASR, the build and CI, and how the app uses the backend in `zweisam-stt` at `e081e60`. To fix it, paste [fix-code-review.md](../prompts/fix-code-review.md).

**Nothing critical and nothing high, 10 medium, 13 low.** No serious security hole, and nothing in the app's own code that is missing on Android 8. M1, M2 and M10 come first, because they show up in ordinary use.

- **Medium:** something is lost, crashes or misleads. Some of them need an unusual moment.
- **Low:** small, rare, or only for later.

The web app has a review of the same day, `docs/reviews/` in `zweisam-stt`. None of the fixes here has to wait for one there.

Paths are below `app/src/main/kotlin/com/hypergrapher/zweisam/` unless they begin with `app/`, `asr/` or `.github/`.

## Medium

### M1. A message can look sent while it is still on the phone

`chat/ChatViewModel.kt:147`

An unsent message only gets the dashed "Bekliyor" look when the app shows the offline notice or the server refused the last try. In every other case it is a normal bubble with a time, as if it had arrived. `offline` goes by the network and by the library's connection state, and both can be fine while nothing gets through:

- The connection died while the phone slept. The library reports "connected" until 30 seconds without an answer have passed.
- The app is still fetching a new token from the web app (`backend/ZweisamAuth.kt:65`), or the web app doesn't answer. Convex is connected then, but the outbox waits for `ready`.

Whoever sends, sees a normal bubble and puts the phone away has an unsent message as soon as Android closes the app. It goes out at the next opening and nothing says so before.

**Fix:** also show a message as waiting when it has been in the outbox for more than 2 seconds, as planned for the web app, whatever the connection state says. `UnsentRow.at` has the time. Sending from a closed app is the optional A7 number 3, and this is the reason to pick it.

The web app decides the same way (`src/features/chat/chat.tsx:38`), and its review has the same finding.

### M2. After a long pause the app holds on to an old token and maybe a dead connection

`backend/ZweisamAuth.kt:51-54`, `backend/ZweisamAuth.kt:76-80`

- The 8 minutes until the next token are a `delay`. It stands still while the phone sleeps. After an hour in the pocket the token has run out, but the app waits for what is left of the 8 minutes. The server then drops the connection, and a translation that is on its way fails with it.
- After a failed try, `delay(wait)` runs to its end, up to 30 seconds, also when the network is back at once. The comment below it says the opposite.
- The library notices a dead connection only after 30 seconds of being awake without an answer. Until then no message comes in, nothing goes out, and no notice shows.

`a2-conversation.md` asks for a new message within 3 seconds after an hour in the pocket, and otherwise for a new Convex client. `progress.md` still has that as open.

**Fix:** measure the token's age with `SystemClock.elapsedRealtime()`, and renew at once when the app comes to the front with an old one. Let a returning network end the pause. Make a new Convex client when the app comes back after more than a minute.

### M3. A full phone closes the app, again and again

`chat/ChatViewModel.kt:164` and `:170`, `dock/DockViewModel.kt:80-83` and `:220`, `speech/VoiceViewModel.kt:139` and `:348`, `AppContainer.kt:52`

Nothing catches an error while saving. When the storage is full, Room throws `SQLiteFullException` and DataStore throws `IOException`, and an uncaught one in a coroutine closes the app. The conversation is saved after every answer of the server, so the app can close at every opening until there is room again. A damaged settings file does the same through `drafts.read()`, because no DataStore has a corruption handler.

**Fix:** catch these errors where the app saves. The conversation goes on without the copy on the phone. If the outbox can't take a message, the text stays in the dock and the app says so. Give all three DataStores a `ReplaceFileCorruptionHandler`.

### M4. If the renewed session can't be stored, the app no longer gets in

`backend/ZweisamAuth.kt:71`

Once the session is 7 days old, every token brings a new session. Storing it happens before the token is handed on, in the same `try`:

- A write error (`IOException`) counts as "no answer". The app asks again and again, and never uses the good token it has.
- An error of the phone's key store is not caught at all. In the renewal it closes the app (`ZweisamAuth.kt:37`), at the start it is tried again every 5 seconds for ever.

**Fix:** storing is a try that may fail. The old session is good for 90 days, so return the token anyway.

### M5. One failed look into the key store deletes unsent messages

`store/SessionStore.kt:63-74`

Any exception while reading the session signs out, and signing out deletes the conversation, the outbox, the draft and a kept recording. The plan wants that when the key is gone. But the key store of older Samsung phones can also fail once and work a moment later, and the code doesn't tell the two apart.

**Fix:** try three times with a short pause. Give up at once only if the key really doesn't fit or is gone (`AEADBadTagException`, `KeyPermanentlyInvalidatedException`, no key under that name).

### M6. A kept recording is overwritten or deleted without being written down

`speech/VoiceViewModel.kt:221-223`, `:299-314`, `:321`, `:333-348`, `speech/SpeechPanels.kt:280-283`

The recording is kept for the case that writing it down fails. All ways out of that case lose it:

- "Yazıya dökemedim" offers only "Yazarak devam et" and "Yeniden konuş". A new recording goes into the same file.
- If the speech model is missing, "Yazıya dök" on a found recording leads to the download, and its "Konuş" records over it.
- Writing down a found recording puts a mark beside it, so that a crash isn't repeated. The mark also stays when it only failed without a crash, and then the next start deletes the recording.

The trigger is a model that the engine refuses, which is rare. That is known at the start of a recording, but shown only at its end, after up to 5 minutes of speaking. The file is also in `cacheDir`, which Android may empty when storage is low.

**Fix:** while a recording is kept, "Yazıya dök" is the main button, also after a failure and after the download. Remove the mark when the attempt ends without a crash. Keep the file in `noBackupFilesDir`.

### M7. Speaking can replace the text that was already written

`chat/ChatPage.kt:101` and `:154`, `dock/DockReducer.kt:195-200`

Where spoken text goes is kept in `remember`, so it is gone after a visit to the settings or after turning the phone. Without a place, spoken text replaces everything. Example: a text is in the dock, the microphone is tapped, nothing is heard, the phone turns, "Yeniden konuş": the written text is gone, and there is no "Geri al".

**Fix:** keep the place in `VoiceViewModel`, together with the state of the panel.

### M8. A message that arrives during full-height editing leaves no notification

`MainActivity.kt:177-187`, `notify/PushService.kt:52`

The full-height editor covers the conversation, but `chatOnScreen` stays true. So the push is dropped, and the message isn't marked as read either. With the phone on silent nothing shows it. If the phone is locked after that, no notification comes, because the server sends only one.

**Fix:** `chatOnScreen` is true only while the conversation can be seen, so not while the editor is open.

### M9. Settings and names look saved before they are

`settings/SettingsViewModel.kt:95-114`, `settings/Others.kt:162-168`

Whether something can be saved is decided by the phone's network, not by the connection to Convex. With a network but without Convex, the sheet closes as if the word were saved, and the call waits in memory. If the app closes first, it is lost without a word. If it fails later, "Kaydedilemedi" shows, but what was typed is gone with the sheet. A rating and the choice of translator that don't get through say nothing at all (`chat/ChatViewModel.kt:214-227`, `dock/DockViewModel.kt:291-302`).

**Fix:** also ask for `connected`, and close the sheet only when the server has answered. Give up after 15 seconds and say so.

### M10. The dock keeps another translator than the one chosen in the settings

`dock/DockReducer.kt:182-184` and `:224-232`, `dock/DockViewModel.kt:86-94`, `:186`, `:291-293`

After sending or deleting, the dock keeps the translator of the last message. The saved one is only applied when it changes on the server. So:

- DeepL is saved and "Başka türlü" is tapped once, which always asks Gemma. From then on Gemma translates every message.
- Gemma is saved and its free allowance runs out once. From then on DeepL translates, the next day too, and DeepL's free characters are a one-time amount.

It lasts until Android closes the app. The settings show the saved translator all the time, and tapping it there changes nothing, because it is already saved.

**Fix:** keep the saved translator in the state, next to the current one, and go back to it whenever a new text starts. The web app has the same finding, so both reducers should stay alike.

## Low

| | Where | What | Fix |
|---|---|---|---|
| L1 | `chat/ChatViewModel.kt:112`, `:132` | If the server's answer was the whole conversation, it grows with new messages, but the screen shows only the newest 30 (or 60, 90) and offers no older ones. The oldest are out of reach until the next connection | Show as many as the answer holds, if that is more |
| L2 | `dock/DockViewModel.kt:97-102` | An action that has nothing to do with the text, such as the saved translator arriving, puts the state's text back into the field. A letter typed in the same moment is lost | Take the field's text into the state first |
| L3 | `store/Outbox.kt:57-70` | A message that the server will never take blocks every later one, and only signing out gets rid of it. The backend's checks make that unlikely today | After some refusals, let the next one go first |
| L4 | `chat/ChatViewModel.kt:203-210`, `chat/MessageList.kt:236-240` | If marking as read fails, it is tried again only when the list moves or changes | Try again after a pause |
| L5 | `MainActivity.kt:123-155` | After signing out, the old view models live on until the activity ends, and keep their subscriptions | A `ViewModelStoreOwner` of its own for each signing in |
| L6 | `notify/Push.kt:92` | If the server refuses the phone's address, the app tries for ever and the switch stays on. `failed` is only set by the phone's side | Set `failed` after some tries |
| L7 | `speech/VoiceViewModel.kt:304`, `asr/src/main/kotlin/com/hypergrapher/zweisam/asr/ModelStore.kt:143` | The speed test's clip is loaded with a call that can't be interrupted. On a bad network the first dictation after the download waits for it, up to 40 seconds. Nothing is lost | `runInterruptible`, as in `WebApi.kt` |
| L8 | `speech/VoiceViewModel.kt:166`, `:209`, `:310`, `:333` | `catch (IllegalStateException)` also catches a cancelled coroutine, because `CancellationException` is one. No visible effect today. A cancelled recording also stays open in the engine until the next one | Rethrow `CancellationException`, and call `cancel()` on the transcription |
| L9 | `app/src/main/res/xml/data_extraction_rules.xml` | The rules name only `root`. From Android 12 on, `allowBackup="false"` doesn't stop a transfer from phone to phone, and as I read Android's code, databases and files are separate domains. Not for the S7 Edge, and not tried | Name `file`, `database`, `sharedpref` and `external` too |
| L10 | `.github/workflows/android.yml` | A change of documents alone builds, tests and publishes a new version. Without the signing secrets, `main` would publish a version with a throwaway key as the latest. The actions are fixed to a tag and not to a commit, also in the job with the signing key | `paths-ignore` for `docs/**` and `*.md`, no release on `main` if `signed` is false, fixed commits |
| L11 | `speech/SpeechPanels.kt:238-252`, `speech/VoiceViewModel.kt:400-401` | While a recording is written down there is no button to stop, and the back button does nothing. A found one is written with one slow core and can take minutes. If the engine ever hangs, only closing the app helps. The recording itself is kept | "Vazgeç", which asks first and offers to keep the recording |
| L12 | `signin/SignInViewModel.kt:21`, `text/Copy.kt:197` | The text says 15 minutes, but the web app's second limit (30 wrong tries) lasts an hour | The web app's new wording |
| L13 | `README.md`, `docs/plan/progress.md` | The README says the app has a sign-in and a speed test. A5 and A6 wait for phone tests, and A6 is still called waiting although it is merged | Bring them up to date |

## Checked and fine

- **Android 8:** every Android and Java function that the released `v0.1.7` calls was looked up in Android 8.0's own classes and in Java 8. The app's own code calls none that is missing. Those in libraries sit behind their version checks, or in code the app doesn't use.
- **Backend:** all names, arguments, limits and answers match the functions in `zweisam-stt`. Numbers go out as `Double`. The same message is never stored twice. The three backend changes that the web review asks for (links and texts in the other language, quotation marks, the pause at sign-in) need no new app: it already shows a refused translation as an error and keeps the text.
- **Sign-in:** the session is sealed with a key from the key store, the token is only in memory, the password goes only to the web app and never follows a redirect. Only the web app's own "signed out" signs out.
- **Leaks:** no key, password or message in the repository, its history, the APK or the crash report. The two addresses in the APK are public ones, as the plan says. `v0.1.7` has the release key and not a throwaway one.
- **TinyASR:** the copy is the same, file by file, as the original at `c2e03f2`, and the bridge is the one from the plan. A handle is never used after its end.
- **Recording:** a call, the lock button, another page and the 5 minutes all end it and keep what was said.

## How it was checked, and what wasn't

Read: all Kotlin and Rust code of this repository except TinyASR's own, the workflow, and the backend functions, sign-in addresses, outbox and dictation of the web app. Also the source code of the Convex library 0.9.0, of the Rust client inside it (0.11.1), and of both UnifiedPush libraries, because several findings depend on what they do. Every finding is confirmed in the code by reading, not by making it happen.

The checks were not run by hand. They passed in GitHub Actions for this commit: `check`, `android-8` and `apk`.

Not checked:

- Anything on the S7 Edge: how long M2 takes in reality, whether notifications arrive after hours, and what Samsung's battery saving does.
- Whether the fast cores are found when the phone has switched them off to save power (`useFastCores` reads their speed at that moment).
- What the production backend and its settings hold.
- TalkBack.
- The checksum of `gradle-wrapper.jar`, because its address was out of reach.
