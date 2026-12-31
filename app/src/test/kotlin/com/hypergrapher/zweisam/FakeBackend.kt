package com.hypergrapher.zweisam

import com.hypergrapher.zweisam.backend.Avatars
import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.backend.MessagesPage
import com.hypergrapher.zweisam.backend.Phrase
import com.hypergrapher.zweisam.backend.Progress
import com.hypergrapher.zweisam.backend.Summary
import com.hypergrapher.zweisam.backend.Translation
import com.hypergrapher.zweisam.notify.Address
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/** A backend that does nothing until a test says so. */
open class FakeBackend : ChatBackend {
    override val connected: Flow<Boolean> = MutableStateFlow(true)

    override val ready = MutableStateFlow(true)

    override fun newest(count: Int): Flow<MessagesPage> = emptyFlow()

    override fun avatars(): Flow<Avatars> = flowOf(Avatars())

    override fun engine(): Flow<String> = emptyFlow()

    override fun phrases(): Flow<List<Phrase>> = emptyFlow()

    val saved = mutableListOf<List<String?>>()

    override suspend fun savePhrase(
        id: String?,
        tr: String,
        de: String,
        note: String?,
    ) {
        saved += listOf(id, tr, de, note)
    }

    val removed = mutableListOf<String>()

    override suspend fun removePhrase(id: String) {
        removed += id
    }

    override fun summary(): Flow<Summary> = emptyFlow()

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

    var cleared = 0

    override suspend fun clearMessages() {
        cleared++
    }

    val engines = mutableListOf<String>()

    override suspend fun setEngine(engine: String) {
        engines += engine
    }

    /** One for every translation asked for, to be answered by the test. */
    val asked = mutableListOf<Asked>()

    class Asked(
        val text: String,
        val engine: String,
        val direction: String,
        val answer: CompletableDeferred<Translation> = CompletableDeferred(),
    )

    override suspend fun translate(
        text: String,
        engine: String,
        jobId: String,
        direction: String,
        avoid: String?,
    ): Translation = Asked(text, engine, direction).also { asked += it }.answer.await()

    override fun progress(jobId: String): Flow<Progress?> = emptyFlow()

    /** Every `messages:send`, also the refused ones. */
    val sent = mutableListOf<String>()

    /** How many of the next sends the server refuses. */
    var refusals = 0

    override suspend fun send(
        clientId: String,
        original: String,
        translated: String,
        engine: String,
        input: String,
    ) {
        sent += clientId
        check(refusals-- <= 0)
    }

    override suspend fun markRead(ids: List<String>) = Unit

    override suspend fun rate(
        id: String,
        rating: String,
    ) = Unit
}
