package com.hypergrapher.zweisam.settings

import androidx.lifecycle.viewModelScope
import com.hypergrapher.zweisam.FakeBackend
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.Phrase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val backend = FakeBackend()
    private var model: SettingsViewModel? = null

    @Before
    fun main() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun close() {
        model?.viewModelScope?.cancel()
        Dispatchers.resetMain()
    }

    private fun model(online: Boolean) =
        SettingsViewModel(Person.Burak, flowOf(backend), flowOf(online)).also { model = it }

    @Test
    fun `a word is sent without the spaces around it`() {
        assertTrue(model(online = true).save(null, " aşkım ", "mein Schatz", "  "))
        assertEquals(listOf(listOf(null, "aşkım", "mein Schatz", null)), backend.saved)
    }

    @Test
    fun `without a connection nothing is sent, and that is said`() =
        runBlocking {
            val model = model(online = false)
            assertFalse(model.save(null, "a", "b", ""))
            assertFalse(model.delete(Phrase("a", "b", _id = "1")))
            assertEquals(Said.NotSaved, model.said.first())
            assertTrue(backend.saved.isEmpty())
            assertTrue(backend.removed.isEmpty())
        }

    @Test
    fun `without a connection no chat is deleted, so none goes later by surprise`() =
        runBlocking {
            val model = model(online = false)
            model.clearChats()
            assertEquals(Said.NotCleared, model.said.first())
            assertEquals(0, backend.cleared)
        }
}
