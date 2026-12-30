package com.hypergrapher.zweisam.asr

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecorderTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Gives the same loud sample again and again, or silence. */
    private class FakeMicrophone(
        private val refuse: Set<Boolean> = emptySet(),
        private val silentWhenRaw: Boolean = false,
        private val onRead: (Int) -> Unit = {},
    ) : Microphone {
        val opened = mutableListOf<Boolean>()
        var closed = 0
        var pieces = 0

        override fun open(
            raw: Boolean,
            onTaken: () -> Unit,
        ) {
            opened += raw
            if (raw in refuse) throw MicrophoneException()
        }

        override fun read(into: ShortArray): Int {
            pieces++
            onRead(pieces)
            into.fill(if (silentWhenRaw && opened.last()) 10 else 8192)
            return into.size
        }

        override fun close() {
            closed++
        }
    }

    private val seconds = mutableListOf<FloatArray>()
    private val levels = mutableListOf<Float>()

    private fun recorder(microphone: Microphone) =
        Recorder(microphone, folder.root.resolve("recording.pcm"), Dispatchers.IO)

    private suspend fun Recorder.go(max: Int) = record(max, { levels += it }, { seconds += it })

    @Test
    fun `stops when the time is up and keeps every sample in the file`() =
        runBlocking {
            val microphone = FakeMicrophone()
            val recorder = recorder(microphone)
            assertEquals(3 * SAMPLE_RATE, recorder.go(3))
            assertEquals(listOf(SAMPLE_RATE, SAMPLE_RATE, SAMPLE_RATE), seconds.map { it.size })
            assertTrue(seconds.all { second -> second.all { it == 0.25f } })
            assertEquals(75, levels.size)
            assertEquals(2L * 3 * SAMPLE_RATE, recorder.file.length())
            // Little endian: 8192 is 0x2000.
            assertEquals(listOf<Byte>(0, 0x20), recorder.file.readBytes().take(2))
            assertEquals(listOf(true), microphone.opened)
            assertEquals(1, microphone.closed)
        }

    @Test
    fun `records a little more after finish`() =
        runBlocking {
            lateinit var recorder: Recorder
            val microphone = FakeMicrophone { if (it == 30) recorder.finish() }
            recorder = recorder(microphone)
            assertEquals((30 + TAIL_PIECES) * PIECE, recorder.go(60))
            assertEquals(35 * PIECE, seconds.sumOf { it.size })
            assertEquals("a new recording starts from the beginning", SAMPLE_RATE, recorder.go(1))
        }

    @Test
    fun `uses the phone's filters if there is only silence or if raw sound is refused`() =
        runBlocking {
            val silent = FakeMicrophone(silentWhenRaw = true)
            assertEquals(4 * SAMPLE_RATE, recorder(silent).go(4))
            assertEquals(listOf(true, false), silent.opened)
            assertEquals(50, levels.count { it == loudness(ShortArray(PIECE) { 10 }, PIECE) })

            val refused = FakeMicrophone(refuse = setOf(true))
            recorder(refused).go(1)
            assertEquals(listOf(true, false), refused.opened)
        }

    @Test
    fun `cancelling closes the microphone and deletes the file`() =
        runBlocking {
            val running = CompletableDeferred<Unit>()
            val microphone =
                FakeMicrophone {
                    running.complete(Unit)
                    Thread.sleep(1)
                }
            val recorder = recorder(microphone)
            val job = launch { recorder.go(300) }
            running.await()
            assertTrue(recorder.file.exists())
            job.cancelAndJoin()
            assertEquals(1, microphone.closed)
            assertFalse(recorder.file.exists())
        }
}
