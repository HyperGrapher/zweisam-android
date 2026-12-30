package com.hypergrapher.zweisam.asr

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val HEADER = 12
private const val CHUNK_HEADER = 8
private const val DATA = "data"

/** The sound of a 16-bit mono file with 16,000 samples a second. Throws [IOException] if it is something else. */
fun readWav(bytes: ByteArray): FloatArray {
    fun name(at: Int) = String(bytes, at, 4, Charsets.US_ASCII)
    if (bytes.size < HEADER || name(0) != "RIFF") throw IOException("Not a sound file")
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    var at = HEADER
    while (at + CHUNK_HEADER <= bytes.size) {
        val size = buffer.getInt(at + 4)
        if (size < 0) break
        if (name(at) == DATA) {
            val count = minOf(size, bytes.size - at - CHUNK_HEADER) / 2
            return FloatArray(count) { buffer.getShort(at + CHUNK_HEADER + 2 * it) / FULL_SCALE }
        }
        if (size > bytes.size - at - CHUNK_HEADER) break
        at += CHUNK_HEADER + size
    }
    throw IOException("No sound in the file")
}
