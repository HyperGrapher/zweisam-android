# What Burak sets up

Names only. Never put a value into this repository, an issue, a PR or a chat.

## Before A0

**1. A key for signing.** Without it, every new APK would first need the old one deleted. Make a new one, the same way as for Flove. Keep the file and the password safe: without them, no update can be installed over the app.

```
keytool -genkeypair -v -keystore zweisam-release.jks -alias zweisam -keyalg RSA -keysize 4096 -validity 10000
```

Then in this repository on GitHub: Settings, Secrets and variables, Actions, tab **Secrets**:

| Secret | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | the file as base64. In PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("zweisam-release.jks"))` |
| `ANDROID_KEYSTORE_PASSWORD` | the password you chose |
| `ANDROID_KEY_ALIAS` | `zweisam` |
| `ANDROID_KEY_PASSWORD` | the same password, unless you typed another one |

**2. One address.** Same page, tab **Variables**:

| Variable | Value | From |
|---|---|---|
| `WEB_URL` | the address of the web app, without a slash at the end | A0 |
| `CONVEX_URL` | the **production** address in the Convex dashboard, it ends in `.convex.cloud` | A1 |

Both are visible in the web app anyway, so they are not secrets. The tab **Secrets** works too, and Burak has `WEB_URL` there: the workflow reads `vars.X || secrets.X`. Do the same for `CONVEX_URL` in A1. The Convex address is not in Vercel's settings, because the build fills it in there.

**3. The coding agent's environment.** The one for Flove works here too. Add these addresses to its list: `static.rust-lang.org`, `index.crates.io`, `static.crates.io`, `raw.githubusercontent.com`. The Android NDK comes from `dl.google.com`, which is already in the list.

## Before A1

Merge the web app's pull request from [web-changes.md](../prompts/web-changes.md). It needs no new variable.

## Before A6

`VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY` and `VAPID_SUBJECT` have to be in Convex. They are the web app's own values from its `pnpm push:setup`. If notifications already work in the web app, there is nothing to do.

## In the code

`BuildConfig.WEB_URL` and `BuildConfig.CONVEX_URL` come from environment variables, then from `local.properties`, else they are empty. A build without them has to work and say on the first page that the addresses are missing.
