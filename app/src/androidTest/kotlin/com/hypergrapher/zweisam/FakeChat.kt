package com.hypergrapher.zweisam

import com.hypergrapher.zweisam.backend.Avatars
import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.backend.Message
import com.hypergrapher.zweisam.backend.MessagesPage
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap

/**
 * A conversation of [total] messages from Susi and Burak, the higher the number the newer. Every 25th one has 8,000
 * characters, but not the newest. With no [answering], it is a phone without a connection to Convex.
 */
class FakeChat(
    private val total: Int,
    private val answering: Boolean = true,
) : ChatBackend {
    val read: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile var rated: Pair<String, String>? = null

    override val connected = flowOf(answering)

    override fun newest(count: Int): Flow<MessagesPage> =
        flow {
            if (answering) {
                val oldest = maxOf(1, total - count + 1)
                emit(MessagesPage((total downTo oldest).map(::message), oldest == 1, ""))
            }
            awaitCancellation()
        }

    override fun avatars(): Flow<Avatars> = flowOf(Avatars())

    override suspend fun markRead(ids: List<String>) {
        read += ids
    }

    override suspend fun rate(
        id: String,
        rating: String,
    ) {
        rated = id to rating
    }

    private fun message(number: Int): Message {
        // 50 a day, from a Monday on, each one later than the one before.
        val time = FIRST.plusDays(((number - 1) / 50).toLong()).plusMinutes((number - 1L) % 50)
        val long = if (number % 25 == 12) " uzun".repeat(1600) else ""
        return Message(
            "id$number",
            time
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
                .toDouble(),
            "m$number",
            if (number % 3 == 0) "burak" else "susi",
            "de",
            "$SECRET $number$long",
            "Mesaj $number$long",
            "gemma",
            "typed",
            readAt = if (number == total) null else 1.0,
        )
    }

    companion object {
        /** In every message, to look for in the app's files. */
        const val SECRET = "geheim-7731"
        private val FIRST = LocalDateTime.of(2026, 12, 21, 8, 0)
    }
}
