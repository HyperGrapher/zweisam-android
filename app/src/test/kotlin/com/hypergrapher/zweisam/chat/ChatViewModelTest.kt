package com.hypergrapher.zweisam.chat

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hypergrapher.zweisam.FakeBackend
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.MessagesPage
import com.hypergrapher.zweisam.store.MessageDatabase
import com.hypergrapher.zweisam.store.MessageStore
import com.hypergrapher.zweisam.store.UnsentRow
import com.hypergrapher.zweisam.store.answer
import com.hypergrapher.zweisam.store.toRow
import com.hypergrapher.zweisam.waitUntil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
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

/** What makes the phone click. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ChatViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database =
        Room.inMemoryDatabaseBuilder(context, MessageDatabase::class.java).allowMainThreadQueries().build()
    private val answers = MutableStateFlow(answer(3, 1, done = true))
    private val backend =
        object : FakeBackend() {
            override fun newest(count: Int) = answers
        }

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun close() {
        Dispatchers.resetMain()
        database.close()
    }

    @Test
    fun `only what is newer than before has arrived`() {
        val model = ChatViewModel(MessageStore(database), flowOf(backend), flowOf(true), Dispatchers.Unconfined)
        val arrived = mutableListOf<String>()
        model.viewModelScope.launch { model.arrived.collect { arrived += it } }
        assertEquals("what was there on opening", emptyList<String>(), arrived)

        answers.value = answer(4, 1, done = true)
        assertEquals(listOf("susi"), arrived)

        // Older ones, loaded later, and a change to one that is there.
        answers.value = MessagesPage(answer(4, 1).page.map { it.copy(rating = "good") }, true, "")
        answers.value = answer(4, 0, done = true)
        assertEquals(listOf("susi"), arrived)
        model.viewModelScope.cancel()
    }

    @Test
    fun `a message of the outbox stays until the server's copy is there, and only once`() {
        val unsent = MutableStateFlow(listOf(UnsentRow("m4", 1e13, "a", "b", "gemma", "typed").toRow(Person.Susi)))
        val model =
            ChatViewModel(
                MessageStore(database),
                flowOf(backend),
                flowOf(true),
                Dispatchers.Unconfined,
                unsent,
                stuck = flowOf(true),
            )
        model.viewModelScope.launch { model.state.collect {} }

        fun shown() =
            model.state.value
                ?.messages
                .orEmpty()
                .map { it.clientId }
        waitUntil { shown() == listOf("m4", "m3", "m2", "m1") }
        assertEquals(setOf("m4"), model.state.value?.waiting)
        assertEquals(true, model.state.value?.unsent)

        // Confirmed, but the copy is still on its way.
        unsent.value = emptyList()
        waitUntil { model.state.value?.unsent == false }
        assertEquals(listOf("m4", "m3", "m2", "m1"), shown())

        answers.value = answer(4, 1, done = true)
        waitUntil { model.state.value?.waiting == emptySet<String>() }
        assertEquals(listOf("m4", "m3", "m2", "m1"), shown())
        model.viewModelScope.cancel()
    }

    @Test
    fun `a message that is on its way for long doesn't look sent`() {
        val clock = TestCoroutineScheduler()
        Dispatchers.setMain(UnconfinedTestDispatcher(clock))
        val unsent = MutableStateFlow(listOf(UnsentRow("m9", 0.0, "a", "b", "gemma", "typed").toRow(Person.Susi)))
        val model =
            ChatViewModel(
                MessageStore(database),
                flowOf(backend),
                flowOf(true),
                Dispatchers.Unconfined,
                unsent,
                now = { clock.currentTime },
            )
        model.viewModelScope.launch { model.state.collect {} }
        waitUntil {
            model.state.value
                ?.messages
                ?.any { it.clientId == "m9" } == true
        }
        assertEquals(emptySet<String>(), model.state.value?.waiting)

        clock.advanceTimeBy(LATE_AFTER_MS + 1)
        waitUntil { model.state.value?.waiting == setOf("m9") }
        model.viewModelScope.cancel()
    }
}
