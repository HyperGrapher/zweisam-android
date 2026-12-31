package com.hypergrapher.zweisam

import android.Manifest
import android.app.NotificationManager
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Debug
import android.os.ParcelFileDescriptor.AutoCloseInputStream
import android.util.Log
import android.view.ViewGroup
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.swipeDown
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.hypergrapher.zweisam.asr.ASR_VERSION
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.asr.MAX_RECORDING_SECONDS
import com.hypergrapher.zweisam.asr.ModelState
import com.hypergrapher.zweisam.asr.SAMPLE_RATE
import com.hypergrapher.zweisam.notify.Notifications
import com.hypergrapher.zweisam.settings.Crop
import com.hypergrapher.zweisam.settings.readPicture
import com.hypergrapher.zweisam.settings.toJpeg
import com.hypergrapher.zweisam.speech.OrbView
import com.hypergrapher.zweisam.text.copyFor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.unifiedpush.android.connector.UnifiedPush
import org.unifiedpush.android.connector.keys.DefaultKeyManager
import java.io.File
import java.io.FileNotFoundException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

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
    fun replacesADamagedModelAndListens() {
        damageTheModel()
        speaking(webUrl)
        // The engine refused the files while the page opened, so they are gone.
        rule.waitUntil(60_000) { models().state.value == ModelState.Missing }
        allowMicrophone()
        rule.onNodeWithContentDescription(t.speak).performClick()
        rule.waitUntil(300_000) { rule.has(t.modelReady) }
        rule.onNodeWithText(t.speak).performClick()

        // The emulator has no voice. What counts is that recording works and comes to an end.
        rule.waitUntil(60_000) { rule.has("0:03") }
        rule.onNodeWithText(t.done).performClick()
        rule.waitUntil(120_000) { rule.has(t.nothingHeard) || rule.has(t.checkText) }
        assertFalse(
            "the recording is deleted",
            app.container.recorder.file
                .exists(),
        )
    }

    /** As after the app was closed while it listened. The real model writes down the Turkish clip. */
    @Test
    fun writesDownARecordingThatWasFound() {
        keepRecording(seconds = 0)
        speaking(webUrl)
        rule.waitFor(t.recordingKept)
        rule.onNodeWithText(t.writeDown).performClick()
        rule.waitUntil(
            300_000,
        ) { rule.onAllNodes(hasText(SENTENCE, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertFalse(
            app.container.recorder.file
                .exists(),
        )
    }

    /** The longest recording there is, written down in the memory the S7 Edge can spare. */
    @Test
    fun writesDownFiveMinutesInLittleMemory() {
        keepRecording(seconds = MAX_RECORDING_SECONDS)
        speaking(webUrl)
        rule.waitFor(t.recordingKept)
        rule.onNodeWithText(t.writeDown).performClick()
        val memory = Debug.MemoryInfo()
        var most = 0
        rule.waitUntil(1_200_000) {
            Debug.getMemoryInfo(memory)
            most = maxOf(most, memory.totalPss / 1024)
            Thread.sleep(500)
            !app.container.recorder.file
                .exists()
        }
        Log.i("zweisam-frames", "5 minutes written down, at most $most MB")
        assertTrue("$most MB", most < MOST_MB)
    }

    /** What the push library and the status bar need from Android 8. */
    @Test
    fun hasItsPushServiceMakesKeysTheServerTakesAndShowsTheNotification() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val push = Intent("org.unifiedpush.android.connector.PUSH_EVENT").setPackage(context.packageName)
        assertEquals(1, context.packageManager.queryIntentServices(push, 0).size)

        // The library makes keys when it signs up. This signs up with a made-up server key.
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            UnifiedPush.saveDistributor(context, context.packageName)
            UnifiedPush.register(context, "test", vapid = "B" + "A".repeat(86))
            val set = DefaultKeyManager(context).getPublicKeySet("test")!!
            // The patterns of `convex/push.ts`.
            assertTrue(Regex("^[\\w-]{87}=?$").matches(set.pubKey))
            assertTrue(Regex("^[\\w-]{22}(==)?$").matches(set.auth))
            UnifiedPush.unregister(context, "test")
        }

        val notifications = Notifications(context)
        notifications.show(Lang.Turkish, "Yeni mesaj", 2)
        val manager = context.getSystemService(NotificationManager::class.java)
        rule.waitUntil(10_000) { manager.activeNotifications.size == 1 }
        notifications.cancel()
    }

    /** A photo of 12 megapixels, held in each of the four ways, and then a word for the list. */
    @Test
    fun turnsBigPhotosTheRightWayUpAndAddsAName() {
        val file = File(app.cacheDir, "photo.jpg")
        val photo = createBitmap(4032, 3024).apply { eraseColor(Color.GRAY) }
        file.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        photo.recycle()
        val held =
            listOf(
                ExifInterface.ORIENTATION_NORMAL,
                ExifInterface.ORIENTATION_ROTATE_90,
                ExifInterface.ORIENTATION_ROTATE_180,
                ExifInterface.ORIENTATION_ROTATE_270,
            )
        for (orientation in held) {
            ExifInterface(file).run {
                setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                setLatLong(38.0, 35.0)
                saveAttributes()
            }
            val picture = readPicture(app.contentResolver, Uri.fromFile(file))
            val tall = orientation == held[1] || orientation == held[3]
            assertEquals(if (tall) 960 to 1280 else 1280 to 960, picture.width to picture.height)
            val jpeg = toJpeg(picture, Crop(0.5f, 0.5f, 1f))
            assertEquals("the place is left out", null, ExifInterface(jpeg.inputStream()).latLong)
        }

        val chat = FakeChat(3)
        runBlocking { app.container.sessions.signIn(Person.Burak, "session") }
        openChat(chat)
        rule.onNodeWithContentDescription(t.settings).performClick()
        rule.onNodeWithText(t.names).performScrollTo().performClick()
        rule.waitFor(t.noNames)
        rule.onNodeWithText(t.add).performClick()
        rule.onNodeWithContentDescription(t.turkish).performTextInput("aşkım")
        rule.onNodeWithContentDescription(t.german).performTextInput("mein Schatz")
        // With the keyboard up, the button has to be within reach. The keyboard takes a moment to come up, which the
        // test's clock doesn't see, so it is looked for until it is there.
        rule.waitUntil(30_000) {
            runCatching {
                rule.onNodeWithText(t.save).performScrollTo().assertIsDisplayed()
            }.isSuccess
        }
        rule
            .onNodeWithText(t.save)
            .assertIsEnabled()
            // Not by a touch at a place: the sheet may still be moving with the keyboard.
            .performSemanticsAction(SemanticsActions.OnClick)
        try {
            rule.waitUntil(30_000) { chat.words.value.isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            // What is on the screen says why.
            throw AssertionError(rule.onAllNodes(isRoot()).printToString(), e)
        }
        assertEquals(
            "aşkım",
            chat.words.value
                .single()
                .tr,
        )
    }

    @Test
    fun drawsTheVoiceWithOpenGl() {
        open(webUrl)
        val drawn = CountDownLatch(1)
        var orb: OrbView? = null
        checkNotNull(activity).onActivity { screen ->
            orb =
                OrbView(screen).apply {
                    own = floatArrayOf(0.4f, 0.8f, 0.8f)
                    other = floatArrayOf(1f, 0.6f, 0.5f)
                    level = 0.7f
                    onDrawing = { drawn.countDown() }
                }
            screen.addContentView(orb, ViewGroup.LayoutParams(600, 300))
        }
        assertTrue("no picture", drawn.await(30, TimeUnit.SECONDS))
        instrumentation.runOnMainSync {
            val picture = checkNotNull(orb?.bitmap)
            assertTrue("an empty picture", Color.alpha(picture.getPixel(picture.width / 2, picture.height / 2)) > 200)
        }
    }

    @Test
    fun offersAnotherTryWithoutAConnection() {
        File(app.noBackupFilesDir, "asr/$ASR_VERSION").deleteRecursively()
        speaking("http://10.0.2.2:9")
        allowMicrophone()
        rule.onNodeWithContentDescription(t.speak).performClick()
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
            assertEquals(emptyList<File>(), filesWith(secrets))

            // Opened again while the web app doesn't answer: still the conversation.
            activity?.close()
            web.mode = FakeWebApp.Mode.Broken
            app.container.recorder.file
                .writeBytes(ByteArray(64_000))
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
        assertEquals(emptyList<File>(), filesWith(listOf(FakeChat.SECRET)))
    }

    /**
     * The app's files that hold one of [secrets]. The app goes on saving meanwhile, so a file can be gone by the time
     * it is read, and then all of them are looked through again.
     */
    private fun filesWith(secrets: List<String>): List<File> {
        repeat(SCANS - 1) {
            try {
                return scan(secrets)
            } catch (_: FileNotFoundException) {
                Thread.sleep(200)
            }
        }
        return scan(secrets)
    }

    private fun scan(secrets: List<String>) =
        app.dataDir
            .walk()
            .filter { it.isFile }
            .filter { file -> secrets.any { it in file.readText() } }
            .toList()

    /** Files of the right size with nothing useful in them. The engine has to refuse them without a crash. */
    private fun damageTheModel() {
        val folder = File(app.noBackupFilesDir, "asr/$ASR_VERSION").apply { mkdirs() }
        val sizes = mapOf("tr-az.tzf" to 37_020_527L, "silero_vad.onnx" to 2_204_103L, "tinypar.tpar" to 809_036L)
        for ((name, size) in sizes) RandomAccessFile(File(folder, name), "rw").use { it.setLength(size) }
        assertTrue(AppContainer(app, webUrl).models(Lang.Turkish)?.state?.value is ModelState.Ready)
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

    /** The conversation, signed in, with the web app at [url] for the speech model. */
    private fun speaking(url: String) {
        runBlocking { app.container.sessions.signIn(Person.Burak, "session") }
        app.container = AppContainer(app, url, "", FakeChat(3))
        app.container.start()
        activity = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun models() = checkNotNull(app.container.models(Lang.Turkish))

    /** The clip as a kept recording, once or again and again until it is [seconds] long. */
    private fun keepRecording(seconds: Int) {
        val clip = runBlocking { checkNotNull(AppContainer(app, webUrl).models(Lang.Turkish)).clip() }
        val once = ByteBuffer.allocate(clip.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        clip.forEach { once.putShort((it * 32_767).toInt().toShort()) }
        // Piece by piece, so that the test's own copy doesn't count as the app's memory.
        var left = maxOf(once.capacity(), seconds * SAMPLE_RATE * 2)
        app.container.recorder.file.outputStream().use { file ->
            while (left > 0) {
                file.write(once.array(), 0, minOf(left, once.capacity()))
                left -= once.capacity()
            }
        }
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
        const val MOST_MB = 300
        const val SCANS = 5

        /** From the web app's `public/asr/clips/README.md`. */
        const val SENTENCE = "Bazı festivaller küçük çocuklu aileler için özel kamp alanlarına sahiptir."
    }
}

private fun SemanticsNodeInteractionsProvider.has(text: String) =
    onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

private fun ComposeTestRule.waitFor(text: String) = waitUntil(30_000) { has(text) }
