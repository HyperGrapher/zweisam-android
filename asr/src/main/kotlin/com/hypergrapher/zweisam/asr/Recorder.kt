package com.hypergrapher.zweisam.asr

import android.os.Process
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.log10

const val MAX_RECORDING_SECONDS = 5 * 60
internal const val FULL_SCALE = 32_768f

/** 40 ms, enough for one step of the bars. */
internal const val PIECE = 640
const val PIECES_PER_SECOND = SAMPLE_RATE / PIECE

/** People tap while they say the last word: 0.2 seconds more. */
internal const val TAIL_PIECES = 5

/** Quieter than 0.001 is not a microphone in a room, it is a microphone that gives nothing. */
private const val SILENT = 32
private const val SILENT_SECONDS = 2

/** The microphone didn't open. */
class MicrophoneException : IOException("No microphone")

interface Microphone {
    /**
     * [raw]: the sound as it is, without the phone's filters. Can be called again to change that. Calls [onTaken] when
     * the phone needs the microphone for something else. Throws [MicrophoneException].
     */
    fun open(
        raw: Boolean,
        onTaken: () -> Unit,
    )

    /** Waits for the sound and gives back how much there is. 0 or less: there will be no more. */
    fun read(into: ShortArray): Int

    fun close()
}

/**
 * Records on its own thread. Every second also goes to [file], so a recording survives if the app closes before its text
 * is there. Whoever records deletes the file afterwards. One recording at a time.
 */
class Recorder internal constructor(
    private val microphone: Microphone,
    val file: File,
    private val thread: CoroutineDispatcher,
) {
    constructor(microphone: Microphone, file: File) : this(microphone, file, audioThread())

    @Volatile
    private var finishing = false

    /**
     * Records until [finish], or until the time is up or the phone takes the microphone away. Then everything said so
     * far counts. Gives back the number of samples. Cancelling throws the recording away.
     *
     * [onLevel] gets the loudness from 0 to 1 every 40 ms, [onSound] about one second at a time. Both on the thread of
     * the microphone.
     */
    suspend fun record(
        maxSeconds: Int = MAX_RECORDING_SECONDS,
        onLevel: (Float) -> Unit,
        onSound: (FloatArray) -> Unit,
    ): Int {
        finishing = false
        var complete = false
        try {
            return withContext(thread) {
                try {
                    open()
                    FileOutputStream(file).use { out ->
                        listen(maxSeconds * SAMPLE_RATE, onLevel, { ensureActive() }) { samples, count ->
                            keep(out, samples, count)
                            onSound(FloatArray(count) { samples[it] / FULL_SCALE })
                        }
                    }
                } finally {
                    microphone.close()
                }
            }.also { complete = true }
        } finally {
            if (!complete) file.delete()
        }
    }

    /** Ends the recording after 0.2 seconds more. */
    fun finish() {
        finishing = true
    }

    private fun open() =
        try {
            microphone.open(raw = true, onTaken = ::finish)
        } catch (_: MicrophoneException) {
            microphone.open(raw = false, onTaken = ::finish)
        }

    private fun listen(
        max: Int,
        onLevel: (Float) -> Unit,
        checkActive: () -> Unit,
        onSecond: (ShortArray, Int) -> Unit,
    ): Int {
        val piece = ShortArray(PIECE)
        val second = ShortArray(SAMPLE_RATE)
        var filled = 0
        var total = 0
        var tail = TAIL_PIECES
        var silent = true
        while (total < max) {
            checkActive()
            if (finishing && tail-- == 0) break
            val read = minOf(microphone.read(piece), max - total)
            if (read <= 0) break
            total += read
            onLevel(loudness(piece, read))
            val first = minOf(read, second.size - filled)
            piece.copyInto(second, filled, 0, first)
            filled += first
            if (filled == second.size) {
                onSecond(second, filled)
                piece.copyInto(second, 0, first, read)
                filled = read - first
            }
            if (silent) {
                silent = (0 until read).all { abs(piece[it].toInt()) <= SILENT }
                if (silent && total >= SILENT_SECONDS * SAMPLE_RATE) {
                    // Some phones only give sound with their own filters.
                    silent = false
                    microphone.open(raw = false, onTaken = ::finish)
                }
            }
        }
        if (filled > 0) onSecond(second, filled)
        return total
    }

    private fun keep(
        out: FileOutputStream,
        samples: ShortArray,
        count: Int,
    ) {
        val bytes = ByteBuffer.allocate(2 * count).order(ByteOrder.LITTLE_ENDIAN)
        bytes.asShortBuffer().put(samples, 0, count)
        try {
            out.write(bytes.array())
        } catch (_: IOException) {
            // A full phone is no reason to stop, the text still comes from memory.
        }
    }
}

private fun audioThread() =
    Executors
        .newSingleThreadExecutor {
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
                it.run()
            }, "microphone")
        }.asCoroutineDispatcher()

/** From 0 to 1, for the bars. Quiet speech has to show as well. The formula of the web app. */
internal fun loudness(
    samples: ShortArray,
    count: Int,
): Float {
    var sum = 0.0
    for (i in 0 until count) {
        val value = samples[i] / FULL_SCALE.toDouble()
        sum += value * value
    }
    val decibels = 10 * log10(sum / count + 1e-10)
    return ((decibels + 55) / 40).coerceIn(0.0, 1.0).toFloat()
}
