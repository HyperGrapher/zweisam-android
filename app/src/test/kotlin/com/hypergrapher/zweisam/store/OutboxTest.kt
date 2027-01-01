package com.hypergrapher.zweisam.store

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hypergrapher.zweisam.FakeBackend
import com.hypergrapher.zweisam.waitUntil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What would lose a message, or send it twice. */
@RunWith(RobolectricTestRunner::class)
class OutboxTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(Job() + Dispatchers.Default)
    private var database: MessageDatabase? = null

    @After
    fun close() {
        // To the end, or a job still reads while the database closes, and a later test gets the blame.
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        database?.close()
    }

    private fun open() = MessageDatabase.open(context).also { database = it }

    private fun row(
        clientId: String,
        at: Double,
    ) = UnsentRow(clientId, at, "Merhaba", "Hallo", "gemma", "typed")

    private fun Outbox.left() = runBlocking { unsent.first().map { it.clientId } }

    @Test
    fun `waits for the connection, sends oldest first, and each only once`() {
        val outbox = Outbox(open())
        val backend = FakeBackend().apply { ready.value = false }
        runBlocking {
            outbox.add(row("b", 2.0))
            outbox.add(row("a", 1.0))
        }
        scope.launch { outbox.deliver(flowOf(backend)) }
        Thread.sleep(100)
        assertEquals(emptyList<String>(), backend.sent)

        backend.ready.value = true
        waitUntil { outbox.left().isEmpty() }
        assertEquals(listOf("a", "b"), backend.sent)
    }

    @Test
    fun `a refused message stays and is tried again`() {
        val outbox = Outbox(open())
        val backend = FakeBackend().apply { refusals = 1 }
        runBlocking { outbox.add(row("a", 1.0)) }
        scope.launch { outbox.deliver(flowOf(backend)) }
        waitUntil { outbox.stuck.value }
        assertEquals(listOf("a"), outbox.left())
        waitUntil { outbox.left().isEmpty() }
        assertEquals(listOf("a", "a"), backend.sent)
        // Cleared just after the message is gone.
        waitUntil { !outbox.stuck.value }
    }

    /** The phone already has A2's database, with messages in it. */
    @Test
    fun `the database of the version before keeps its messages and gets an outbox`() {
        val file = context.getDatabasePath("messages.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            old.execSQL(
                "CREATE TABLE `messages` (`clientId` TEXT NOT NULL, `id` TEXT NOT NULL, `createdAt` REAL NOT NULL, " +
                    "`author` TEXT NOT NULL, `sourceLang` TEXT NOT NULL, `original` TEXT NOT NULL, " +
                    "`translated` TEXT NOT NULL, `engine` TEXT NOT NULL, `input` TEXT NOT NULL, `readAt` REAL, " +
                    "`rating` TEXT, PRIMARY KEY(`clientId`))",
            )
            old.execSQL("CREATE TABLE `avatars` (`person` TEXT NOT NULL, `url` TEXT NOT NULL, PRIMARY KEY(`person`))")
            old.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            old.execSQL("INSERT INTO room_master_table VALUES(42, '71bb8376026419612396330dc5b529ca')")
            old.execSQL("INSERT INTO messages VALUES('m1','id1',1,'susi','de','a','b','gemma','typed',NULL,NULL)")
            old.version = 1
        }
        val database = open()
        val kept = runBlocking { database.messages().newest(5).first() }
        assertEquals(listOf("m1"), kept.map { it.clientId })
        val outbox = Outbox(database)
        runBlocking { outbox.add(row("a", 1.0)) }
        assertEquals(listOf("a"), outbox.left())
    }
}
