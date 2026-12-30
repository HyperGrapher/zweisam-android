package com.hypergrapher.zweisam.speech

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hypergrapher.zweisam.asr.Attempt
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.asr.MicrophoneException
import com.hypergrapher.zweisam.asr.ModelState
import com.hypergrapher.zweisam.asr.ModelStore
import com.hypergrapher.zweisam.asr.PIECES_PER_SECOND
import com.hypergrapher.zweisam.asr.Recorder
import com.hypergrapher.zweisam.asr.SAMPLE_RATE
import com.hypergrapher.zweisam.asr.SpeechEngine
import com.hypergrapher.zweisam.asr.SpeedTest
import com.hypergrapher.zweisam.asr.fastest
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.math.roundToInt

const val BARS = 20
private const val VOICE_SECONDS = 10

/** Every second piece of 40 ms moves the bars, that is 12 times a second. */
private const val PIECES_PER_BAR = 2

data class SpeedState(
    val step: Step,
    val attempts: List<Attempt> = emptyList(),
    val voice: Voice = Voice.Off,
) {
    sealed interface Step {
        /** The build doesn't know the web app's address. */
        data object NoAddress : Step

        data class Before(
            val totalBytes: Long,
        ) : Step

        data class Loading(
            val bytes: Long,
            val totalBytes: Long,
        ) : Step

        data object LoadFailed : Step

        data object Testing : Step

        data object TestFailed : Step

        data object Done : Step
    }

    sealed interface Voice {
        data object Off : Voice

        data class Listening(
            val seconds: Int = 0,
            val levels: List<Float> = List(BARS) { 0f },
        ) : Voice

        data object Writing : Voice

        data class Written(
            val text: String,
            val seconds: Int,
            /** From the end of the recording to the text. */
            val waitedMs: Long,
        ) : Voice

        data object NothingHeard : Voice

        data object Blocked : Voice

        data object Broken : Voice

        data object Failed : Voice
    }

    /** The screen stays on. */
    val isBusy
        get() =
            step is Step.Loading || step == Step.Testing || voice is Voice.Listening || voice == Voice.Writing
}

/** The speed page. Only until A4, but what it uses stays. */
class SpeedViewModel(
    private val models: ModelStore?,
    private val engine: SpeechEngine,
    private val recorder: Recorder,
) : ViewModel() {
    private val current = MutableStateFlow(SpeedState(before()))
    val state: StateFlow<SpeedState> = current.asStateFlow()

    private val visible = MutableStateFlow(false)
    private var test: Job? = null
    private var talk: Job? = null

    private fun before() = models?.let { SpeedState.Step.Before(it.totalBytes) } ?: SpeedState.Step.NoAddress

    /** Loads the model if it isn't there, then measures. */
    fun start() {
        val models = models ?: return
        if (test?.isActive == true) return
        test =
            viewModelScope.launch {
                current.value = SpeedState(SpeedState.Step.Loading(0, models.totalBytes))
                val clip =
                    try {
                        prepare(models)
                    } catch (_: IOException) {
                        return@launch show(SpeedState.Step.LoadFailed)
                    } catch (_: IllegalStateException) {
                        return@launch show(SpeedState.Step.TestFailed)
                    }
                // In the background the phone only gives slow cores, and the numbers would be wrong.
                visible.first { it }
                show(SpeedState.Step.Testing)
                try {
                    SpeedTest(engine)
                        .run(clip, Lang.Turkish)
                        .onEach { attempt ->
                            current.update { it.copy(attempts = it.attempts + attempt) }
                        }.collect {}
                    current.value.attempts
                        .fastest()
                        ?.let { engine.setUp(it.setup) }
                    show(SpeedState.Step.Done)
                } catch (_: IllegalStateException) {
                    show(SpeedState.Step.TestFailed)
                }
            }
    }

    /** Gives back the clip when everything is loaded. */
    private suspend fun prepare(models: ModelStore): FloatArray {
        try {
            engine.load(files(models))
        } catch (_: IllegalStateException) {
            // Damaged on the phone. Once more from the start, a second time it isn't the file.
            models.discard()
            engine.load(files(models))
        }
        return models.clip()
    }

    private suspend fun files(models: ModelStore) =
        models
            .run {
                download()
                state
            }.onEach { if (it is ModelState.Loading) show(SpeedState.Step.Loading(it.bytes, models.totalBytes)) }
            .first { it is ModelState.Ready || it is ModelState.Failed }
            .let { (it as? ModelState.Ready)?.files ?: throw IOException("Not loaded") }

    private fun show(step: SpeedState.Step) = current.update { it.copy(step = step) }

    private fun show(voice: SpeedState.Voice) = current.update { it.copy(voice = voice) }

    /** Call it when the microphone is allowed. */
    fun talk() {
        if (current.value.step != SpeedState.Step.Done || talk?.isActive == true) return
        talk =
            viewModelScope.launch {
                show(SpeedState.Voice.Listening())
                val recording = engine.listen(Lang.Turkish)
                try {
                    var pieces = 0
                    var loudest = 0f
                    val samples =
                        recorder.record(VOICE_SECONDS, onLevel = { level ->
                            loudest = maxOf(loudest, level)
                            if (++pieces % PIECES_PER_BAR == 0) {
                                val bar = loudest
                                loudest = 0f
                                moveBars(bar, pieces / PIECES_PER_SECOND)
                            }
                        }, onSound = recording::push)
                    show(SpeedState.Voice.Writing)
                    val from = System.nanoTime()
                    val text = recording.finish()
                    val waited = (System.nanoTime() - from) / 1_000_000
                    val seconds = (samples.toFloat() / SAMPLE_RATE).roundToInt()
                    show(
                        if (text.isEmpty()) {
                            SpeedState.Voice.NothingHeard
                        } else {
                            SpeedState.Voice.Written(text, seconds, waited)
                        },
                    )
                } catch (_: MicrophoneException) {
                    show(SpeedState.Voice.Broken)
                } catch (_: IOException) {
                    show(SpeedState.Voice.Failed)
                } catch (_: IllegalStateException) {
                    show(SpeedState.Voice.Failed)
                } finally {
                    recording.cancel()
                    recorder.file.delete()
                }
            }
    }

    private fun moveBars(
        level: Float,
        seconds: Int,
    ) = current.update {
        val voice = it.voice as? SpeedState.Voice.Listening ?: return@update it
        it.copy(voice = SpeedState.Voice.Listening(seconds, voice.levels.drop(1) + level))
    }

    fun finishTalking() = recorder.finish()

    fun cancelTalking() {
        talk?.cancel()
        show(SpeedState.Voice.Off)
    }

    fun microphoneBlocked() = show(SpeedState.Voice.Blocked)

    fun onVisible() {
        visible.value = true
    }

    fun onHidden() {
        visible.value = false
        // What was said counts, a half measured test doesn't.
        finishTalking()
        if (current.value.step == SpeedState.Step.Testing) {
            test?.cancel()
            current.value = SpeedState(before())
        }
    }
}
