# A4: Voice

**Goal:** speak, wait a moment, fix, translate.

Read: [speech.md](speech.md). Mockups: `a4/*`, web `m4/*`. In the web repository: `src/features/speech/use-speech.ts` and `speech-panel.tsx`.

## Build

1. The microphone in the dock and "Konuşarak ekle" in the editor. Spoken text goes to the cursor, with spaces where they belong (`insert` in the web's reducer).
2. The permission: the system's question at the first tap. Refused for good leads to `a4/mic-blocked`.
3. The download panel, with writing possible in the meantime.
4. Recording with bars, time, "Vazgeç" and "Bitir", up to 5 minutes.
5. Writing down, with progress after long recordings. A text of more than 6 lines opens in the editor.
6. "Bir şey duyamadım" and the other errors.
7. The kept recording and `a4/recovered`.
8. Names from `phrases:list` for the recognition.
9. The speed page goes away. Its test runs once in the background after the download, and stops when somebody speaks.

## Checks

- On the Android 8 emulator: the clip, 5 minutes of it in one-second pieces, and a recording that is found again after the app was killed.
- A call, the home button and another page end the recording and keep the text.
- "Vazgeç" leaves no file behind.
- The memory of the app stays under 300 MB while writing down 5 minutes.

## For Burak

Phone test: 10 seconds, 3 minutes, and once with music playing. Fill in the waiting times in `progress.md`. For the 3 minutes, check that no words are missing.
