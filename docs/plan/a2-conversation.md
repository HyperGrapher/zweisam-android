# A2: Conversation

**Goal:** all messages, live, also without a connection.

Read: [backend.md](backend.md), [architecture.md](architecture.md#conversation). Mockups: `a2/*`, web `m3/*` except `sent`. In the web repository: `src/features/chat/`.

## Build

1. `messages:list` into Room and from there onto the screen, with 30 more when the person scrolls up.
2. Bubbles with both languages, time, microphone sign, day lines ("Bugün", "Dün", "Pazartesi, 28 Aralık"), and pictures from `avatars:get`.
3. Long texts: the reader's own language whole, the other one two lines with "Almancasının tamamı". Opening keeps the place, closing keeps the button under the finger.
4. The menu on a tap or a long press: copy translation, copy both, and the two ratings on received messages.
5. Read marks: a message counts as read when it is on screen and the app is in front. At most 100 ids at once.
6. First opening: at the first unread message, otherwise at the end. A new message scrolls only if the person is at the end, otherwise the button "Yeni mesaj" appears.
7. The notice about the connection, after 3 seconds, or at once if the phone has no network.
8. Loading and empty states.

## Checks

- 500 messages with some of 8,000 characters scroll without stutter in a release build. Measure it on the emulator, and Burak looks at it on the phone.
- An answer after a reconnect leaves no hole and no double in the list.
- After an hour in the pocket, opening the app shows a new message within 3 seconds. If it takes longer, make a new Convex client when the app comes back after more than a minute. `ConvexClientWithAuth` takes a factory for its connection, through which the old one can be kept and closed.

## For Burak

Phone test: read along while Susi writes, open a long message in both languages, rate one, flight mode, open the app.
