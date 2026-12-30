package com.hypergrapher.zweisam.asr

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.ZipException

/** The commit of TinyASR that the web app and this app use. */
const val ASR_VERSION = "c2e03f2"

internal data class ModelFile(
    val name: String,
    val bytes: Long,
    val sha256: String,
    val unpackedBytes: Long,
) {
    val unpackedName = name.removeSuffix(".gz")
}

internal data class ModelSet(
    val model: ModelFile,
    val voice: ModelFile,
    val paragraphs: ModelFile,
) {
    val all = listOf(model, voice, paragraphs)

    companion object {
        private val VOICE =
            ModelFile(
                "silero_vad.onnx.gz",
                1_936_861,
                "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13",
                2_204_103,
            )
        private val PARAGRAPHS =
            ModelFile(
                "tinypar.tpar.gz",
                714_848,
                "e8b35212b43fd673de7fd86ced813fe44a2b126132a52b1c394d227e04917f4c",
                809_036,
            )

        fun of(lang: Lang) =
            when (lang) {
                Lang.Turkish -> {
                    ModelFile(
                        "tr-az.tzf.gz",
                        31_313_514,
                        "84120b4649fa4d0d44888ef149d03cac9e4cdfd895d3dd17739f07cc63c85f67",
                        37_020_527,
                    )
                }

                Lang.German -> {
                    ModelFile(
                        "fr-de.tzf.gz",
                        32_274_593,
                        "bad824503ae2250abab9004e36e863746e540209e01200a2294314e185a6b226",
                        37_013_290,
                    )
                }
            }.let { ModelSet(it, VOICE, PARAGRAPHS) }
    }
}

sealed interface ModelState {
    data object Missing : ModelState

    data class Loading(
        val bytes: Long,
    ) : ModelState

    data class Ready(
        val files: ModelFiles,
    ) : ModelState

    data object Failed : ModelState
}

/** Loads the files for one language from the web app, once, and keeps them on the phone. */
class ModelStore internal constructor(
    root: File,
    private val webUrl: String,
    private val lang: Lang,
    private val client: OkHttpClient,
    /** Of the whole app, because a download goes on while other pages are open. */
    private val scope: CoroutineScope,
    private val set: ModelSet,
    private val io: CoroutineDispatcher,
) {
    constructor(root: File, webUrl: String, lang: Lang, client: OkHttpClient, scope: CoroutineScope) :
        this(root, webUrl, lang, client, scope, ModelSet.of(lang), Dispatchers.IO)

    private val versions = File(root, "asr")
    private val folder = File(versions, ASR_VERSION)
    private val current = MutableStateFlow(found())

    val state: StateFlow<ModelState> = current.asStateFlow()

    /** What the download needs in all. */
    val totalBytes: Long = set.all.sumOf { it.bytes }

    /** Loads what is missing. The answer is in [state]. Does nothing while it is already loading. */
    fun download() {
        val before = current.value
        if (before is ModelState.Loading || before is ModelState.Ready) return
        if (!current.compareAndSet(before, ModelState.Loading(0))) return
        scope.launch(io) {
            current.value =
                try {
                    loadAll()
                    found().takeIf { it is ModelState.Ready } ?: ModelState.Failed
                } catch (_: IOException) {
                    ModelState.Failed
                }
        }
    }

    /** Throws the files away, because the engine refused them. */
    suspend fun discard() =
        withContext(io) {
            set.all.forEach { unpacked(it).delete() }
            current.value = ModelState.Missing
        }

    /** The sentence for the speed test. Throws [IOException] if it can't be loaded. */
    suspend fun clip(): FloatArray =
        withContext(io) {
            get("asr/clips/${lang.code}.wav").use { readWav(it.body.bytes()) }
        }

    private fun unpacked(file: ModelFile) = File(folder, file.unpackedName)

    private fun isThere(file: ModelFile) = unpacked(file).length() == file.unpackedBytes

    private fun found(): ModelState =
        if (set.all.all(::isThere)) {
            ModelState.Ready(ModelFiles(unpacked(set.model), unpacked(set.voice), unpacked(set.paragraphs)))
        } else {
            ModelState.Missing
        }

    private fun loadAll() {
        versions.listFiles()?.filter { it.name != ASR_VERSION }?.forEach { it.deleteRecursively() }
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("No folder")
        var finished = 0L
        for (file in set.all) {
            if (!isThere(file)) {
                val report = { bytes: Long -> current.value = ModelState.Loading(finished + bytes) }
                try {
                    load(file, report)
                } catch (_: DamagedFile) {
                    load(file, report) // once more, then we give up
                }
            }
            finished += file.bytes
            current.value = ModelState.Loading(finished)
        }
    }

    private fun load(
        file: ModelFile,
        onBytes: (Long) -> Unit,
    ) {
        val part = File(folder, "${file.unpackedName}.part")
        try {
            get("asr/$ASR_VERSION/${file.name}").use { response ->
                val packed = Checked(response.body.byteStream(), file.bytes, onBytes)
                FileOutputStream(part).use { out ->
                    try {
                        GZIPInputStream(packed, BUFFER).copyTo(out, BUFFER)
                    } catch (_: ZipException) {
                        throw DamagedFile()
                    } catch (_: EOFException) {
                        throw DamagedFile()
                    }
                    packed.readToEnd()
                    out.fd.sync()
                }
                if (packed.sha256() != file.sha256 || part.length() != file.unpackedBytes) throw DamagedFile()
            }
            if (!part.renameTo(unpacked(file))) throw IOException("Not renamed")
        } finally {
            part.delete()
        }
    }

    private fun get(path: String): Response {
        val request =
            Request
                .Builder()
                .url("$webUrl/$path")
                // Otherwise OkHttp may unpack the file by itself, and the checksum is wrong.
                .header("Accept-Encoding", "identity")
                .build()
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            response.close()
            throw IOException("Status ${response.code}")
        }
        return response
    }

    private companion object {
        const val BUFFER = 64 * 1024
    }
}

private class DamagedFile : IOException()

/** Counts and hashes everything that is read, and stops if more comes than expected. */
private class Checked(
    source: InputStream,
    private val expected: Long,
    private val onBytes: (Long) -> Unit,
) : FilterInputStream(source) {
    private val digest = MessageDigest.getInstance("SHA-256")
    private var count = 0L

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xff
    }

    override fun read(
        into: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        val read = super.read(into, offset, length)
        if (read > 0) {
            digest.update(into, offset, read)
            count += read
            if (count > expected) throw DamagedFile()
            onBytes(count)
        }
        return read
    }

    fun readToEnd() {
        val rest = ByteArray(1024)
        do {
            val more = read(rest, 0, rest.size) >= 0
        } while (more)
    }

    fun sha256() = digest.digest().joinToString("") { "%02x".format(it) }
}
