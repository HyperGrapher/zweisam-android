# Notifications

The backend sends web push, which is encrypted for each device. An Android app can receive exactly that, so **nothing changes in the backend, and no Firebase project is needed.**

Two libraries from the UnifiedPush project do it:

- `org.unifiedpush.android:connector` (3.3.6 today) makes the keys, receives and decrypts.
- `org.unifiedpush.android:embedded-fcm-distributor` (3.1.0 today) signs up with Google Play services the way Chrome does, with the backend's own VAPID key.

The address it gets begins with `https://fcm.googleapis.com/fcm/send/`. The backend already accepts that one (`convex/lib/push.ts`), because Chrome's subscriptions look the same.

This is not Google's documented way for apps. If it stops working one day, the other way is a Firebase project, the `firebase-messaging` library and a second sender in `convex/pushSend.ts`. Don't build that now.

## Signing up

1. After signing in, if notifications are allowed and the switch isn't off: read `push:config`. Without a `key` there are no notifications, and the switch is hidden.
2. `UnifiedPush.saveDistributor(context, context.packageName)`, then `UnifiedPush.register(context, vapid = key)`. Always this app itself, never another push app on the phone, so there is nothing to choose.
3. `PushService.onNewEndpoint` gets `url`, `pubKeySet.pubKey` and `pubKeySet.auth`. Store them, then call `push:subscribe` with `endpoint`, `p256dh` and `auth`. If that fails, try at the next app start.
4. Do 1 to 3 at every app start. It costs little and repairs whatever drifted apart. A changed address comes through `onNewEndpoint` by itself.

Sign-out and the switch: `push:unsubscribe` with at most 2 seconds of patience, then `UnifiedPush.unregister`. When a session ends by a 401, only the second part is possible.

**Permission.** Android 8 to 12 has none, so on the S7 Edge the notifications are on from the start. From Android 13 on, show `a6/notify-ask` once, after the first message and in a calm moment, then ask the system.

## Showing one

- The payload is `{ title, lang, unread }`. Never who and what. Show nothing if `PushMessage.decrypted` is false.
- One channel `messages`, high importance, named "Yeni mesajlar" / "Neue Nachrichten".
- Always the same id, so there is one notification and not a pile. `setNumber(unread)`, `setAutoCancel(true)`, it alerts again each time.
- Small icon: one colour, from the web app's `public/badge-96.png`, as a vector.
- Not while the conversation is on screen.
- `messages:unread` at 0: take it away.
- A tap opens the conversation, also when the app was on another page.

## Two apps on one phone

Burak's phone may still have the web app installed. Then every message rings twice. The PR for A6 has to tell him: switch notifications off in the web app's settings, or delete it from the home screen.

## Tests

- What the connector gives fits the two patterns in `convex/push.ts`: `^[\w-]{87}=?$` for the key and `^[\w-]{22}(==)?$` for `auth`.
- A payload shows the title and the number, and the same id twice.
- Only the phone can show that a message arrives. Phone test: locked screen, app closed by swiping, phone untouched for an hour, flight mode and back.
