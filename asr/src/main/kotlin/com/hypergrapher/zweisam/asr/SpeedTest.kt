package com.hypergrapher.zweisam.asr

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** One way of using the processor and what it brought. */
data class Attempt(
    val setup: Setup,
    /** How long 10 seconds of speech take, or null if the phone doesn't say which cores are the fast ones. */
    val ms: Double?,
    val text: String = "",
)

fun List<Attempt>.fastest(): Attempt? = filter { it.ms != null }.minByOrNull { it.ms!! }

/** Measures as the web app's "Hız testi" does, so the numbers can be compared. */
class SpeedTest(
    private val engine: SpeechEngine,
    private val nanoTime: () -> Long = System::nanoTime,
) {
    /** The model has to be loaded. Afterwards the engine still has the last setup. */
    fun run(
        clip: FloatArray,
        lang: Lang,
    ): Flow<Attempt> =
        flow {
            for (setup in SETUPS) {
                if (!engine.setUp(setup)) {
                    emit(Attempt(setup, ms = null))
                    continue
                }
                // The second time counts: the first one still loads things into memory.
                measure(clip, lang)
                val (nanos, text) = measure(clip, lang)
                emit(Attempt(setup, nanos / NANOS_IN_MS * TEN_SECONDS * SAMPLE_RATE / clip.size, text))
            }
        }

    private suspend fun measure(
        clip: FloatArray,
        lang: Lang,
    ): Pair<Long, String> {
        val start = nanoTime()
        val recording = engine.listen(lang)
        recording.push(clip)
        val text = recording.finish()
        return nanoTime() - start to text
    }

    companion object {
        val THREADS = listOf(1, 2, 4)

        /** In the order of the table: a row for each number of threads. */
        val SETUPS = THREADS.flatMap { listOf(Setup(it, fastCores = false), Setup(it, fastCores = true)) }
        private const val NANOS_IN_MS = 1e6
        private const val TEN_SECONDS = 10
    }
}
