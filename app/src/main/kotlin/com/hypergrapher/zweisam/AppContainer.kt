package com.hypergrapher.zweisam

import android.content.Context
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.asr.ModelStore
import com.hypergrapher.zweisam.asr.PhoneMicrophone
import com.hypergrapher.zweisam.asr.Recorder
import com.hypergrapher.zweisam.asr.SpeechEngine
import com.hypergrapher.zweisam.crash.CrashReport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Makes everything that lives as long as the app, once. The only place that does. */
class AppContainer(
    context: Context,
    val webUrl: String = BuildConfig.WEB_URL,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val http = OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).build()

    val crashReport = CrashReport(context)
    val engine = SpeechEngine()
    val recorder = Recorder(PhoneMicrophone(context), context.cacheDir.resolve("recording.pcm"))

    // Lazy: without an address there is nothing to load.
    val models by lazy { ModelStore(context.noBackupFilesDir, webUrl, Lang.Turkish, http, scope) }
}
