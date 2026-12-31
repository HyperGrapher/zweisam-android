# Speech with TinyASR

The same engine and models as the web app, at the same version `c2e03f2`, so both write the same text. Here it is a native library instead of WebAssembly.

## What fits

- TinyASR is written in Rust, has no dependencies and is under Apache 2.0.
- It picks its fastest code for the processor by itself. The S7 Edge has an older ARM processor without the newer "dot product" instructions, so it gets the plain NEON code.
- **Only 64-bit** (`arm64-v8a`). It doesn't compile for 32-bit Android. The S7 Edge runs 64-bit apps, although its Chrome is a 32-bit one. Add `x86_64` for the emulator in CI, only in debug builds.

## Building it

- Copy `src/`, `Cargo.toml`, `README.md` and `LICENSE` of TinyASR at commit `c2e03f26442ab2e4b9e14c3919a85eede2f86d84` into `asr/native/tinyasr/`. Don't clone the repository in CI: with its models it has 2 GB. A shallow clone or the archive of that commit is enough for copying. Write the commit into `asr/native/tinyasr/COMMIT`.
- [bridge/](bridge/) goes to `asr/native/bridge/`: `Cargo.toml`, `src/lib.rs` and `TinyAsr.kt`. It is ready and was tried, see below. Commit its `Cargo.lock`.
- One Gradle task in `:asr` runs `cargo build --release --target <abi>` and puts the result into a generated `jniLibs` folder. Its inputs are the two folders, so it runs again only when they change. No Gradle plugin is needed.
- The linker comes from the Android NDK: `CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=<ndk>/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang`, and the same for `x86_64`.
- `RUSTFLAGS=-C link-arg=-Wl,-z,max-page-size=16384`, because newer phones need it.
- R8: keep `com.hypergrapher.zweisam.asr.TinyAsr`.

## Files

| Address below `WEB_URL` | Bytes | SHA-256 | Unpacked |
|---|---|---|---|
| `/asr/c2e03f2/tr-az.tzf.gz` | 31,313,514 | `84120b4649fa4d0d44888ef149d03cac9e4cdfd895d3dd17739f07cc63c85f67` | 37,020,527 |
| `/asr/c2e03f2/fr-de.tzf.gz` | 32,274,593 | `bad824503ae2250abab9004e36e863746e540209e01200a2294314e185a6b226` | 37,013,290 |
| `/asr/c2e03f2/silero_vad.onnx.gz` | 1,936,861 | `4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13` | 2,204,103 |
| `/asr/c2e03f2/tinypar.tpar.gz` | 714,848 | `e8b35212b43fd673de7fd86ced813fe44a2b126132a52b1c394d227e04917f4c` | 809,036 |
| `/asr/clips/tr.wav`, `/asr/clips/de.wav` | | | |

Turkish needs the first, third and fourth file: 34 MB. They come from the web app and not in the APK, so every new APK stays small.

- Load with OkHttp and `Accept-Encoding: identity`, or it unpacks the files by itself and the checksum is wrong.
- Check size and SHA-256, unpack while saving, then rename. Folder: `noBackupFilesDir/asr/c2e03f2/`. Files that are there are not loaded again. Delete other versions.
- The download goes on while the app is open, also on other pages. It never starts without a tap on the microphone.

## The engine

`SpeechEngine` owns `TinyAsr` and **one thread**. Every call goes through it.

1. `load` once, when the conversation opens and the files are there. It took 0.2 seconds on the server.
2. `useFastCores(true)` on that thread if the speed test said so. The library's own threads inherit it.
3. Per recording: `start(models, lang, names)`, `push` with one second of sound at a time **while the person speaks**, `finish`, `end`. The engine writes in blocks of about 20 seconds, so after a long recording only the last block is left.
4. Join the pieces as they come and trim the result. The bridge already puts the spaces.
5. `names` are the entries of `phrases:list` in the person's own language, joined with ", ". Empty means a faster search. The bridge uses the web app's values for both cases (`beam` 1 or 4, weight 3).
6. `end` before the next `start`, and `unload` only after `end`.

A bug in native code closes the whole app, there is no worker that can be replaced as in the browser. That is why the recording is kept on the phone until its text is there, see below.

## Speed test

The clip from `/asr/clips/`, twice per try, the second one counts. Tries: 1, 2 and 4 threads, each on all cores and only on the fast ones. `setThreads` changes the number without loading again. Keep the best and show the time for 10 seconds of speech, as the web app does.

`useFastCores` reads the speed of each core from the phone. If it answers 0, the phone doesn't say it, and only "all cores" counts.

The web app measures the same clip the same way, so the numbers can be compared.

## Recorder

- `AudioRecord`, 16 kHz, mono, 16 bit, source `VOICE_RECOGNITION`. If that doesn't open, `MIC`. Divide by 32,768 for the engine.
- Its own thread with audio priority. 40 ms at a time for the loudness bars, one second at a time for the engine. The formula for the bars is `loudness` in the web app's `recorder.ts`.
- Only silence for 2 seconds: open again with `MIC`.
- Every second of sound is also added to `noBackupFilesDir/recording.pcm`. Delete the file when the text is in the dock, or when the person cancels.
- **Next start with that file:** show `a4/recovered`. "Yazıya dök" writes it down with one thread. If the app closed again while doing that, delete the file and don't ask a third time.
- It ends, and keeps everything said: after 5 minutes, when the app leaves the screen, when another page opens, and when the phone takes away the audio focus, for example for a call. Ask for `AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE` at the start.
- 0.2 seconds more after "Bitir".
- Keep the screen on from the tap until the text is there.
- Show the time left for the last 30 seconds.

## What was tried

On a server with a 2.1 GHz processor, with the real model and the web app's clips, called from Java:

| | |
|---|---|
| Turkish and German clip | no mistakes |
| "Martellys" in the names | found, without the list it wrote "Martelli's" |
| A missing file | an exception with the reason, no crash |
| 5 minutes | written down piece by piece, 0.6 seconds left after the end |
| Speed with 1, 2, 4 threads | 24, 36 and 50 times as fast as speech |
| Emulated ARM processor without the newer instructions | the Turkish clip without a mistake |

The speeds say nothing about the S7 Edge, because the server's processor has instructions the phone lacks.
