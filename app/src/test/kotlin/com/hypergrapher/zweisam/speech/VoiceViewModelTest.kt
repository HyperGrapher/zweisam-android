package com.hypergrapher.zweisam.speech

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.viewModelScope
import com.hypergrapher.zweisam.asr.ASR_VERSION
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.asr.Microphone
import com.hypergrapher.zweisam.asr.ModelStore
import com.hypergrapher.zweisam.asr.Recognizer
import com.hypergrapher.zweisam.asr.Recorder
import com.hypergrapher.zweisam.asr.SpeechEngine
import com.hypergrapher.zweisam.dock.Selection
import com.hypergrapher.zweisam.waitUntil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.RandomAccessFile

/** What would lose something that was said, or keep it when it should be gone. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VoiceViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class Recognition : Recognizer {
        @Volatile var fails = false

        @Volatile var names = ""

        override fun load(
            model: String,
            voice: String,
            paragraphs: String,
            threads: Int,
        ) = 1L

        override fun setThreads(
            models: Long,
            threads: Int,
        ) = Unit

        override fun useFastCores(on: Boolean) = 4

        override fun start(
            models: Long,
            lang: String,
            names: String,
        ): Long {
            this.names = names
            return 2
        }

        override fun push(
            recording: Long,
            pcm: FloatArray,
            count: Int,
        ): String? = null

        override fun finish(recording: Long): String {
            check(!fails) { "broken" }
            return "Merhaba"
        }

        override fun position(recording: Long) = 0f

        override fun end(recording: Long) = Unit

        override fun unload(models: Long) = Unit
    }

    private class Voice : Microphone {
        override fun open(
            raw: Boolean,
            onTaken: () -> Unit,
        ) = Unit

        override fun read(into: ShortArray): Int {
            Thread.sleep(2)
            into.fill(8192)
            return into.size
        }

        override fun close() = Unit
    }

    private class Memory : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
            transform(data.value).also { data.value = it }
    }

    private val recognition = Recognition()
    private val scope = CoroutineScope(Dispatchers.Default)
    private val heard = mutableListOf<Pair<String, Selection?>>()
    private val models = mutableListOf<VoiceViewModel>()
    private val recording by lazy { File(folder.root, "recording.pcm") }
    private val tried get() = File(recording.path + ".tried")

    /** Files of the right sizes, so that they count as loaded. */
    private val store by lazy {
        val files = File(folder.root, "asr/$ASR_VERSION").apply { mkdirs() }
        val sizes = mapOf("tr-az.tzf" to 37_020_527L, "silero_vad.onnx" to 2_204_103L, "tinypar.tpar" to 809_036L)
        for ((name, size) in sizes) RandomAccessFile(File(files, name), "rw").use { it.setLength(size) }
        ModelStore(folder.root, "http://localhost:9", Lang.Turkish, OkHttpClient(), scope)
    }

    @Before
    fun main() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun close() {
        models.forEach { it.viewModelScope.cancel() }
        scope.cancel()
        Dispatchers.resetMain()
    }

    private fun model() =
        VoiceViewModel(
            store,
            SpeechEngine { recognition },
            Recorder(Voice(), recording),
            SpeechSettings(Memory()),
            Lang.Turkish,
            flowOf(listOf("Susi", "Balım")),
            signedOut = { awaitCancellation() },
            heard = { text, at -> heard += text to at },
        ).also { models += it }

    private fun VoiceViewModel.record() {
        talk()
        waitUntil { recording.length() > 0 }
    }

    @Test
    fun `what was said goes to the dock, and the recording goes`() {
        val model = model()
        model.record()
        model.finishTalking()
        waitUntil { model.state.value == SpeechState.Off }
        assertEquals(listOf("Merhaba" to null), heard)
        assertEquals("Susi, Balım", recognition.names)
        assertFalse(recording.exists())
    }

    @Test
    fun `cancelled, nothing is kept and nothing arrives`() {
        val model = model()
        model.record()
        model.cancel()
        waitUntil { !recording.exists() }
        Thread.sleep(100)
        assertEquals(SpeechState.Off, model.state.value)
        assertTrue(heard.isEmpty())
    }

    @Test
    fun `if writing down fails the recording stays, and is offered at the next start`() {
        recognition.fails = true
        val model = model()
        model.record()
        model.finishTalking()
        waitUntil { model.state.value is SpeechState.Recovered }
        assertTrue((model.state.value as SpeechState.Recovered).failed)
        assertTrue(recording.exists())

        // The microphone doesn't record over it.
        val kept = recording.length()
        model.close()
        model.talk()
        assertTrue(model.state.value is SpeechState.Recovered)
        assertEquals(kept, recording.length())

        // And another failure doesn't mark it as the one that closed the app.
        model.writeRecovered()
        waitUntil { (model.state.value as? SpeechState.Recovered)?.failed == true }
        assertFalse(tried.exists())

        recognition.fails = false
        val next = model()
        assertTrue(next.state.value is SpeechState.Recovered)
    }

    @Test
    fun `a recording that was found is written down, behind what is there`() {
        recording.writeBytes(ByteArray(2 * 16_000 * 3))
        val model = model()
        assertEquals(SpeechState.Recovered(3), model.state.value)
        model.writeRecovered()
        waitUntil { model.state.value == SpeechState.Off }
        assertEquals("Merhaba", heard.single().first)
        assertEquals(Selection(Int.MAX_VALUE, Int.MAX_VALUE), heard.single().second)
        assertFalse(recording.exists())
        assertFalse(tried.exists())
    }

    @Test
    fun `a recording that closed the app once is not offered a third time`() {
        recording.writeBytes(ByteArray(2 * 16_000 * 3))
        tried.createNewFile()
        assertEquals(SpeechState.Off, model().state.value)
        assertFalse(recording.exists())
    }
}
