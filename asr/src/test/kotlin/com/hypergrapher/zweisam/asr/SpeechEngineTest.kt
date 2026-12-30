package com.hypergrapher.zweisam.asr

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class SpeechEngineTest {
    private val files = ModelFiles(File("a"), File("b"), File("c"))

    @Test
    fun `joins the pieces, trims the text and ends`() =
        runBlocking {
            val native = FakeRecognizer()
            val engine = SpeechEngine { native }
            engine.load(files, Setup(threads = 2, fastCores = true))
            val recording = engine.listen(Lang.Turkish, listOf("Canım", "Susi"))
            recording.push(FloatArray(3))
            recording.push(FloatArray(1))
            assertEquals("word3 end.", recording.finish())
            assertEquals(1.5f, recording.seconds.value)
            assertEquals(
                listOf("load", "fast true", "threads 2", "start tr [Canım, Susi]", "push 3", "push 1", "finish", "end"),
                native.calls,
            )
            assertEquals("one thread for everything", 1, native.threads.size)
        }

    @Test
    fun `a new recording ends the open one first`() =
        runBlocking {
            val native = FakeRecognizer()
            val engine = SpeechEngine { native }
            engine.load(files)
            val old = engine.listen(Lang.Turkish)
            val new = engine.listen(Lang.German)
            old.push(FloatArray(5))
            assertEquals("end.", new.finish())
            assertThrows(IllegalStateException::class.java) { runBlocking { old.finish() } }
            old.cancel()
            engine.unload()
            assertEquals(
                listOf("start tr []", "end", "start de []", "finish", "end", "unload"),
                native.calls.drop(3),
            )
        }

    @Test
    fun `the speed test tries all six and counts the second time`() =
        runBlocking {
            val native = FakeRecognizer()
            val engine = SpeechEngine { native }
            engine.load(files)
            // Two looks at the clock per run. The first run of each try takes 9 seconds, the second one fewer each time.
            val second = listOf(4000L, 3000L, 2000L, 1000L, 1500L, 500L).iterator()
            var now = 0L
            var look = 0
            val test =
                SpeedTest(engine) {
                    when (look++ % 4) {
                        1 -> now += 9_000_000_000
                        3 -> now += second.next() * 1_000_000
                    }
                    now
                }
            val attempts = test.run(FloatArray(5 * SAMPLE_RATE), Lang.Turkish).toList()
            assertEquals(SpeedTest.SETUPS, attempts.map { it.setup })
            // The clip has 5 seconds, so 10 seconds of speech take twice as long.
            assertEquals(listOf(8000.0, 6000.0, 4000.0, 2000.0, 3000.0, 1000.0), attempts.map { it.ms })
            assertEquals(Setup(4, fastCores = true), attempts.fastest()?.setup)
            assertEquals(12, native.calls.count { it.startsWith("push") })
        }
}
