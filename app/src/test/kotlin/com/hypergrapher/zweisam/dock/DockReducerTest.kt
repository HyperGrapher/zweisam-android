package com.hypergrapher.zweisam.dock

import com.hypergrapher.zweisam.dock.DockAction
import com.hypergrapher.zweisam.dock.DockAction.Answer
import com.hypergrapher.zweisam.dock.DockAction.Check
import com.hypergrapher.zweisam.dock.DockAction.Checked
import com.hypergrapher.zweisam.dock.DockAction.Compare
import com.hypergrapher.zweisam.dock.DockAction.Discard
import com.hypergrapher.zweisam.dock.DockAction.Edit
import com.hypergrapher.zweisam.dock.DockAction.Fail
import com.hypergrapher.zweisam.dock.DockAction.Fold
import com.hypergrapher.zweisam.dock.DockAction.Full
import com.hypergrapher.zweisam.dock.DockAction.Heard
import com.hypergrapher.zweisam.dock.DockAction.Open
import com.hypergrapher.zweisam.dock.DockAction.Prefer
import com.hypergrapher.zweisam.dock.DockAction.Request
import com.hypergrapher.zweisam.dock.DockAction.Restore
import com.hypergrapher.zweisam.dock.DockAction.Show
import com.hypergrapher.zweisam.dock.DockAction.Write
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tests of the web app's `reducer.test.ts`. */
class DockReducerTest {
    private fun DockState.then(vararg actions: DockAction) = actions.fold(this, ::reduce)

    private fun after(vararg actions: DockAction) = startState("").then(*actions)

    private val typed = after(Open, Edit("Merhaba"))
    private val asked = typed.then(Request(Engine.Gemma, "1"))
    private val shown = asked.then(answer("1", Engine.Gemma))

    private fun answer(
        id: String,
        engine: Engine,
        text: String = engine.id,
    ) = Answer(id, engine, engine, text)

    @Test
    fun `idle - open and fold keep the text, discard clears it`() {
        assertEquals(Mode.Typing to "Merhaba", typed.mode to typed.text)
        assertEquals(Mode.Idle to "Merhaba", typed.then(Fold).let { it.mode to it.text })
        assertEquals(Mode.Idle to "", typed.then(Discard).let { it.mode to it.text })
    }

    @Test
    fun `a discarded text comes back, but never over a new one`() {
        val restore = Restore("Merhaba")
        assertEquals(Mode.Typing to "Merhaba", after(Discard, restore).let { it.mode to it.text })
        assertEquals("Yeni", after(Edit("Yeni"), restore).text)
    }

    @Test
    fun `emoji, numbers and marks need no translation`() {
        assertEquals(emptyList<String>(), listOf("❤️", "😘😘", "👍 !", "18:30", "1️⃣").filter(::hasWords))
        assertEquals(listOf("ok ❤️", "çok"), listOf("ok ❤️", "çok").filter(::hasWords))
    }

    @Test
    fun `a draft opens the box again`() {
        assertEquals(Mode.Typing to "Mer", startState("Mer").let { it.mode to it.text })
        assertEquals(Mode.Idle, startState("").mode)
    }

    @Test
    fun `the editor is the same state, only larger`() {
        val large = typed.then(Full(true))
        assertEquals(typed.copy(full = true), large)
        assertEquals(typed, large.then(Full(false)))
        assertEquals(false, large.then(Request(Engine.Gemma, "1")).full)
        assertEquals(false, shown.then(Full(true)).full)
    }

    @Test
    fun `translating - an answer shows the preview`() {
        assertEquals(Mode.Translating, asked.mode)
        assertEquals(Mode.Preview, shown.mode)
        assertEquals(mapOf(Engine.Gemma to "gemma"), shown.results)
    }

    @Test
    fun `translating - a failure is an error, and the text stays`() {
        val failed = asked.then(Fail("1", Engine.Gemma))
        assertEquals(Mode.Error to "Merhaba", failed.mode to failed.text)
        val again = failed.then(Request(Engine.DeepL, "2"))
        assertEquals(Mode.Translating to Engine.DeepL, again.mode to again.engine)
        assertEquals(Mode.Typing, failed.then(Write).mode)
    }

    @Test
    fun `an answer to an older text or an older request is ignored`() {
        val edited = asked.then(Write, Edit("Selam"))
        assertSame(edited, edited.then(answer("1", Engine.Gemma)))
        val again = asked.then(Request(Engine.Gemma, "2"))
        assertSame(again, again.then(answer("1", Engine.Gemma)))
        assertSame(again, again.then(Fail("1", Engine.Gemma)))
    }

    @Test
    fun `a used-up engine hands over, and the screen can say so`() {
        val handed = asked.then(Answer("1", Engine.Gemma, Engine.DeepL, "Hallo", switchedFrom = Engine.Gemma))
        assertEquals(Mode.Preview, handed.mode)
        assertEquals(Engine.DeepL, handed.engine)
        assertEquals(Engine.Gemma, handed.usedUp)
        assertEquals(mapOf(Engine.DeepL to "Hallo"), handed.results)
    }

    @Test
    fun `switching back needs no new request`() {
        val both = shown.then(Request(Engine.DeepL, "2"), answer("2", Engine.DeepL))
        assertEquals(Engine.DeepL, both.engine)
        val back = both.then(Show(Engine.Gemma))
        assertEquals(Mode.Preview to Engine.Gemma, back.mode to back.engine)
        assertEquals(mapOf(Engine.Gemma to "gemma", Engine.DeepL to "deepl"), back.results)
        assertSame(shown, shown.then(Show(Engine.DeepL)))
    }

    @Test
    fun `editing clears the results, looking at the text doesn't`() {
        val writing = shown.then(Write)
        assertEquals(Mode.Typing to false, writing.mode to writing.full)
        assertSame(writing, writing.then(Edit("Merhaba")))
        assertTrue(writing.then(Edit("Selam")).results.isEmpty())
    }

    @Test
    fun `a long text opens in the editor again`() {
        val text = "uzun ".repeat(60)
        assertTrue(isLong(text))
        assertTrue(after(Edit(text), Write).full)
        assertTrue(isLong("a\n".repeat(6)))
        assertEquals(false, isLong("a\n".repeat(5)))
    }

    @Test
    fun `say it differently - a new wording replaces the old one`() {
        val again = shown.then(Request(Engine.Gemma, "2"))
        assertEquals("Na du", again.then(answer("2", Engine.Gemma, "Na du")).results[Engine.Gemma])
        val failed = again.then(Fail("2", Engine.Gemma))
        assertEquals(Mode.Preview, failed.mode)
        assertTrue(failed.keptOld)
        assertEquals(mapOf(Engine.Gemma to "gemma"), failed.results)
    }

    private val comparing = typed.then(Compare(mapOf(Engine.Gemma to "1", Engine.DeepL to "2")))

    @Test
    fun `compare - each one shows when it arrives, and one is taken`() {
        val first = comparing.then(answer("2", Engine.DeepL))
        assertEquals(Mode.Compare, first.mode)
        assertEquals("deepl", first.results[Engine.DeepL])
        assertEquals("1", first.waiting[Engine.Gemma])
        val taken = first.then(answer("1", Engine.Gemma), Show(Engine.DeepL))
        assertEquals(Mode.Preview to Engine.DeepL, taken.mode to taken.engine)
    }

    @Test
    fun `compare - one failure shows the other, two are an error`() {
        val one = comparing.then(Fail("1", Engine.Gemma))
        assertEquals(Mode.Compare, one.mode)
        assertEquals(Mode.Compare, one.then(answer("2", Engine.DeepL)).mode)
        assertEquals(Mode.Error, one.then(Fail("2", Engine.DeepL)).mode)
    }

    @Test
    fun `compare - a used-up engine doesn't replace the other's answer`() {
        val handed =
            comparing.then(
                answer("2", Engine.DeepL),
                Answer("1", Engine.Gemma, Engine.DeepL, "second DeepL", switchedFrom = Engine.Gemma),
            )
        assertEquals(mapOf(Engine.DeepL to "deepl"), handed.results)
        assertEquals(Engine.Gemma, handed.usedUp)
    }

    @Test
    fun `check back`() {
        val loading = shown.then(Check(Engine.Gemma, "c"))
        assertEquals(CheckBack.Loading("c"), loading.checks[Engine.Gemma])
        assertSame(loading, loading.then(Checked(Engine.Gemma, "old", "x")))
        assertEquals(CheckBack.Done("Selam"), loading.then(Checked(Engine.Gemma, "c", "Selam")).checks[Engine.Gemma])
        assertEquals(CheckBack.Failed, loading.then(Checked(Engine.Gemma, "c", null)).checks[Engine.Gemma])
        // A new wording needs a new check.
        val renewed = loading.then(Request(Engine.Gemma, "2"), answer("2", Engine.Gemma, "Na du"))
        assertNull(renewed.checks[Engine.Gemma])
    }

    @Test
    fun `the saved engine only counts before there is a translation`() {
        val prefer = Prefer(Engine.DeepL)
        assertEquals(Engine.DeepL, after(prefer).engine)
        assertEquals(Engine.Gemma, shown.then(prefer).engine)
        assertEquals(Engine.DeepL, after(prefer, Discard).engine)
    }

    @Test
    fun `speech opens the text to be checked, never the translation`() {
        val heard = after(Heard("Merhaba canım"))
        assertEquals(DockState(mode = Mode.Typing, text = "Merhaba canım", voice = true), heard)
        assertTrue(after(Heard("Merhaba canım. ".repeat(20))).full)
    }

    @Test
    fun `speech replaces the text or joins it, and makes translations old`() {
        val replaced = shown.then(Heard("Yeni"))
        assertEquals("Yeni", replaced.text)
        assertTrue(replaced.results.isEmpty())
        assertEquals("Merhaba canım", typed.then(Heard("canım", Selection(7, 7))).text)
    }

    @Test
    fun `spoken text gets its spaces, and the cursor goes behind it`() {
        fun spoken(
            text: String,
            start: Int,
            end: Int = start,
        ) = insert(text, "canım", Selection(start, end))
        assertEquals(Inserted("Merhaba canım nasılsın?", 13), spoken("Merhaba nasılsın?", 8))
        assertEquals("Merhaba canım, iyi misin?", spoken("Merhaba, iyi misin?", 7).text)
        assertEquals("Merhaba canım!", spoken("Merhaba Susi!", 8, 12).text)
        assertEquals("Merhaba\ncanım", spoken("Merhaba\n", 8).text)
    }

    @Test
    fun `a text counts as spoken until the box is empty`() {
        val heard = Heard("Merhaba")
        assertTrue(after(heard, Edit("Merhaba!")).voice)
        assertEquals(false, after(heard, Edit("")).voice)
        assertEquals(false, after(heard, Discard).voice)
        assertTrue(startState("Merhaba", true).voice)
    }

    @Test
    fun `every new text starts with the saved translator`() {
        // DeepL is saved, and Gemma was asked for this one.
        val once = after(Prefer(Engine.DeepL), DockAction.Edit("Merhaba"), DockAction.Request(Engine.Gemma, "1"))
        assertEquals(Engine.Gemma, once.engine)
        assertEquals(Engine.DeepL, once.then(DockAction.Discard).engine)
        assertEquals(Engine.DeepL, once.then(DockAction.Edit("Merhaba canım")).engine)
        assertEquals(Engine.DeepL, once.then(DockAction.Heard("Selam")).engine)
    }
}
