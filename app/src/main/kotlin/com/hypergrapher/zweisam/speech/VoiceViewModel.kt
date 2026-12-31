package com.hypergrapher.zweisam.speech

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.asr.MicrophoneException
import com.hypergrapher.zweisam.asr.ModelFiles
import com.hypergrapher.zweisam.asr.ModelState
import com.hypergrapher.zweisam.asr.ModelStore
import com.hypergrapher.zweisam.asr.PIECES_PER_SECOND
import com.hypergrapher.zweisam.asr.Recorder
import com.hypergrapher.zweisam.asr.SAMPLE_RATE
import com.hypergrapher.zweisam.asr.Setup
import com.hypergrapher.zweisam.asr.SpeechEngine
import com.hypergrapher.zweisam.asr.SpeedTest
import com.hypergrapher.zweisam.asr.fastest
import com.hypergrapher.zweisam.dock.Selection
import com.hypergrapher.zweisam.store.saved
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

const val BARS = 20

/** Every second piece of 40 ms moves the bars, that is 12 times a second. */
private const val PIECES_PER_BAR = 2
private const val BYTES_PER_SECOND = 2 * SAMPLE_RATE
private const val FULL_SCALE = 32_768f
private const val MS_PER_SECOND = 1000.0

/** A kept recording is written down slowly and safely, in case the fast way is what closed the app. */
private val CAREFUL = Setup(threads = 1, fastCores = false)

sealed interface SpeechState {
    /** The dock shows the text. */
    data object Off : SpeechState

    data class Download(
        val bytes: Long,
        val totalBytes: Long,
        val step: Step,
    ) : SpeechState {
        enum class Step { Loading, Ready, Failed }
    }

    data class Recording(
        val seconds: Int = 0,
        val levels: List<Float> = List(BARS) { 0f },
    ) : SpeechState

    data class Writing(
        /** How much of [total] is written down, in seconds. */
        val written: Float,
        val total: Float,
    ) : SpeechState

    data class Problem(
        val what: What,
    ) : SpeechState {
        enum class What { Nothing, Blocked, Broken, Failed }
    }

    /** A recording that has no text yet: the app closed, or writing it down [failed]. */
    data class Recovered(
        val seconds: Int,
        val failed: Boolean = false,
    ) : SpeechState

    /** The screen stays on, and the back button does nothing. */
    val busy get() = this is Recording || this is Writing
}

/** The speed test in the settings. */
sealed interface SpeedRow {
    /** How long 10 seconds of speech take, or null if that was never measured. */
    data class Idle(
        val seconds: Double? = null,
    ) : SpeedRow

    data object Testing : SpeedRow

    /** The model isn't on the phone yet. */
    data object Missing : SpeedRow
}

/** From the tap on the microphone to the text, as the web app's `use-speech.ts`. */
class VoiceViewModel(
    /** Null without the web app's address. */
    private val models: ModelStore?,
    private val engine: SpeechEngine,
    private val recorder: Recorder,
    private val settings: SpeechSettings,
    private val lang: Lang,
    /** The names and words in my language. */
    names: Flow<List<String>>,
    /** Completes when somebody signs out. */
    signedOut: suspend () -> Unit,
    /** Where the text goes: at a place, or without one instead of what is there. */
    private val heard: (String, Selection?) -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val current = MutableStateFlow<SpeechState>(SpeechState.Off)
    val state: StateFlow<SpeechState> = current.asStateFlow()

    private val speedRow = MutableStateFlow<SpeedRow>(SpeedRow.Idle())
    val speed: StateFlow<SpeedRow> = speedRow.asStateFlow()

    private val known = names.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val visible = MutableStateFlow(false)

    /** Marks that writing down the kept recording has been tried once. */
    private val tried = File(recorder.file.path + ".tried")

    /** Where the next spoken text goes. Without a place it replaces what is there. */
    var target: Selection? = null

    private var talk: Job? = null
    private var panel: Job? = null
    private var test: Job? = null

    init {
        recover()
        viewModelScope.launch { prepare() }
        viewModelScope.launch { speedRow.value = SpeedRow.Idle(settings.seconds()) }
        viewModelScope.launch {
            signedOut()
            cancel()
        }
    }

    /** A recording without its text is offered again, once. */
    private fun recover() {
        val seconds = keptSeconds()
        when {
            seconds == 0 || tried.exists() -> discardRecording()
            else -> current.value = SpeechState.Recovered(seconds)
        }
    }

    /** Loads the engine as soon as the files are there, and measures the phone once. */
    private suspend fun prepare() {
        val models = models ?: return
        val files =
            models.state
                .filterIsInstance<ModelState.Ready>()
                .first()
                .files
        val saved = settings.setup()
        try {
            engine.ensure(files, saved ?: CAREFUL)
        } catch (_: IllegalStateException) {
            return models.discard()
        }
        // Never beside a recording: the engine writes down only one at a time.
        if (saved == null && talk?.isActive != true) test = viewModelScope.launch { measure(models) }
    }

    private suspend fun measure(models: ModelStore) {
        // In the background the phone only gives slow cores, and the numbers would be wrong.
        visible.first { it }
        val before = speedRow.value
        speedRow.value = SpeedRow.Testing
        var after = before
        try {
            val clip = models.clip()
            SpeedTest(engine).run(clip, lang).toList().fastest()?.let {
                engine.setUp(it.setup)
                val seconds = it.ms!! / MS_PER_SECOND
                saved { settings.save(it.setup, seconds) }
                after = SpeedRow.Idle(seconds)
            }
        } catch (_: IOException) {
            // Next time.
        } catch (_: IllegalStateException) {
            // Next time.
        } finally {
            speedRow.value = after
        }
    }

    /** "Hız testi" in the settings. */
    fun testSpeed() {
        if (test?.isActive == true || talk?.isActive == true) return
        val models = models
        val ready = models?.state?.value as? ModelState.Ready
        if (models == null || ready == null) {
            speedRow.value = SpeedRow.Missing
            return
        }
        test =
            viewModelScope.launch {
                try {
                    engine.ensure(ready.files, settings.setup() ?: CAREFUL)
                } catch (_: IllegalStateException) {
                    speedRow.value = SpeedRow.Missing
                    return@launch models.discard()
                }
                measure(models)
            }
    }

    /** The microphone was tapped, and the app may use it. The text goes to [at]. */
    fun talk(at: Selection? = null) {
        if (talk?.isActive == true) return
        target = at
        panel?.cancel()
        // A new recording would go into the same file, so the old one is written down or deleted first.
        if (keptSeconds() > 0) return show(SpeechState.Recovered(keptSeconds()))
        val models = models ?: return show(SpeechState.Download(0, 1, SpeechState.Download.Step.Failed))
        val ready = models.state.value as? ModelState.Ready ?: return download()
        talk = viewModelScope.launch { listen(ready.files, at) }
    }

    /** Loads the files, with its panel. Never without a tap. */
    fun download() {
        val models = models ?: return
        panel?.cancel()
        models.download()
        panel =
            viewModelScope.launch {
                models.state.collect { now ->
                    val step =
                        when (now) {
                            is ModelState.Ready -> SpeechState.Download.Step.Ready
                            ModelState.Failed -> SpeechState.Download.Step.Failed
                            else -> SpeechState.Download.Step.Loading
                        }
                    val bytes =
                        when (now) {
                            is ModelState.Loading -> now.bytes
                            is ModelState.Ready -> models.totalBytes
                            else -> 0
                        }
                    show(SpeechState.Download(bytes, models.totalBytes, step))
                }
            }
    }

    private suspend fun listen(
        files: ModelFiles,
        at: Selection?,
    ) = coroutineScope {
        val sound = Channel<FloatArray>(Channel.UNLIMITED)
        var samples = 0
        show(SpeechState.Recording())
        // A new recording, so the mark of an older one doesn't count for it.
        tried.delete()
        // The microphone opens at once, what is said meanwhile waits in the channel.
        val engineReady = async { start(files, null) }
        val writing =
            async {
                engineReady.await()?.also { recording ->
                    for (piece in sound) recording.push(piece)
                }
            }
        try {
            var pieces = 0
            var loudest = 0f
            samples =
                recorder.record(
                    onLevel = { level ->
                        loudest = maxOf(loudest, level)
                        if (++pieces % PIECES_PER_BAR == 0) {
                            moveBars(loudest, pieces / PIECES_PER_SECOND)
                            loudest = 0f
                        }
                    },
                    onSound = { sound.trySend(it) },
                )
            sound.close()
            val total = samples.toFloat() / SAMPLE_RATE
            show(SpeechState.Writing(0f, total))
            finish(writing.await(), total, at)
        } catch (_: MicrophoneException) {
            sound.close()
            show(SpeechState.Problem(SpeechState.Problem.What.Broken))
        } catch (_: IOException) {
            sound.close()
            failed()
        } finally {
            sound.close()
            writing.cancel()
            engineReady.cancel()
        }
    }

    /** Null if the engine refuses the files. Then they are loaded again next time. */
    private suspend fun start(
        files: ModelFiles,
        setup: Setup?,
    ): SpeechEngine.Transcription? {
        test?.cancelAndJoin()
        return try {
            val best = setup ?: settings.setup() ?: CAREFUL
            engine.ensure(files, best)
            engine.setUp(best)
            engine.listen(lang, known.value)
        } catch (_: IllegalStateException) {
            models?.discard()
            null
        }
    }

    private suspend fun finish(
        recording: SpeechEngine.Transcription?,
        total: Float,
        at: Selection?,
    ) = coroutineScope {
        if (recording == null) return@coroutineScope failed()
        val progress = launch { recording.seconds.collect { show(SpeechState.Writing(minOf(it, total), total)) } }
        try {
            val text = recording.finish()
            progress.cancel()
            if (text.isEmpty()) {
                show(SpeechState.Problem(SpeechState.Problem.What.Nothing))
            } else {
                heard(text, at)
                show(SpeechState.Off)
            }
            discardRecording()
        } catch (_: IllegalStateException) {
            progress.cancel()
            failed()
        }
    }

    private fun keptSeconds() = (recorder.file.length() / BYTES_PER_SECOND).toInt()

    /** It didn't work, without closing the app. So what was said stays and can be tried again. */
    private fun failed() {
        tried.delete()
        val seconds = keptSeconds()
        show(
            if (seconds > 0) {
                SpeechState.Recovered(seconds, failed = true)
            } else {
                SpeechState.Problem(SpeechState.Problem.What.Failed)
            },
        )
    }

    /** "Yazıya dök" for a recording that was found. The text goes behind what is there. */
    fun writeRecovered() {
        if (talk?.isActive == true || current.value !is SpeechState.Recovered) return
        val models = models ?: return
        val ready = models.state.value as? ModelState.Ready ?: return download()
        talk =
            viewModelScope.launch {
                // If the app closes during this too, the recording is not offered again.
                withContext(io) { saved { tried.createNewFile() } }
                val total = (recorder.file.length() / BYTES_PER_SECOND.toFloat())
                show(SpeechState.Writing(0f, total))
                val recording = start(ready.files, CAREFUL)
                try {
                    if (recording != null) write(recording)
                } catch (_: IOException) {
                    return@launch failed()
                }
                finish(recording, total, Selection(Int.MAX_VALUE, Int.MAX_VALUE))
            }
    }

    /** One second at a time, so that five minutes take no more memory than one. */
    private suspend fun write(recording: SpeechEngine.Transcription) =
        withContext(io) {
            val bytes = ByteArray(BYTES_PER_SECOND)
            recorder.file.inputStream().use { file ->
                while (true) {
                    var filled = 0
                    while (filled < bytes.size) {
                        val read = file.read(bytes, filled, bytes.size - filled)
                        if (read < 0) break
                        filled += read
                    }
                    if (filled < 2) break
                    val samples = ByteBuffer.wrap(bytes, 0, filled).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                    recording.push(FloatArray(samples.limit()) { samples.get(it) / FULL_SCALE }).join()
                }
            }
        }

    private fun discardRecording() {
        recorder.file.delete()
        tried.delete()
    }

    /** "Sil" for a recording that was found. */
    fun dropRecovered() {
        discardRecording()
        show(SpeechState.Off)
    }

    /** "Bitir". */
    fun finishTalking() = recorder.finish()

    /** "Vazgeç": nothing of it is kept. */
    fun cancel() {
        val running = talk ?: return
        if (!running.isActive) return
        running.cancel()
        discardRecording()
        show(SpeechState.Off)
    }

    /** Leaves a message or the download, which goes on in the background. */
    fun close() {
        if (current.value.busy) return
        panel?.cancel()
        show(SpeechState.Off)
    }

    /** Another page covers the conversation. That ends a recording and keeps what was said. */
    fun leave() = recorder.finish()

    fun microphoneBlocked() = show(SpeechState.Problem(SpeechState.Problem.What.Blocked))

    /** Whether the app is on the screen. Leaving it ends a recording and keeps what was said. */
    fun shown(on: Boolean) {
        visible.value = on
        if (!on) {
            recorder.finish()
            test?.cancel()
        }
    }

    private fun show(state: SpeechState) {
        current.value = state
    }

    private fun moveBars(
        level: Float,
        seconds: Int,
    ) = current.update {
        val recording = it as? SpeechState.Recording ?: return@update it
        SpeechState.Recording(seconds, recording.levels.drop(1) + level)
    }
}
