package com.hypergrapher.zweisam.dock

import android.content.Context
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hypergrapher.zweisam.FakeBackend
import com.hypergrapher.zweisam.backend.Translation
import com.hypergrapher.zweisam.store.Drafts
import com.hypergrapher.zweisam.store.MessageDatabase
import com.hypergrapher.zweisam.store.Outbox
import com.hypergrapher.zweisam.waitUntil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A draft store in memory. */
private class Memory : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
        transform(data.value).also { data.value = it }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DockViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database =
        Room.inMemoryDatabaseBuilder(context, MessageDatabase::class.java).allowMainThreadQueries().build()
    private val outbox = Outbox(database)
    private val drafts = Drafts(Memory())
    private val backend = FakeBackend()
    private val online = MutableStateFlow(true)
    private val clock = TestCoroutineScheduler()
    private val models = mutableListOf<DockViewModel>()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher(clock))

    @After
    fun close() {
        models.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
        database.close()
    }

    private fun model() = DockViewModel(drafts, outbox, flowOf(backend), online) { 5 }.also { models += it }

    private fun DockViewModel.type(text: String) {
        open()
        field.setTextAndPlaceCursorAtEnd(text)
        Snapshot.sendApplyNotifications()
    }

    private fun unsent() = runBlocking { outbox.unsent.first() }

    @Test
    fun `what is translated and sent waits in the outbox, and the box is empty`() {
        val model = model()
        model.type("  Merhaba ")
        model.translate()
        backend.asked
            .single()
            .answer
            .complete(Translation("Hallo", "gemma"))
        assertEquals(Mode.Preview, model.state.mode)
        model.send()
        model.send()
        waitUntil { model.state.mode == Mode.Idle }
        val row = unsent().single()
        assertEquals(
            listOf("Merhaba", "Hallo", "gemma", "typed"),
            listOf(row.original, row.translated, row.engine, row.input),
        )
        assertEquals("", model.field.text.toString())
        assertEquals("", runBlocking { drafts.read() }.text)
    }

    @Test
    fun `without a translation, the same text goes out twice and nobody is asked`() {
        val model = model()
        model.type(" ❤️ ")
        model.sendAsIs()
        model.sendAsIs()
        waitUntil { model.state.mode == Mode.Idle }
        val row = unsent().single()
        assertEquals("❤️" to "❤️", row.original to row.translated)
        assertEquals(0, backend.asked.size)
        assertEquals("", model.field.text.toString())
    }

    @Test
    fun `an unfinished text is there after the app was closed`() {
        model().type("Yarın")
        assertEquals("Yarın", model().field.text.toString())
    }

    @Test
    fun `deleted by mistake, it comes back`() {
        val model = model()
        model.type("Yarın")
        val old = checkNotNull(model.discard())
        assertEquals("", model.field.text.toString())
        model.restore(old)
        assertEquals("Yarın", model.field.text.toString())
    }

    @Test
    fun `an answer for an older text is ignored`() {
        val model = model()
        model.type("Merhaba")
        model.translate()
        model.back()
        model.type("Selam")
        backend.asked
            .single()
            .answer
            .complete(Translation("Hallo", "gemma"))
        assertEquals(Mode.Typing, model.state.mode)
        assertEquals(emptyMap<Engine, String>(), model.state.results)
    }

    @Test
    fun `waiting ends when the connection goes or no answer comes`() {
        val model = model()
        model.type("Merhaba")
        model.translate()
        online.value = false
        assertEquals(Mode.Error, model.state.mode)

        online.value = true
        model.again()
        clock.advanceTimeBy(PATIENCE_MS + 1)
        clock.runCurrent()
        assertEquals(Mode.Error, model.state.mode)
    }

    @Test
    fun `the back button goes one step and never throws the text away`() {
        val model = model()
        model.type("Merhaba")
        model.full(true)
        model.back()
        assertEquals(Mode.Typing to false, model.state.mode to model.state.full)
        model.back()
        assertEquals(Mode.Idle to "Merhaba", model.state.mode to model.state.text)
    }

    @Test
    fun `a message the phone can't keep stays in the dock, and that is said`() {
        val model = model()
        var told = 0
        model.viewModelScope.launch { model.notSaved.collect { told++ } }
        model.type("Merhaba")
        model.translate()
        backend.asked
            .single()
            .answer
            .complete(Translation("Hallo", "gemma"))
        // As when the storage is full: every new row is refused.
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER full BEFORE INSERT ON outbox BEGIN SELECT RAISE(ABORT, 'full'); END",
        )
        model.send()
        waitUntil { told == 1 }
        assertEquals(Mode.Preview, model.state.mode)
        assertEquals("Merhaba", model.field.text.toString())
    }
}
