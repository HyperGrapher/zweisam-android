package com.hypergrapher.zweisam.store

import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.Avatars
import com.hypergrapher.zweisam.backend.MessagesPage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** How many messages stay on the phone. */
const val KEPT = 200

/**
 * What the conversation shows always comes from here, so the last messages are there at once, also without a
 * connection.
 *
 * What is kept is always a run of messages without a hole. An answer replaces everything from its oldest message on.
 * If it doesn't reach back to what was kept, more arrived in between than it holds, and the old ones are dropped.
 *
 * Writing needs the [owner] from before the request: an answer that arrives after signing out is thrown away.
 */
class MessageStore(
    private val database: MessageDatabase,
) {
    private val dao = database.messages()

    @get:Synchronized
    var owner = 0
        private set

    /** Newest first. */
    fun newest(limit: Int): Flow<List<MessageRow>> = dao.newest(limit)

    val avatars: Flow<Map<Person, String>> =
        dao.avatars().map { rows ->
            rows.mapNotNull { row -> Person.entries.find { it.id == row.person }?.let { it to row.url } }.toMap()
        }

    /** [asked] is how many messages the answer was asked for. */
    @Synchronized
    fun keep(
        owner: Int,
        answer: MessagesPage,
        asked: Int,
    ) {
        if (owner != this.owner) return
        database.runInTransaction {
            val oldest = answer.page.lastOrNull()?._creationTime
            if (answer.isDone || oldest == null || !dao.reaches(oldest)) {
                dao.deleteAll()
            } else {
                dao.deleteFrom(oldest)
            }
            dao.insert(answer.page.map { it.toRow() })
            dao.trim(maxOf(KEPT, asked))
        }
    }

    @Synchronized
    fun keep(
        owner: Int,
        avatars: Avatars,
    ) {
        if (owner != this.owner) return
        val rows =
            listOfNotNull(
                avatars.burak?.let { AvatarRow(Person.Burak.id, it) },
                avatars.susi?.let { AvatarRow(Person.Susi.id, it) },
            )
        database.runInTransaction {
            dao.deleteAvatars()
            dao.insertAvatars(rows)
        }
    }

    /** Drops what was loaded beyond the usual, when the conversation is opened. */
    @Synchronized
    fun trim() = dao.trim(KEPT)

    /** Somebody signs out. */
    @Synchronized
    fun forget() {
        owner++
        database.clearAllTables()
    }
}
