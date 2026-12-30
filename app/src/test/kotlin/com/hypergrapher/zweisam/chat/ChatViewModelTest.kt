package com.hypergrapher.zweisam.chat

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hypergrapher.zweisam.backend.Avatars
import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.backend.MessagesPage
import com.hypergrapher.zweisam.store.MessageDatabase
import com.hypergrapher.zweisam.store.MessageStore
import com.hypergrapher.zweisam.store.answer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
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
        object : ChatBackend {
            override val connected = flowOf(true)

            override fun newest(count: Int) = answers

            override fun avatars() = flowOf(Avatars())

            override suspend fun markRead(ids: List<String>) = Unit

            override suspend fun rate(
                id: String,
                rating: String,
            ) = Unit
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
}
