package com.hypergrapher.zweisam

import android.Manifest
import android.content.ClipboardManager
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.ParcelFileDescriptor.AutoCloseInputStream
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.hypergrapher.zweisam.asr.ASR_VERSION
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.asr.ModelState
import com.hypergrapher.zweisam.text.copyFor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

/**
 * The app on a real Android 8, as on Burak's phone. CI passes `webUrl`, where it serves the web app's `public` folder,
 * so the real download, the real library and the real model take part.
 */
class AndroidEightTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as App
    private val webUrl =
        requireNotNull(InstrumentationRegistry.getArguments().getString("webUrl")) { "webUrl is missing" }
    private val t = copyFor(Lang.Turkish)
    private var activity: ActivityScenario<MainActivity>? = null

    @Before
    fun clean() {
        app.container.crashReport.delete()
        runBlocking { app.container.sessions.signOut() }
    }

    @After
    fun close() {
        activity?.close()
    }

    @Test
    fun replacesADamagedModelWritesDownTheTurkishClipAndListens() {
        damageTheModel()
        open(webUrl)
        openSpeedPage()
        runSpeedTest()
        rule.onNodeWithText(t.copyResults).performClick()
        rule.waitFor(t.copied)
        assertTrue(copied(), SENTENCE in copied())

        // The emulator has no voice. What counts is that recording works and comes to an end.
        allowMicrophone()
        rule.onNodeWithText(t.speakTen).performClick()
        rule.waitUntil(60_000) {
            rule.has(t.nothingHeard) || rule.has(t.ownVoice("0:10"))
        }
        assertEquals(
            "the recording is deleted",
            false,
            app.container.recorder.file
                .exists(),
        )
    }

    @Test
    fun offersAnotherTryWithoutAConnection() {
        File(app.noBackupFilesDir, "asr/$ASR_VERSION").deleteRecursively()
        open("http://10.0.2.2:9")
        openSpeedPage()
        rule.onNodeWithText(t.speedStart).performClick()
        rule.waitFor(t.modelFailed)
        rule.onNodeWithText(t.tryAgain).performClick()
        rule.waitFor(t.modelFailed)
    }

    @Test
    fun showsACrashOnce() {
        app.container.crashReport.write(NoSuchFieldError("No static field EPOCH"))
        open(webUrl)
        rule.waitFor(t.crashed)
        rule.onNodeWithText(t.copyDetails).performClick()
        rule.waitFor(t.copied)
        val expected = "Android 8.0.0\njava.lang.NoSuchFieldError: No static field EPOCH\n  at com.hypergrapher."
        assertTrue(copied(), expected in copied())
        rule.onNodeWithText(t.close).performClick()
        rule.waitFor(t.signIn)
        assertEquals(null, app.container.crashReport.read())
    }

    /** With the real key store, the real Convex library and a small web app of its own. */
    @Test
    fun signsInStaysSignedInAndLeavesNothingBehind() {
        val web = FakeWebApp()
        try {
            open(web.url, web.url)
            rule.onNodeWithContentDescription(t.email).performTextInput("burak@example.com")
            rule.onNodeWithContentDescription(t.password).performTextInput("wrong")
            rule.onNodeWithText(t.signIn).performClick()
            rule.waitFor(t.signInWrong)
            rule.onNodeWithContentDescription(t.password).performTextReplacement(FakeWebApp.PASSWORD)
            rule.onNodeWithText(t.signIn).performClick()
            rule.waitFor(t.reading)
            // The native library knocks at Convex's door, so all of it works on this Android.
            rule.waitUntil(30_000) { web.convexWasCalled }
            val secrets = listOf(FakeWebApp.PASSWORD, FakeWebApp.SESSION, FakeWebApp.TOKEN)
            val leaks =
                app.dataDir
                    .walk()
                    .filter { it.isFile }
                    .filter { file -> secrets.any { it in file.readText() } }
            assertEquals(emptyList<File>(), leaks.toList())

            // Opened again while the web app doesn't answer: still the conversation.
            activity?.close()
            web.mode = FakeWebApp.Mode.Broken
            app.container.recorder.file
                .writeText("voice")
            open(web.url, web.url)
            rule.waitFor(t.reading)

            // The password is a new one.
            web.mode = FakeWebApp.Mode.SignedOut
            rule.waitFor(t.signInTitle)
            assertFalse(
                app.container.recorder.file
                    .exists(),
            )
            assertFalse(File(app.noBackupFilesDir, "session").exists())
        } finally {
            web.close()
        }
    }

    /** With a real database on this Android, and a conversation of fakes. */
    @Test
    fun scrollsThrough500MessagesKeepsThemAndForgetsThemOnSigningOut() {
        val chat = FakeChat(500)
        runBlocking { app.container.sessions.signIn(Person.Burak, "session") }
        openChat(chat)
        rule.waitFor("Mesaj 500")
        rule.waitUntil(30_000) { "id500" in chat.read }

        val frames = Frames(checkNotNull(activity))
        var swipes = 0
        // Up to the first one, 30 more each time the top comes near.
        while (!rule.has("Mesaj 1") && swipes < 600) {
            rule.onNode(hasScrollToIndexAction()).performTouchInput { swipeDown(durationMillis = 100) }
            swipes++
        }
        frames.report("500 messages, $swipes swipes")
        rule.onNodeWithText("Mesaj 1").assertExists()
        // The days are named by this Android's own calendar.
        rule.onNode(hasScrollToIndexAction()).performTouchInput { swipeDown() }
        // With the year from 2027 on.
        val day = hasText("Pazartesi, 21 Aralık", substring = true)
        rule.waitUntil(30_000) { rule.onAllNodes(day).fetchSemanticsNodes().isNotEmpty() }

        // Back down, then the menu of the newest one.
        rule.onNodeWithContentDescription(t.toEnd).performClick()
        rule.waitFor("Mesaj 500")
        rule.onNodeWithText("Mesaj 500", substring = true).performClick()
        rule.onNodeWithText(t.good).performClick()
        rule.waitUntil(30_000) { chat.rated == "id500" to "good" }
        rule.onNodeWithText("Mesaj 499").performClick()
        rule.onNodeWithText(t.copyBoth).performClick()
        rule.waitFor(t.copied)
        assertEquals("${FakeChat.SECRET} 499\n\nMesaj 499", copied())

        // Written, translated and sent, with this Android's keyboard.
        rule.onNodeWithText(t.write).performClick()
        rule.onNodeWithContentDescription(t.write).performTextInput("${FakeChat.SECRET} yazdım")
        rule.onNodeWithText(t.translate).performClick()
        rule.waitFor(t.willRead)
        rule.onNodeWithText(t.send).performClick()
        rule.waitUntil(30_000) { chat.sent.value.size == 1 }
        assertEquals(
            "Übersetzt: ${FakeChat.SECRET} yazdım",
            chat.sent.value
                .single()
                .translated,
        )
        // Something unfinished stays behind, for signing out to remove.
        rule.waitFor(t.write)
        rule.onNodeWithText(t.write).performClick()
        rule.onNodeWithContentDescription(t.write).performTextInput("${FakeChat.SECRET} yarım")

        // Opened again with no connection: still there, with a notice.
        activity?.close()
        openChat(FakeChat(500, answering = false))
        rule.waitFor(t.offline)
        rule.waitFor("${FakeChat.SECRET} yarım")

        runBlocking { app.container.sessions.signOut() }
        rule.waitFor(t.signInTitle)
        val leaks =
            app.dataDir
                .walk()
                .filter { it.isFile }
                .filter { FakeChat.SECRET in it.readText() }
        assertEquals(emptyList<File>(), leaks.toList())
    }

    /** Files of the right size with nothing useful in them. The engine has to refuse them without a crash. */
    private fun damageTheModel() {
        val folder = File(app.noBackupFilesDir, "asr/$ASR_VERSION").apply { mkdirs() }
        val sizes = mapOf("tr-az.tzf" to 37_020_527L, "silero_vad.onnx" to 2_204_103L, "tinypar.tpar" to 809_036L)
        for ((name, size) in sizes) RandomAccessFile(File(folder, name), "rw").use { it.setLength(size) }
        assertTrue(AppContainer(app, webUrl).models.state.value is ModelState.Ready)
    }

    private fun open(
        url: String,
        convexUrl: String = "",
    ) {
        app.container = AppContainer(app, url, convexUrl)
        app.container.start()
        activity = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun openChat(chat: FakeChat) {
        app.container = AppContainer(app, webUrl, "", chat)
        app.container.start()
        activity = ActivityScenario.launch(MainActivity::class.java)
    }

    /** A long press on the logo. */
    private fun openSpeedPage() {
        val logo =
            SemanticsMatcher("logo") { it.config.getOrNull(SemanticsActions.OnLongClick)?.label == t.speedTitle }
        rule.onNode(logo).performSemanticsAction(SemanticsActions.OnLongClick)
        rule.waitFor(t.speedStart)
    }

    private fun runSpeedTest() {
        rule.onNodeWithText(t.speedStart).performClick()
        rule.waitUntil(300_000) { rule.has(t.copyResults) || rule.has(t.tryAgain) }
        rule.onNodeWithText(t.copyResults).assertExists()
    }

    /** `UiAutomation.grantRuntimePermission` needs Android 9. Reading to the end waits until the command is done. */
    private fun allowMicrophone() {
        val command = "pm grant ${app.packageName} ${Manifest.permission.RECORD_AUDIO}"
        AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
        assertEquals(PERMISSION_GRANTED, app.checkSelfPermission(Manifest.permission.RECORD_AUDIO))
    }

    private fun copied(): String {
        var text = ""
        instrumentation.runOnMainSync {
            val clip = app.getSystemService(ClipboardManager::class.java).primaryClip
            text = clip?.getItemAt(0)?.text.toString()
        }
        return text
    }

    private companion object {
        /** From the web app's `public/asr/clips/README.md`. */
        const val SENTENCE = "Bazı festivaller küçük çocuklu aileler için özel kamp alanlarına sahiptir."
    }
}

private fun SemanticsNodeInteractionsProvider.has(text: String) =
    onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

private fun ComposeTestRule.waitFor(text: String) = waitUntil(30_000) { has(text) }
