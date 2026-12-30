package com.hypergrapher.zweisam.backend

import com.hypergrapher.zweisam.notify.Address
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** As in the web app's `convex/schema.ts`. Numbers arrive as `Double`. */
@Serializable
data class Message(
    val _id: String,
    val _creationTime: Double,
    val clientId: String,
    val author: String,
    val sourceLang: String,
    val original: String,
    val translated: String,
    val engine: String,
    val input: String,
    val readAt: Double? = null,
    val rating: String? = null,
)

/** Newest first. */
@Serializable
data class MessagesPage(
    val page: List<Message>,
    val isDone: Boolean,
    val continueCursor: String,
)

/** The address of each one's picture. */
@Serializable
data class Avatars(
    val burak: String? = null,
    val susi: String? = null,
)

/** What `translate:run` answers: a text and who wrote it, or what went wrong. */
@Serializable
data class Translation(
    val text: String? = null,
    val engine: String? = null,
    /** Set when the free allowance of this engine is used up. */
    val switchedFrom: String? = null,
    val error: String? = null,
)

/** How many parts of a long text are translated. */
@Serializable
data class Progress(
    val done: Double,
    val total: Double,
)

/** `settings:get`. */
@Serializable
data class Settings(
    val engine: String,
)

/** A name or a word both use, `phrases:list`. */
@Serializable
data class Phrase(
    val tr: String,
    val de: String,
    val note: String? = null,
    val _id: String = "",
)

/** How often a translator's message was called good or odd. */
@Serializable
data class Score(
    val good: Double,
    val odd: Double,
)

/** DeepL's free characters. */
@Serializable
data class Characters(
    val used: Double,
    val limit: Double,
)

/** `push:config`. */
@Serializable
data class PushConfig(
    val key: String? = null,
)

/** `usage:summary`. */
@Serializable
data class Summary(
    val gemma: Score,
    val deepl: Score,
    val characters: Characters? = null,
)

/** What the conversation and the dock ask of the backend. The queries only answer once Convex knows who is asking. */
interface ChatBackend {
    /** The connection to Convex stands. */
    val connected: Flow<Boolean>

    /** The newest [count] messages, live. To load older ones, ask again with a bigger count. */
    fun newest(count: Int): Flow<MessagesPage>

    fun avatars(): Flow<Avatars>

    /** For the recognition, so it spells them right. */
    fun phrases(): Flow<List<Phrase>>

    /** Without an [id] it is a new one. */
    suspend fun savePhrase(
        id: String?,
        tr: String,
        de: String,
        note: String?,
    )

    suspend fun removePhrase(id: String)

    fun summary(): Flow<Summary>

    suspend fun refreshUsage()

    /** A JPEG, as my own picture. */
    suspend fun uploadAvatar(image: ByteArray)

    suspend fun removeAvatar()

    /** Convex knows who is asking. Before that every call fails. */
    val ready: Flow<Boolean>

    /** The translator this person chose last. */
    fun engine(): Flow<String>

    suspend fun setEngine(engine: String)

    /** `send` translates from my language into the other one, `check` back into mine. */
    suspend fun translate(
        text: String,
        engine: String,
        jobId: String,
        direction: String,
        avoid: String? = null,
    ): Translation

    /** Null until a long translation has started, and after it. */
    fun progress(jobId: String): Flow<Progress?>

    /** The same [clientId] twice is one message. */
    suspend fun send(
        clientId: String,
        original: String,
        translated: String,
        engine: String,
        input: String,
    )

    /** At most 100 at once. */
    suspend fun markRead(ids: List<String>)

    /** Deletes the whole conversation, for both and for good. */
    suspend fun clearMessages()

    /** The server's public key for notifications, null if it has none. */
    fun pushKey(): Flow<String?>

    suspend fun pushSubscribe(address: Address)

    suspend fun pushUnsubscribe(endpoint: String)

    /** How many messages wait for me, at most 99. */
    fun unread(): Flow<Double>

    /** The same rating again removes it. */
    suspend fun rate(
        id: String,
        rating: String,
    )
}
