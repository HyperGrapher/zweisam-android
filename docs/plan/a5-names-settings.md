# A5: Names, settings, photo

**Goal:** the two other pages. After this the app can do what the web app can, except notifications.

Mockups: `a5/*`, web `m5/*`. In the web repository: `src/features/names/`, `settings/`, `profile/`.

## Build

1. Names and words: list, add, change, delete with undo, empty, full at 200.
2. Settings: photo, default translator, scores, DeepL allowance (`usage:refresh`, then `usage:summary`), names, speed test, version, sign out.
3. No "Görünüm", although `a5/*` shows it: the app is dark only, see [design.md](design.md#tokens).
4. The photo: choose, move, zoom, save. Turn it the right way up first (`ExifInterface`), cut it to 320 × 320, JPEG of at most 300,000 bytes, `avatars:upload` with a `ByteArray`. Drawing it again also removes where it was taken. The arithmetic is in the web's `crop.ts`, with tests.
5. The row for notifications comes with A6.

## Checks

- Photos taken in all four directions, and one of 12 megapixels, on the Android 8 emulator.
- A name that was just added is in the next recording and the next translation.

## For Burak

Phone test: add a pet name and say it, choose a photo, look at it on Susi's phone.
