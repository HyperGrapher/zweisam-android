package com.hypergrapher.zweisam

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.chat.ChatPage
import com.hypergrapher.zweisam.chat.ChatViewModel
import com.hypergrapher.zweisam.chat.rememberClick
import com.hypergrapher.zweisam.crash.CrashScreen
import com.hypergrapher.zweisam.dock.DockViewModel
import com.hypergrapher.zweisam.dock.Mode
import com.hypergrapher.zweisam.notify.NotifyAsk
import com.hypergrapher.zweisam.notify.OPEN_CHAT
import com.hypergrapher.zweisam.notify.rememberNotifying
import com.hypergrapher.zweisam.settings.Others
import com.hypergrapher.zweisam.settings.SettingsViewModel
import com.hypergrapher.zweisam.signin.SignInPage
import com.hypergrapher.zweisam.signin.SignInViewModel
import com.hypergrapher.zweisam.speech.VoiceViewModel
import com.hypergrapher.zweisam.store.SignedIn
import com.hypergrapher.zweisam.store.toRow
import com.hypergrapher.zweisam.ui.ZweisamTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.util.Locale

private const val FADE_MS = 220

private enum class Page { Crash, SignIn, Chat }

/** Where somebody who is signed in is. */
internal enum class At { Chat, Settings, Names }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // White symbols in the bars, also when the phone itself is light.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        super.onCreate(savedInstanceState)
        val container = (application as App).container
        setContent { Pages(container) }
    }

    /** A tap on the notification while the app is open somewhere else. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(OPEN_CHAT, false)) (application as App).container.openChat.trySend(Unit)
    }
}

@Composable
private fun Pages(container: AppContainer) {
    val signedIn by container.sessions.signedIn.collectAsStateWithLifecycle()
    var crash by rememberSaveable { mutableStateOf(container.crashReport.read()) }
    val page =
        when {
            crash != null -> Page.Crash
            signedIn == null -> Page.SignIn
            else -> Page.Chat
        }
    // Until somebody is signed in, language and colour follow the phone.
    val phone = LocalConfiguration.current.locales[0]
    val person = signedIn?.person ?: lookFor(phone)
    ZweisamTheme(signedIn?.person?.lang ?: langFor(phone), person) {
        Crossfade(page, animationSpec = tween(FADE_MS)) { shown ->
            when (shown) {
                Page.Crash -> {
                    CrashScreen(
                        report = crash.orEmpty(),
                        onClose = {
                            container.crashReport.delete()
                            crash = null
                        },
                    )
                }

                Page.SignIn -> {
                    SignInPage(
                        viewModel { SignInViewModel(container.web::signIn, container.sessions::signIn) },
                        container.addressMissing,
                    )
                }

                Page.Chat -> {
                    // Signing out keeps this page for the fade, so it may be without anybody.
                    signedIn?.let { now -> Conversation(container, now) }
                }
            }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
private fun Conversation(
    container: AppContainer,
    now: SignedIn,
) {
    // One of each for each signing in: the next one starts empty.
    val key = System.identityHashCode(now)
    val chat =
        viewModel(key = "chat-$key") {
            ChatViewModel(
                container.messages,
                container.chat,
                container.online,
                unsent = container.outbox.unsent.map { rows -> rows.map { it.toRow(now.person) } },
                stuck = container.outbox.stuck,
            )
        }
    val writing =
        viewModel(key = "dock-$key") {
            with(container) { DockViewModel(drafts, outbox, this.chat, online) }
        }
    val voice =
        viewModel(key = "voice-$key") {
            val lang = now.person.lang
            VoiceViewModel(
                container.models(lang),
                container.engine,
                container.recorder,
                container.speechSettings,
                lang,
                container.chat.filterNotNull().flatMapLatest { it.phrases() }.map { phrases ->
                    phrases.map { if (lang == Lang.Turkish) it.tr else it.de }
                },
                signedOut = { container.sessions.signedIn.first { it !== now } },
                heard = writing::heard,
            )
        }
    val settings =
        viewModel(key = "settings-$key") {
            SettingsViewModel(now.person, container.chat, container.online)
        }
    // Only while the app is in front.
    val click = rememberClick()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(chat, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            chat.arrived.collect { author -> if (author != now.person.id) click() }
        }
    }
    // Leaving the app ends a recording and keeps what was said.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { voice.shown(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voice.shown(false) }

    var at by rememberSaveable { mutableStateOf(At.Chat) }
    LaunchedEffect(container) {
        // So that the phone's settings have it before the first message.
        container.notifications.channel(now.person.lang)
        for (tap in container.openChat) at = At.Chat
    }
    // While the conversation is on screen, a new message needs no notification.
    // The full-height editor covers it, so then a notification has to tell.
    val covered = writing.state.mode == Mode.Typing && writing.state.full
    LaunchedEffect(at, lifecycle, covered) {
        if (at != At.Chat || covered) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                container.chatOnScreen = true
                container.notifications.cancel()
                awaitCancellation()
            } finally {
                container.chatOnScreen = false
            }
        }
    }
    val notifying = rememberNotifying(container.push, container.pushStore, container.notifications)
    when (at) {
        At.Chat -> {
            ChatPage(chat, writing, voice, now.person) { at = At.Settings }
            // After the first message, in a calm moment.
            val started =
                chat.state
                    .collectAsStateWithLifecycle()
                    .value
                    ?.messages
                    ?.isNotEmpty() == true
            if (started && notifying.ask) NotifyAsk(notifying.answer)
        }

        At.Settings, At.Names -> {
            val unsent =
                chat.state
                    .collectAsStateWithLifecycle()
                    .value
                    ?.unsent == true
            Others(
                at,
                { at = it },
                settings,
                voice,
                now.person,
                unsent,
                notifying.row,
                notifying.switch,
                container::signOut,
            )
        }
    }
}

/** The same as in the web app: German for German, otherwise Turkish. Turquoise for Turkish, otherwise tulip red. */
private fun langFor(phone: Locale) = if (phone.language == "de") Lang.German else Lang.Turkish

private fun lookFor(phone: Locale) = if (phone.language == "tr") Person.Burak else Person.Susi
