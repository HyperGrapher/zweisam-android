# A1: Look and sign-in

**Goal:** the app looks like Zweisam, and Burak is signed in with a live connection.

Read: [design.md](design.md), [sign-in.md](sign-in.md), [backend.md](backend.md). Mockups: `a1/*`, web `m1/*`, web `m2/empty`.

## Build

1. `ZweisamTheme` with all tokens, font, icons, logo, and the shared parts: buttons, field, switch of two, sheet, note, toast, rows, page with title and back button. One screenshot shows them all, light and dark.
2. `Copy.kt` with its tests.
3. `SessionStore`, `WebApi`, `ZweisamAuth`, `AppContainer` with the Convex client.
4. The sign-in page with all states: ready, busy, wrong, locked, failed, and with the keyboard open.
5. After signing in: header with the partner's name, the empty conversation, and for now "Çıkış yap" behind the button in the header, as the web app had it at that time.
6. The speed page moves to a long press on the logo and stays until A4.
7. R8 rules for the Convex library.

## Checks

- Everything under "Done when" in [sign-in.md](sign-in.md).
- The Android 8 test creates the real Convex client.
- The release APK, with R8, signs in on the phone.

## For Burak

- Before: merge the web app's pull request, and set `CONVEX_URL`.
- Phone test: wrong password once, sign in, close the app, flight mode, open it, flight mode off, sign out.
