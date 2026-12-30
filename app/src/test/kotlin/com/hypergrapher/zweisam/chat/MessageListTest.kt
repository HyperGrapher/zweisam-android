package com.hypergrapher.zweisam.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import com.hypergrapher.zweisam.LONG
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.TODAY
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.message
import com.hypergrapher.zweisam.store.MessageRow
import com.hypergrapher.zweisam.text.copyFor
import com.hypergrapher.zweisam.ui.ZweisamTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Where the list stands, and what counts as read, on the S7 Edge's screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class MessageListTest {
    @get:Rule
    val rule = createComposeRule()

    private val t = copyFor(Lang.Turkish)
    private val read = mutableSetOf<String>()
    private var olderAsked = 0
    private val opened = mutableStateSetOf<String>()

    /** Newest first. The newest [unread] ones are from Susi and not read. */
    private fun talk(
        count: Int,
        unread: Int = 0,
    ) = (count downTo 1).map {
        val row = message(it, Person.Susi, "Mesaj $it", "Nachricht $it", "08:00")
        if (it > count - unread) row.copy(readAt = null) else row
    }

    private fun show(messages: List<MessageRow>): (List<MessageRow>) -> Unit {
        val state = mutableStateOf(ChatState(messages, live = true))
        rule.setContent {
            ZweisamTheme {
                ChatScreen(
                    state.value,
                    Person.Burak,
                    TODAY,
                    opened,
                    onLoadOlder = { olderAsked++ },
                    onRead = { read += it },
                )
            }
        }
        rule.waitForIdle()
        return { state.value = ChatState(it, live = true) }
    }

    private fun text(n: Int) = rule.onNodeWithText("Mesaj $n", substring = false, useUnmergedTree = true)

    @Test
    fun `opens at the end when all is read`() {
        show(talk(40))
        text(40).assertIsDisplayed()
        text(1).assertDoesNotExist()
    }

    @Test
    fun `opens at the first unread one, and only what is on screen counts as read`() {
        show(talk(40, unread = 20))
        text(21).assertIsDisplayed()
        text(40).assertDoesNotExist()
        assertTrue("id21" in read)
        assertTrue("id40" !in read)
    }

    @Test
    fun `a new message scrolls the one who is at the end`() {
        val update = show(talk(40))
        update(talk(41, unread = 1))
        rule.waitForIdle()
        text(41).assertIsDisplayed()
        assertTrue("id41" in read)
        rule.onNodeWithText(t.newMessage).assertDoesNotExist()
    }

    @Test
    fun `who reads older ones stays there and gets a button`() {
        val update = show(talk(40))
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(20)
        rule.waitForIdle()
        val before = text(20).getBoundsInRoot().top
        update(talk(41, unread = 1))
        rule.waitForIdle()
        assertEquals(before, text(20).getBoundsInRoot().top)
        assertTrue("id41" !in read)
        rule.onNodeWithText(t.newMessage).performClick()
        rule.waitForIdle()
        text(41).assertIsDisplayed()
    }

    @Test
    fun `unread messages are highlighted, and fade one after the other, the oldest first`() {
        val update = show(talk(10))
        val lit = hasStateDescription(t.newMessage)
        rule.onAllNodes(lit).assertCountEquals(0)
        rule.mainClock.autoAdvance = false
        update(talk(12, unread = 2))
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1000)
        rule.onAllNodes(lit).assertCountEquals(2)
        // Five seconds after they came into view, the older one has faded.
        rule.mainClock.advanceTimeBy(HIGHLIGHT_MS - 1000 + STAGGER_MS / 2)
        rule.onNode(lit).assertTextContains("Mesaj 12")
        rule.mainClock.advanceTimeBy(STAGGER_MS)
        rule.onAllNodes(lit).assertCountEquals(0)
    }

    @Test
    fun `asks for older ones near the top, and leads back down`() {
        show(talk(30))
        assertEquals(0, olderAsked)
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(29)
        rule.waitForIdle()
        assertTrue(olderAsked > 0)
        rule.onNodeWithContentDescription(t.toEnd).performClick()
        rule.waitForIdle()
        text(30).assertIsDisplayed()
    }

    @Test
    fun `opening keeps the start in place, closing keeps the button`() {
        show(LONG.map { it.copy(createdAt = it.createdAt + 1) } + talk(8))
        val own = { rule.onNodeWithText("Günaydın canım", substring = true, useUnmergedTree = true) }
        val button = { name: String -> rule.onNodeWithText(name, useUnmergedTree = true) }
        // Its end, where the button is.
        val top = own().getBoundsInRoot().top
        button(t.otherWhole).performClick()
        rule.waitForIdle()
        assertTrue(kotlin.math.abs((own().getBoundsInRoot().top - top).value) < 2)
        button(t.otherShort).assertIsNotDisplayed()

        button(t.otherShort).performScrollTo()
        rule.waitForIdle()
        val at = button(t.otherShort).getBoundsInRoot().top
        button(t.otherShort).performClick()
        rule.waitForIdle()
        assertTrue(kotlin.math.abs((button(t.otherWhole).getBoundsInRoot().top - at).value) < 2)
    }
}
