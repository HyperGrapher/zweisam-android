# zweisam-android

The Android app for [Zweisam](https://github.com/HyperGrapher/zweisam-stt), a chat for two people in Turkish and German. Kotlin and Jetpack Compose. It shares messages, names and settings with the web app.

So far there are the sign-in (A1) and a speed test for the speech recognition (A0). The APK of every pull request is under [Releases](https://github.com/HyperGrapher/zweisam-android/releases).

The plan is in [docs/plan](docs/plan/README.md), the screens are in [docs/mockups](docs/mockups/README.md).

## Building

JDK 21, the Android SDK with NDK 28.2.13676358, and [rustup](https://rustup.rs). Rust itself and its Android targets come by themselves.

```
./gradlew check                    # formatting, lint, unit tests, screenshots
./gradlew spotlessApply            # formats
./gradlew recordRoborazziDebug     # writes the screenshots anew, then look at them
./gradlew :app:assembleRelease
```

`WEB_URL` comes from the environment or from `local.properties`. Without it the app starts and says that it is missing.

The font is [Figtree](https://github.com/erikdkennedy/figtree) (SIL Open Font License), the speech recognition is [TinyASR](https://github.com/dkaraush/tinyasr) (Apache 2.0). Their licences are in `app/src/main/assets/licences`.
