# A0: Foundation and speed check

**Goal:** an APK that Burak can install from GitHub, and a number that says whether the native app is worth building.

Read: [architecture.md](architecture.md), [speech.md](speech.md), [ci.md](ci.md). Mockups: `a0/speed`, `a0/crash`.

## Build

1. The Gradle project with `:app` and `:asr`, version catalog, Spotless, lint rules, `.gitignore` with keystores and `local.properties`.
2. TinyASR and the bridge in `:asr`, built by one Gradle task.
3. `SpeechEngine` with its one thread, the download with checksums, the recorder, the speed test. All of it stays for A4, so build it properly, with tests.
4. The speed page `a0/speed`: loads the Turkish model, shows its progress, runs the clip in all six tries, then lets Burak speak for 10 seconds and shows the text and the time. A button copies all numbers with the phone's name and Android version. No sign-in and no Convex.
5. The crash report `a0/crash`.
6. The workflow with all five jobs, the first `dev-pr-<n>` release and the comment.
7. App icon and name.

## Checks

- The emulator with Android 8 runs the app, and the Turkish clip gives the right sentence.
- The APK has only `arm64-v8a`, no x86.
- A damaged file is loaded again and doesn't crash the app. A lost connection offers another try.
- Installing a second build over the first one works.

## For Burak

- Before: [environment.md](environment.md), "Before A0".
- Phone test: install the APK, run the test, speak a few sentences, send the copied numbers. Then open the web app on the same phone, settings, "Hız testi", and note its number.
- **Decide.** A good reason to go on: the native app needs at most half the time of the web app, or the web app's waiting time bothers you. If both are about the same, the web app is enough for now, and this repository can rest.
