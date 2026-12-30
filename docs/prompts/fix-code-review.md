# Prompt: fix the code review

Paste this into Claude Code with this repository attached. It makes the first pull request. After merging that one, paste it again for the second.

```
Read CLAUDE.md, docs/reviews/2026-12-31-code-review.md, docs/plan/README.md, docs/plan/sign-in.md, docs/plan/backend.md and docs/plan/a2-conversation.md.

Fix the findings of the review in two pull requests. The first has M1 to M10, on the branch fix/review-1. The second has L1 to L13, on the branch fix/review-2. If the first one is already merged, do the second. Never both at once.

Before you change something, look at the place in the code and make sure the finding is true. If one is wrong or already fixed, leave the code alone and say so in the pull request. Don't add features, don't change the design, and don't touch the backend.

For the first pull request:

- M1: a message is also shown as waiting when it has been in the outbox for more than 2 seconds. A message that arrives quickly must never flicker into waiting. It changes by itself, without a new message or a scroll.
- M2: the token's age counts the time asleep (SystemClock.elapsedRealtime, passed in so that a test can set it). Coming to the front with an old token renews it at once. A network that comes back ends the pause between two tries. When the app comes back after more than a minute, it gets a new Convex client as a2-conversation.md describes, and the old one is closed. Take care of what still hangs on the old client: a message being sent must go out through the new one, exactly once, and Outbox.deliver must not wait for an answer from a closed client. A translation that is still running when the app comes back should not be cut off if the connection is alive.
- M3: an error while saving never closes the app. Without room for the message, the text stays in the dock and the app says it. Use wording that is already in Copy.kt if it fits.
- M4: if the new session can't be stored, use the token anyway and try to store it next time.
- M5: three tries with a short pause before signing out. At once only if the key is gone or doesn't fit.
- M6: a kept recording is only deleted when its text is in the dock, when the person deletes it, on signing out, or when the app crashed while writing it down. "Yazıya dök" is offered after a failure and after the download. An app update must find a recording that is still in the old place.
- M7: the place for spoken text lives in VoiceViewModel and survives the settings page and turning the phone.
- M8: chatOnScreen is false while the full-height editor is open. When it closes, the notification goes away as it does today.
- M9: the sheet closes when the server has answered. Until then its button is busy. After 15 seconds without an answer it says "Kaydedilemedi" and keeps what was typed. A rating or a translator that could not be saved says "Kaydedilemedi" too.
- M10: the saved translator is in the state next to the current one, and every new text starts with it: after sending, after deleting, after an edit and after new speech. A tap on the switch changes both at once. If the web repository HyperGrapher/zweisam-stt has already fixed its reducer.ts, do it the same way and carry over its tests.

Write a test for each of M1 to M7 and M10 that fails before the fix. No tests for the rest, except where something could be lost.

For the second pull request, follow the column "Fix" in the table. For L10 look up the commit of each action's current tag yourself. Keep the Android 8 job in place. For L12 take the wording from src/lib/copy.ts in the web repository, or leave the text as it is if it hasn't changed there.

If a screen changes, record its screenshot anew and look at it. Then run ./gradlew check. The android-8 job has to be green before you call it finished.

At the end update docs/plan/progress.md: what was fixed, what was not and why. Open the pull request with what changed, how you checked it, and a short phone test with what I should see. For the first one that is at least: write to Susi right after the phone lay untouched for an hour, and get a message from her while the full-height editor is open on a silent phone and then lock it. I merge it myself.
```
