package com.hypergrapher.zweisam

import com.hypergrapher.zweisam.backend.Avatars
import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.backend.Message
import com.hypergrapher.zweisam.backend.MessagesPage
import com.hypergrapher.zweisam.backend.Phrase
import com.hypergrapher.zweisam.backend.Progress
import com.hypergrapher.zweisam.backend.Score
import com.hypergrapher.zweisam.backend.Summary
import com.hypergrapher.zweisam.backend.Translation
import com.hypergrapher.zweisam.notify.Address
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

    override val ready = flowOf(answering)

    /** What was sent from here, newest first. */
    val sent = MutableStateFlow(emptyList<Message>())

    val words = MutableStateFlow(emptyList<Phrase>())

    override fun phrases(): Flow<List<Phrase>> = words

    override suspend fun savePhrase(
        id: String?,
        tr: String,
        de: String,
        note: String?,
    ) {
        words.value += Phrase(tr, de, note, "word${words.value.size}")
    }

    override suspend fun removePhrase(id: String) {
        words.value = words.value.filter { it._id != id }
    }

    override fun summary(): Flow<Summary> = flowOf(Summary(Score(1.0, 0.0), Score(0.0, 0.0)))

    override suspend fun refreshUsage() = Unit

    override suspend fun uploadAvatar(image: ByteArray) = Unit

    override suspend fun removeAvatar() = Unit

    var key: String? = null
    val subscribed = mutableListOf<Address>()
    val unsubscribed = mutableListOf<String>()
    val unreadCount = MutableStateFlow(1.0)

    override fun pushKey(): Flow<String?> = flowOf(key)

    override suspend fun pushSubscribe(address: Address) {
        subscribed += address
    }

    override suspend fun pushUnsubscribe(endpoint: String) {
        unsubscribed += endpoint
    }

    override fun unread(): Flow<Double> = unreadCount

    override suspend fun clearMessages() = Unit

    override fun newest(count: Int): Flow<MessagesPage> =
        flow {
            if (answering) {
                val oldest = maxOf(1, total - count + 1)
                val before = (total downTo oldest).map(::message)
                sent.collect { emit(MessagesPage(it + before, oldest == 1, "")) }
            }
            awaitCancellation()
        }

    override fun engine(): Flow<String> = flowOf("gemma")

    override suspend fun setEngine(engine: String) = Unit

    override suspend fun translate(
        text: String,
        engine: String,
        jobId: String,
        direction: String,
        avoid: String?,
    ) = Translation("Übersetzt: $text", engine)

    override fun progress(jobId: String): Flow<Progress?> = flowOf(null)

    override suspend fun send(
        clientId: String,
        original: String,
        translated: String,
        engine: String,
        input: String,
    ) {
        val message =
            Message(
                clientId,
                System.currentTimeMillis().toDouble(),
                clientId,
                "burak",
                "tr",
                original,
                translated,
                engine,
                input,
            )
        sent.value = listOf(message) + sent.value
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
