package com.hypergrapher.zweisam.asr

/** What [SpeechEngine] needs. `TinyAsr` is the real one, the tests have their own. */
internal interface Recognizer {
    fun load(
        model: String,
        voice: String,
        paragraphs: String,
        threads: Int,
    ): Long

    fun setThreads(
        models: Long,
        threads: Int,
    )

    fun useFastCores(on: Boolean): Int

    fun start(
        models: Long,
        lang: String,
        names: String,
    ): Long

    fun push(
        recording: Long,
        pcm: FloatArray,
        count: Int,
    ): String?

    fun finish(recording: Long): String?

    fun position(recording: Long): Float

    fun end(recording: Long)

    fun unload(models: Long)
}

/**
 * The functions in `lib.rs`. Not safe for several threads: only `SpeechEngine` uses this, always on its one thread.
 * A handle is a pointer, so using one after `end` or `unload` crashes the app.
 */
internal class TinyAsr : Recognizer {
    init {
        System.loadLibrary("zweisam_asr")
    }

    /** Paths of the unpacked files. Throws IllegalStateException with the reason if a file is missing or damaged. */
    external override fun load(
        model: String,
        voice: String,
        paragraphs: String,
        threads: Int,
    ): Long

    external override fun setThreads(
        models: Long,
        threads: Int,
    )

    external override fun useFastCores(on: Boolean): Int

    /** `names` separated by commas, or empty. */
    external override fun start(
        models: Long,
        lang: String,
        names: String,
    ): Long

    /** 16 kHz mono, -1 to 1. Gives back what was written down since the last call, or null. */
    external override fun push(
        recording: Long,
        pcm: FloatArray,
        count: Int,
    ): String?

    external override fun finish(recording: Long): String?

    /** How many seconds are written down. */
    external override fun position(recording: Long): Float

    external override fun end(recording: Long)

    external override fun unload(models: Long)
}
