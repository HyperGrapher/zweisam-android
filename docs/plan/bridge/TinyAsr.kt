package com.hypergrapher.zweisam.asr

/**
 * The functions in `lib.rs`. Not safe for several threads: only `SpeechEngine` uses this, always on its one thread.
 * A handle is a pointer, so using one after `end` or `unload` crashes the app.
 */
internal class TinyAsr {
    init {
        System.loadLibrary("zweisam_asr")
    }

    /** Paths of the unpacked files. Throws IllegalStateException with the reason if a file is missing or damaged. */
    external fun load(model: String, voice: String, paragraphs: String, threads: Int): Long
    external fun setThreads(models: Long, threads: Int)
    external fun useFastCores(on: Boolean): Int

    /** `names` separated by commas, or empty. */
    external fun start(models: Long, lang: String, names: String): Long
    /** 16 kHz mono, -1 to 1. Gives back what was written down since the last call, or null. */
    external fun push(recording: Long, pcm: FloatArray, count: Int): String?
    external fun finish(recording: Long): String?
    /** How many seconds are written down. */
    external fun position(recording: Long): Float
    external fun end(recording: Long)
    external fun unload(models: Long)
}
