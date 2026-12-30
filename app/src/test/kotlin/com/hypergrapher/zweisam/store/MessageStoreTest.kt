package com.hypergrapher.zweisam.store

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hypergrapher.zweisam.backend.Message
import com.hypergrapher.zweisam.backend.MessagesPage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The backend's message number [n]. A higher number is newer. */
fun sent(
    n: Int,
    rating: String? = null,
) = Message("id$n", n.toDouble(), "m$n", "susi", "de", "Hallo $n", "Merhaba $n", "gemma", "typed", rating = rating)

/** An answer with the messages [newest] down to [oldest]. */
fun answer(
    newest: Int,
    oldest: Int,
    done: Boolean = false,
) = MessagesPage((newest downTo oldest).map { sent(it) }, done, "")

@RunWith(RobolectricTestRunner::class)
class MessageStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database =
        Room.inMemoryDatabaseBuilder(context, MessageDatabase::class.java).allowMainThreadQueries().build()
    private val store = MessageStore(database)

    @After
    fun close() = database.close()

    private fun kept() = runBlocking { store.newest(1000).first() }.map { it.clientId.drop(1).toInt() }

    @Test
    fun `an answer that overlaps leaves no hole and no double`() {
        store.keep(0, answer(60, 31), 30)
        store.keep(0, answer(75, 46), 30)
        assertEquals((75 downTo 31).toList(), kept())
    }

    @Test
    fun `when more arrived than an answer holds, the old ones go instead of leaving a hole`() {
        store.keep(0, answer(60, 31), 30)
        store.keep(0, answer(130, 101), 30)
        assertEquals((130 downTo 101).toList(), kept())
    }

    @Test
    fun `a newer state of a message replaces the older one`() {
        store.keep(0, answer(3, 1, done = true), 30)
        store.keep(0, MessagesPage(listOf(sent(3, "good"), sent(2), sent(1)), true, ""), 30)
        val rows = runBlocking { store.newest(10).first() }
        assertEquals(listOf("good", null, null), rows.map { it.rating })
    }

    @Test
    fun `200 stay on the phone`() {
        store.keep(0, answer(230, 1), 230)
        assertEquals(230, kept().size)
        store.trim()
        assertEquals((230 downTo 31).toList(), kept())
    }

    @Test
    fun `signing out empties it, and a late answer stays out`() {
        val before = store.owner
        store.keep(before, answer(5, 1), 30)
        store.forget()
        store.keep(before, answer(6, 1), 30)
        assertEquals(emptyList<Int>(), kept())
    }
}
