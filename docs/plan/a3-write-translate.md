# A3: Write, translate, send

**Goal:** everything the web app's dock can do, except speaking. From here on the app is useful every day.

Read: [architecture.md](architecture.md#dock), [backend.md](backend.md). Mockups: `a3/*`, web `m2/*`, web `m3/sent`, `m3/offline`. In the web repository: `src/features/dock/`, `src/features/chat/outbox.ts` and `use-outbox.ts`.

## Build

1. The reducer with all its tests.
2. Dock closed, writing, and the full-height editor, with one text for both sizes. More than 6 lines or 240 characters count as long. Word count, limit of 8,000 characters, undo.
3. The draft survives a closed app.
4. Translating, with parts for long texts (`translate:progress`).
5. Preview with the switch between Gemma and DeepL, compare, check back, say it differently, copy, edit. Results per engine are kept until the text changes. The last choice is saved with `settings:setEngine`.
6. Errors: failed, used up with the notice, old translation kept.
7. Sending through the outbox.
8. The phone's back button: editor to small box, preview to writing, writing to closed.

## Checks

- Every state in the web's mockups has a screenshot at 360 × 640, also with the keyboard open.
- Closing the app while a message waits: it goes out at the next start, once.
- An answer for an older text is ignored.
- A translation that loses its connection ends in the error state, not in endless waiting.

## For Burak

Phone test: a short and a very long text, both engines, compare, the editor with the Samsung keyboard and its suggestions, a message in flight mode.
