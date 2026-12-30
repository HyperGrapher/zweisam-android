package com.hypergrapher.zweisam

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.chat.ChatPage
import com.hypergrapher.zweisam.chat.ChatViewModel
import com.hypergrapher.zweisam.crash.CrashScreen
import com.hypergrapher.zweisam.dock.DockViewModel
import com.hypergrapher.zweisam.signin.SignInPage
import com.hypergrapher.zweisam.signin.SignInViewModel
import com.hypergrapher.zweisam.speech.SpeedPage
import com.hypergrapher.zweisam.speech.SpeedViewModel
import com.hypergrapher.zweisam.store.toRow
import com.hypergrapher.zweisam.ui.ZweisamTheme
import kotlinx.coroutines.flow.map
import java.util.Locale

private const val FADE_MS = 220

private enum class Page { Crash, Speed, SignIn, Chat }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // White symbols in the bars, also when the phone itself is light.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        super.onCreate(savedInstanceState)
        val container = (application as App).container
        setContent { Pages(container) }
    }
}

@Composable
private fun Pages(container: AppContainer) {
    val signedIn by container.sessions.signedIn.collectAsStateWithLifecycle()
    var crash by rememberSaveable { mutableStateOf(container.crashReport.read()) }
    var speed by rememberSaveable { mutableStateOf(false) }
    val page =
        when {
            crash != null -> Page.Crash
            speed -> Page.Speed
            signedIn == null -> Page.SignIn
            else -> Page.Chat
        }
    // Until somebody is signed in, language and colour follow the phone.
    val phone = LocalConfiguration.current.locales[0]
    val person = signedIn?.person ?: lookFor(phone)
    ZweisamTheme(signedIn?.person?.lang ?: langFor(phone), person) {
        // The speed page is Burak's, only until A4.
        val openSpeed = { speed = true }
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

                Page.Speed -> {
                    BackHandler { speed = false }
                    SpeedPage(
                        viewModel {
                            with(container) {
                                SpeedViewModel(if (webUrl.isEmpty()) null else models, engine, recorder)
                            }
                        },
                        onBack = { speed = false },
                    )
                }

                Page.SignIn -> {
                    SignInPage(
                        viewModel { SignInViewModel(container.web::signIn, container.sessions::signIn) },
                        container.addressMissing,
                        openSpeed,
                    )
                }

                Page.Chat -> {
                    // Signing out keeps this page for the fade, so it may be without anybody.
                    signedIn?.let { now ->
                        // One for each signing in: the next one starts empty.
                        val chat =
                            viewModel(key = "chat-${System.identityHashCode(now)}") {
                                ChatViewModel(
                                    container.messages,
                                    container.chat,
                                    container.online,
                                    unsent =
                                        container.outbox.unsent.map { rows -> rows.map { it.toRow(now.person) } },
                                    stuck = container.outbox.stuck,
                                )
                            }
                        val writing =
                            viewModel(key = "dock-${System.identityHashCode(now)}") {
                                with(container) { DockViewModel(drafts, outbox, this.chat, online) }
                            }
                        ChatPage(chat, writing, now.person, container::signOut, openSpeed)
                    }
                }
            }
        }
    }
}

/** The same as in the web app: German for German, otherwise Turkish. Turquoise for Turkish, otherwise tulip red. */
private fun langFor(phone: Locale) = if (phone.language == "de") Lang.German else Lang.Turkish

private fun lookFor(phone: Locale) = if (phone.language == "tr") Person.Burak else Person.Susi
