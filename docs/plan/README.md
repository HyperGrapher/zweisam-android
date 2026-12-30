# Zweisam for Android: implementation plan

Written on 30 December 2026 against the web app at commit `063b2a7`, where all of its milestones M0 to M6 are merged.

## Is it worth it?

The web app already does everything on the S7 Edge. A native app gains:

1. **Speed of speech recognition.** It runs as 64-bit code on the phone's fast cores, instead of inside a browser. How much that brings on the S7 Edge is unknown, so A0 measures it first.
2. **Safety for the future.** The phone's Chrome stays at version 138, and the web will move on.
3. **Things a web page can't do:** the last messages are there without a connection, a recording survives a crash, and text from other apps can be translated (A7).

It costs a second app to keep up. Every new feature then has to be built twice.

**So A0 is a test.** It ends with a number for the same clip that the web app's "Hız testi" uses, on the same phone. Burak compares them and decides whether A1 to A6 are worth building.

## Decisions

| Topic | Decision |
|---|---|
| Who it is for | Burak's phone first. The app also works in German, because the text and the backend have it anyway |
| Backend | The web app's Convex deployment, unchanged. Same messages, names, settings and pictures. See [backend.md](backend.md) |
| Convex library | `dev.convex:android-convexmobile`, 0.9.0 or newer. Runs from Android 8.0 on |
| Sign-in | Same email and password. The web app gets two small addresses for it. See [sign-in.md](sign-in.md) |
| Speech | TinyASR as a native library, built from source, 64-bit only. See [speech.md](speech.md) |
| Notifications | The same web push the backend already sends. No Firebase project and no change in the backend. See [notifications.md](notifications.md) |
| Structure | Two Android modules, `:app` and `:asr`. One activity, no navigation library, dependencies wired by hand |
| Look | [Mockups](../mockups/README.md) and [design.md](design.md) |
| Versions | `minSdk` 26, `targetSdk` 36. Application id `com.hypergrapher.zweisam` |
| Shipping | A signed APK per pull request on GitHub, installed by hand. No Play Store. See [ci.md](ci.md) |

## Milestones

Do them in this order. Each one leaves something that works.

| | Milestone | Result |
|---|---|---|
| [A0](a0-foundation.md) | Foundation and speed check | An installable APK that measures the speech recognition on the phone. **Burak decides whether to go on** |
| | [Web changes](../prompts/web-changes.md) | One small pull request in the web repository. Needed before A1 can be tried |
| [A1](a1-sign-in.md) | Look and sign-in | The app's own look, sign-in, live connection |
| [A2](a2-conversation.md) | Conversation | Read all messages, live, also without a connection |
| [A3](a3-write-translate.md) | Write, translate, send | Everything the web app's dock can do, except speaking |
| [A4](a4-voice.md) | Voice | Record and write down on the phone |
| [A5](a5-names-settings.md) | Names, settings, photo | The two other pages |
| [A6](a6-notifications.md) | Notifications | From here on the app replaces the web app on this phone |
| [A7](a7-extras.md) | Android extras, optional | Only the parts that Burak picks |

Reading comes before writing, the other way round than in the web app, because here the messages are already there.

## The same features as the web app

| Web app | Here |
|---|---|
| Sign-in, one person per device, new password signs out | A1 |
| Conversation, own language large, other language short with "Almancasının tamamı", pictures, read marks, copy, ratings | A2 |
| Waiting messages, notice without a connection | A2, A3 |
| Dock, draft that survives, full-height editor, long texts in parts | A3 |
| Gemma and DeepL with a switch, compare, check back, say it differently, moving on when one is used up | A3 |
| Voice up to 5 minutes, written down while speaking, more speech at the cursor | A4 |
| Names and pet names for speech and translation | A4 uses them, A5 edits them |
| Settings, scores, DeepL allowance, speed test, profile picture | A5 |
| Notifications without content, switch in the settings | A6 |
| Install hint, `/names` and `/settings` as addresses, desktop layout | Not needed |

## How to work

- Read `CLAUDE.md`, this file, the milestone file, and the files the milestone names. Open its mockups before writing any UI.
- Branch `a0-foundation`, `a1-sign-in` and so on, from `main`. One PR per milestone, titled `A0: Foundation and speed check`.
- The web app is the reference for behaviour. Its repository is public: `git clone https://github.com/HyperGrapher/zweisam-stt`. Read the files that a milestone names there. Carry the logic over, not the React code.
- When a library's real API differs from this plan, follow the library and note the difference in `progress.md`.
- Take the newest stable versions. The versions in [architecture.md](architecture.md#libraries) build together today.
- When a milestone needs something from Burak, finish everything else, then list it in the PR under "For Burak".
- PR description: what changed, how it was checked, each new screen beside its mockup, "For Burak", and a short phone test: numbered steps with what he should see.
- You can't touch the phone. Say in the PR what only the phone test can show.

## What was tried for this plan, and what wasn't

Tried on a server on 30 December 2026:

- TinyASR compiles for 64-bit Android. It does not compile for 32-bit Android.
- The bridge in [bridge/](bridge/) compiles for 64-bit Android, and on a normal Java machine it wrote both test clips without a mistake, took names into account and got through 5 minutes.
- TinyASR wrote the Turkish clip without a mistake on an emulated ARM processor without the newer instructions, which is the kind of processor in the S7 Edge.
- The two addresses in the [web changes](../prompts/web-changes.md) work in a copy of the web app, with a stand-in for Convex.
- The sign-in class in [sign-in.md](sign-in.md) and the message list in [backend.md](backend.md) compile with Convex 0.9.0, and five tests with the library's own stand-in passed on a normal Java machine.
- The Convex library and both notification libraries were opened: their lowest Android version, processors and addresses fit.

Not tried: anything on a phone or an Android emulator, the speed on the S7 Edge, a notification, and the mockups in a real browser.
