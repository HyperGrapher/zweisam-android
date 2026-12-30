package com.hypergrapher.zweisam

import android.content.Context
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.asr.ModelStore
import com.hypergrapher.zweisam.asr.PhoneMicrophone
import com.hypergrapher.zweisam.asr.Recorder
import com.hypergrapher.zweisam.asr.SpeechEngine
import com.hypergrapher.zweisam.backend.Backend
import com.hypergrapher.zweisam.backend.WebApi
import com.hypergrapher.zweisam.backend.ZweisamAuth
import com.hypergrapher.zweisam.backend.inFront
import com.hypergrapher.zweisam.backend.online
import com.hypergrapher.zweisam.crash.CrashReport
import com.hypergrapher.zweisam.store.KeystoreSeal
import com.hypergrapher.zweisam.store.SessionStore
import dev.convex.android.ConvexClientWithAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Makes everything that lives as long as the app, once. The only place that does. */
class AppContainer(
    private val context: Context,
    val webUrl: String = BuildConfig.WEB_URL,
    private val convexUrl: String = BuildConfig.CONVEX_URL,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val http = OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).build()

    val addressMissing = webUrl.isEmpty() || convexUrl.isEmpty()
    val crashReport = CrashReport(context)
    val engine = SpeechEngine()
    val recorder = Recorder(PhoneMicrophone(context), context.cacheDir.resolve("recording.pcm"))

    // Lazy: without an address there is nothing to load.
    val models by lazy { ModelStore(context.noBackupFilesDir, webUrl, Lang.Turkish, http, scope) }

    /** Whoever signs out leaves nothing private behind. A2 and A3 add the messages, the draft and the outbox. */
    val sessions = SessionStore(context.noBackupFilesDir, KeystoreSeal()) { recorder.file.delete() }
    val web = WebApi(webUrl, http)

    private val backendState = MutableStateFlow<Backend?>(null)

    /** Null until the native library is there, and without an address. */
    val backend: StateFlow<Backend?> = backendState.asStateFlow()

    /** The connection takes a moment, because of its native library. So not on the main thread. */
    fun start() {
        if (convexUrl.isEmpty()) return
        scope.launch {
            val auth = ZweisamAuth(web, sessions, scope, online(context), inFront())
            val backend = Backend(context, ConvexClientWithAuth(convexUrl, auth, scope), sessions)
            backendState.value = backend
            backend.stayConnected()
        }
    }

    fun signOut() {
        scope.launch { sessions.signOut() }
    }
}
