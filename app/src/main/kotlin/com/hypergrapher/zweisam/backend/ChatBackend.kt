package com.hypergrapher.zweisam.backend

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

/** What the conversation asks of the backend. The queries only answer once Convex knows who is asking. */
interface ChatBackend {
    /** The connection to Convex stands. */
    val connected: Flow<Boolean>

    /** The newest [count] messages, live. To load older ones, ask again with a bigger count. */
    fun newest(count: Int): Flow<MessagesPage>

    fun avatars(): Flow<Avatars>

    /** At most 100 at once. */
    suspend fun markRead(ids: List<String>)

    /** The same rating again removes it. */
    suspend fun rate(
        id: String,
        rating: String,
    )
}
