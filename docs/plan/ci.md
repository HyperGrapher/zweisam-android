# Building and shipping

Burak's computer can't run the Android tools, and there is no cable to the phone. GitHub builds, and he installs from the phone's browser.

`HyperGrapher/flove` does the same for the same phone, and it is public. Read its `.github/workflows/` and take what fits. It is bigger than what is needed here: no test shards, no second app and no map job.

## One workflow, `android.yml`

On a pull request to `main` and on a push to `main`.

| Job | Does |
|---|---|
| `check` | `./gradlew check`: Spotless, lint, unit tests, screenshots |
| `android-8` | API 26 emulator (`system-images;android-26;default;x86_64`, with KVM). Installs the debug build and walks through every page with a container of fakes, creates the real Convex client so that its native library loads, and lets TinyASR write down the Turkish clip |
| `apk` | Builds TinyASR for `arm64-v8a`, then the signed release APK |
| `publish` | After the other three. For a pull request a pre-release `dev-pr-<n>`, replaced with every push and deleted when it closes. For `main` a release `v0.1.<n>` |
| `report` | One comment in the pull request, always the same one: result, link to the APK, failed tests by name |

- Every release holds one APK, `arm64-v8a`, for Burak's phone. Susi uses the web app. The two builds for the emulator are never published.
- `versionCode` is the run number, so a newer build always installs over an older one.
- Build with R8 in both cases, so that the APK Burak tests is the one he keeps.
- Lint: `NewApi`, `MissingPermission` and `InlinedApi` are errors, `checkDependencies = true`.
- Cache Gradle, the Rust output and the speech model. Maven Central often answers 429 when several jobs start at once: `systemProp.org.gradle.internal.repository.max.tentatives=7`.
- Pull requests from forks get no secrets and publish nothing. Only the `apk` job sees the signing secrets, only `publish` may write releases, only `report` may write comments.
- Without the signing secrets the build still passes, with a debug key, and the comment says so.

## Public APKs

The repository is public, so everybody can download the APK. That is acceptable: it holds two public addresses and no secret, and nobody gets in without a password. It is the same as with the website.

## Crash report

There is no logcat for Burak. The app writes a crash to a file: version, phone, Android version, stack trace, no message text. The next start shows `a0/crash` with a button to copy it. Exception messages can hold private text, so leave out the message of every exception that isn't a linkage error (`NoSuchMethodError` and the like). Native crashes don't come through this way. The kept recording shows those in the speech part.
