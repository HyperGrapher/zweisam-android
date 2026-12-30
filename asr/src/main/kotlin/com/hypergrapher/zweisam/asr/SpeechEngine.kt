package com.hypergrapher.zweisam.asr

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

const val SAMPLE_RATE = 16_000

/** The unpacked files on the phone. */
data class ModelFiles(
    val model: File,
    val voice: File,
    val paragraphs: File,
)

/** How the engine uses the phone's processor. */
data class Setup(
    val threads: Int,
    val fastCores: Boolean,
)

/**
 * Owns TinyASR and the one thread that may touch it. Everything here can be called from any thread: the calls line up
 * and run one after the other.
 */
class SpeechEngine(
    /** Called on the engine's thread, when it is first needed. */
    open: () -> Recognizer,
) {
    constructor() : this(::TinyAsr)

    private val thread = Executors.newSingleThreadExecutor { Thread(it, "speech") }.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + thread)

    // Only used on `thread`, from here to `current`.
    private val native by lazy(LazyThreadSafetyMode.NONE, open)
    private var models = 0L
    private var current: Transcription? = null
    private var loaded: ModelFiles? = null

    /** Throws [IllegalStateException] if a file is missing or damaged. Replaces what was loaded before. */
    suspend fun load(
        files: ModelFiles,
        setup: Setup = Setup(threads = 1, fastCores = false),
    ) {
        withContext(thread) { loadNow(files, setup) }
    }

    /** Loads unless these files are loaded already. */
    suspend fun ensure(
        files: ModelFiles,
        setup: Setup,
    ) {
        withContext(thread) {
            if (models == 0L || loaded != files) loadNow(files, setup)
        }
    }

    private fun loadNow(
        files: ModelFiles,
        setup: Setup,
    ) {
        unloadNow()
        models = native.load(files.model.path, files.voice.path, files.paragraphs.path, 1)
        loaded = files
        setUpNow(setup)
    }

    /** False if the phone doesn't say which cores are the fast ones. Then nothing has changed. */
    suspend fun setUp(setup: Setup): Boolean = withContext(thread) { setUpNow(setup) }

    suspend fun unload() = withContext(thread) { unloadNow() }

    /** Starts to write down one recording. Another one that is still open ends without a text. */
    fun listen(
        lang: Lang,
        names: List<String> = emptyList(),
    ): Transcription = Transcription().also { it.start(lang, names) }

    private fun setUpNow(setup: Setup): Boolean {
        check(models != 0L) { "No model is loaded" }
        current?.close()
        // The library's threads inherit the cores of this one, so the cores come first and then new threads.
        val cores = native.useFastCores(setup.fastCores)
        if (setup.fastCores && cores == 0) return false
        native.setThreads(models, setup.threads)
        return true
    }

    private fun unloadNow() {
        current?.close()
        if (models != 0L) native.unload(models)
        models = 0L
        loaded = null
    }

    /** One recording. Give it about one second of sound at a time, while the person speaks. */
    inner class Transcription internal constructor() {
        private var handle = 0L
        private var failure: Exception? = null
        private val text = StringBuilder()
        private val written = MutableStateFlow(0f)

        /** How many seconds are written down. */
        val seconds: StateFlow<Float> = written.asStateFlow()

        internal fun start(
            lang: Lang,
            names: List<String>,
        ) = post {
            check(models != 0L) { "No model is loaded" }
            current?.close()
            handle = native.start(models, lang.code, names.joinToString(", "))
            current = this
        }

        /**
         * 16 kHz, mono, -1 to 1. Don't change the array afterwards. Whoever has the sound faster than the phone can
         * write it down waits for the [Job], or it all piles up in memory.
         */
        fun push(pcm: FloatArray) =
            post {
                if (handle != 0L) {
                    native.push(handle, pcm, pcm.size)?.let(text::append)
                    written.value = native.position(handle)
                }
            }

        /** Writes down the rest and gives back the whole text. It is empty if nobody spoke. */
        suspend fun finish(): String =
            try {
                withContext(thread) {
                    try {
                        failure?.let { throw it }
                        check(handle != 0L) { "The recording has already ended" }
                        native.finish(handle)?.let(text::append)
                        text.trim().toString()
                    } finally {
                        close()
                    }
                }
            } catch (e: CancellationException) {
                cancel()
                throw e
            }

        fun cancel() = post { close() }

        /** Only on the engine's thread. */
        internal fun close() {
            if (handle != 0L) native.end(handle)
            handle = 0L
            if (current === this) current = null
        }

        /** What goes wrong here is told by [finish]. */
        private fun post(work: () -> Unit): Job =
            scope.launch {
                if (failure != null) return@launch
                try {
                    work()
                } catch (e: IllegalStateException) {
                    failure = e
                    close()
                }
            }
    }
}
