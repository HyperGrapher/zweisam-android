package com.hypergrapher.zweisam.asr

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import kotlin.random.Random

class ModelStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val contents = listOf("model", "voice", "paragraphs").associateWith { Random(it.length).nextBytes(200_000) }
    private val packed = contents.mapValues { (_, bytes) -> gzip(bytes) }

    /** What the server answers instead of the right file, once per entry. */
    private val surprises = mutableMapOf<String, ArrayDeque<MockResponse>>()
    private val asked = mutableListOf<String>()

    private val set = ModelSet(file("model"), file("voice"), file("paragraphs"))
    private val root by lazy { folder.newFolder() }
    private val home by lazy { File(root, "asr/$ASR_VERSION") }

    @Before
    fun start() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val name =
                        request.url.encodedPath
                            .substringAfterLast('/')
                            .removeSuffix(".gz")
                    synchronized(asked) { asked += name }
                    assertEquals("identity", request.headers["Accept-Encoding"])
                    surprises[name]?.removeFirstOrNull()?.let { return it }
                    return answer(packed[name] ?: return MockResponse(code = 404))
                }
            }
        server.start()
    }

    @After
    fun stop() = server.close()

    @Test
    fun `loads, checks and unpacks, and does not load again`() {
        File(root, "asr/old").apply { mkdirs() }.resolve("x").writeText("x")
        val store = store()
        assertEquals(ModelState.Missing, store.state.value)
        val files = (load(store) as ModelState.Ready).files
        assertArrayEquals(contents["model"], files.model.readBytes())
        assertArrayEquals(contents["voice"], files.voice.readBytes())
        assertArrayEquals(contents["paragraphs"], files.paragraphs.readBytes())
        assertEquals(setOf("model", "voice", "paragraphs"), home.list()!!.toSet())
        assertEquals(listOf(ASR_VERSION), File(root, "asr").list()!!.toList())

        val next = store()
        assertTrue(next.state.value is ModelState.Ready)
        next.download()
        assertEquals(3, asked.size)
    }

    @Test
    fun `a damaged file is loaded again`() {
        val flipped = packed.getValue("voice").copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }
        surprises["voice"] = ArrayDeque(listOf(answer(flipped)))
        assertTrue(load(store()) is ModelState.Ready)
        assertEquals(listOf("model", "voice", "voice", "paragraphs"), asked)
    }

    @Test
    fun `after a lost connection another try goes on with the missing files`() {
        val lost = answer(packed.getValue("voice")).newBuilder().onResponseBody(SocketEffect.ShutdownConnection).build()
        surprises["voice"] = ArrayDeque(listOf(lost))
        val store = store()
        assertEquals(ModelState.Failed, load(store))
        assertEquals(listOf("model"), home.list()!!.toList())
        assertTrue(load(store) is ModelState.Ready)
        assertEquals(1, asked.count { it == "model" })
    }

    private fun store() =
        ModelStore(
            root,
            server.url("/").toString().removeSuffix("/"),
            Lang.Turkish,
            OkHttpClient(),
            CoroutineScope(Dispatchers.IO),
            set,
            Dispatchers.IO,
        )

    private fun load(store: ModelStore): ModelState =
        runBlocking {
            store.download()
            store.state.first { it is ModelState.Ready || it is ModelState.Failed }
        }

    private fun file(name: String): ModelFile {
        val bytes = packed.getValue(name)
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        return ModelFile("$name.gz", bytes.size.toLong(), sha, contents.getValue(name).size.toLong())
    }

    private fun answer(bytes: ByteArray) = MockResponse.Builder().body(Buffer().write(bytes)).build()

    private fun gzip(bytes: ByteArray) =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes) } }.toByteArray()
}
