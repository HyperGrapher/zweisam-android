package com.hypergrapher.zweisam

import android.content.Context
import android.os.SystemClock
import coil3.SingletonImageLoader
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.asr.ModelStore
import com.hypergrapher.zweisam.asr.PhoneMicrophone
import com.hypergrapher.zweisam.asr.Recorder
import com.hypergrapher.zweisam.asr.SpeechEngine
import com.hypergrapher.zweisam.backend.Backend
import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.backend.WebApi
import com.hypergrapher.zweisam.backend.ZweisamAuth
import com.hypergrapher.zweisam.backend.afterAway
import com.hypergrapher.zweisam.backend.inFront
import com.hypergrapher.zweisam.backend.online
import com.hypergrapher.zweisam.crash.CrashReport
import com.hypergrapher.zweisam.notify.Notifications
import com.hypergrapher.zweisam.notify.Push
import com.hypergrapher.zweisam.notify.PushStore
import com.hypergrapher.zweisam.notify.Registrar
import com.hypergrapher.zweisam.notify.UnifiedPushRegistrar
import com.hypergrapher.zweisam.speech.SpeechSettings
import com.hypergrapher.zweisam.store.Drafts
import com.hypergrapher.zweisam.store.KeystoreSeal
import com.hypergrapher.zweisam.store.MessageDatabase
import com.hypergrapher.zweisam.store.MessageStore
import com.hypergrapher.zweisam.store.Outbox
import com.hypergrapher.zweisam.store.SessionStore
import dev.convex.android.ConvexClientWithAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** Not in the cache, which Android empties when storage is low. The version before kept it there. */
private fun recordingFile(context: Context): File {
    val file = context.noBackupFilesDir.resolve("recording.pcm")
    for (name in listOf(file.name, file.name + ".tried")) {
        val old = context.cacheDir.resolve(name)
        if (old.exists()) old.renameTo(context.noBackupFilesDir.resolve(name))
    }
    return file
}

/** Makes everything that lives as long as the app, once. The only place that does. */
class AppContainer(
    private val context: Context,
    val webUrl: String = BuildConfig.WEB_URL,
    private val convexUrl: String = BuildConfig.CONVEX_URL,
    /** Tests put a conversation of their own here, and then there is no Convex. */
    private val fakeChat: ChatBackend? = null,
    database: MessageDatabase = MessageDatabase.open(context),
    registrar: Registrar = UnifiedPushRegistrar(context),
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val http = OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).build()

    val addressMissing = webUrl.isEmpty() || convexUrl.isEmpty()
    val crashReport = CrashReport(context)
    val engine = SpeechEngine()
    val recorder = Recorder(PhoneMicrophone(context), recordingFile(context))

    private val stores = mutableMapOf<Lang, ModelStore>()

    /** The speech files of one language. Null without an address. */
    @Synchronized
    fun models(lang: Lang): ModelStore? =
        if (webUrl.isEmpty()) {
            null
        } else {
            stores.getOrPut(lang) { ModelStore(context.noBackupFilesDir, webUrl, lang, http, scope) }
        }

    val speechSettings = SpeechSettings.open(context)

    val messages = MessageStore(database)
    val outbox = Outbox(database)
    val drafts = Drafts.open(context)

    /** Whoever signs out leaves nothing private behind. The outbox is in the database, with the messages. */
    val sessions =
        SessionStore(context.noBackupFilesDir, KeystoreSeal()) {
            recorder.file.delete()
            messages.forget()
            runBlocking { drafts.clear() }
            SingletonImageLoader.get(context).run {
                memoryCache?.clear()
                diskCache?.clear()
            }
        }
    val web = WebApi(webUrl, http)

    private val chatState = MutableStateFlow(fakeChat)

    /** Null until the native library is there, and without an address. */
    val chat: StateFlow<ChatBackend?> = chatState.asStateFlow()

    val online = online(context)

    val notifications = Notifications(context)
    val pushStore = PushStore.open(context)
    val push =
        Push(pushStore, registrar, sessions.signedIn, chat, notifications::allowed, notifications::cancel)

    /** Then a new message needs no notification. */
    @Volatile
    var chatOnScreen = false

    /** A tap on the notification. */
    val openChat = Channel<Unit>(Channel.CONFLATED)

    init {
        // Also what was left waiting when the app was closed.
        scope.launch { outbox.deliver(chat) }
        scope.launch { push.run() }
    }

    /** The connection takes a moment, because of its native library. So not on the main thread. */
    fun start() {
        if (convexUrl.isEmpty() || fakeChat != null) return
        scope.launch {
            val front = inFront()
            var now = connect(front)
            afterAway(front, SystemClock::elapsedRealtime) {
                // A connection that still answers is kept, with what is on its way over it.
                if (sessions.signedIn.value == null || now.backend.alive()) return@afterAway
                val old = now
                now = connect(front)
                old.job.cancel()
                old.auth.stop()
                old.backend.close()
            }
        }
    }

    private class Connection(
        val backend: Backend,
        val auth: ZweisamAuth,
        val job: Job,
    )

    private fun connect(front: Flow<Boolean>): Connection {
        val auth = ZweisamAuth(web, sessions, scope, online, front)
        val backend = Backend(context, ConvexClientWithAuth(convexUrl, auth, scope), sessions)
        chatState.value = backend
        return Connection(backend, auth, scope.launch { backend.stayConnected() })
    }

    fun signOut() {
        scope.launch {
            push.leave()
            sessions.signOut()
        }
    }
}
