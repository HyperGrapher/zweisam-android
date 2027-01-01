package com.hypergrapher.zweisam.chat

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.Progress
import com.hypergrapher.zweisam.dock.Discarded
import com.hypergrapher.zweisam.dock.Dock
import com.hypergrapher.zweisam.dock.DockEvents
import com.hypergrapher.zweisam.dock.DockState
import com.hypergrapher.zweisam.dock.DockViewModel
import com.hypergrapher.zweisam.dock.Editor
import com.hypergrapher.zweisam.dock.Mode
import com.hypergrapher.zweisam.dock.Selection
import com.hypergrapher.zweisam.speech.SpeechEvents
import com.hypergrapher.zweisam.speech.SpeechState
import com.hypergrapher.zweisam.speech.VoiceViewModel
import com.hypergrapher.zweisam.store.Draft
import com.hypergrapher.zweisam.ui.Avatar
import com.hypergrapher.zweisam.ui.Header
import com.hypergrapher.zweisam.ui.IconButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.Logo
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.Toast
import com.hypergrapher.zweisam.ui.Wallpaper
import com.hypergrapher.zweisam.ui.WarnNote
import com.hypergrapher.zweisam.ui.Zweisam
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.merge
import java.time.LocalDate

@Composable
fun ChatPage(
    viewModel: ChatViewModel,
    writing: DockViewModel,
    voice: VoiceViewModel,
    me: Person,
    onSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val speech by voice.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
            val activity = context.findActivity()
            if (allowed) {
                // Where the text goes was noted before the system asked.
                voice.talk(voice.target)
            } else if (activity?.shouldShowRequestPermissionRationale(MICROPHONE) == false) {
                // Refused for good: the system won't ask again.
                voice.microphoneBlocked()
            }
        }
    val talk = { at: Selection? ->
        voice.target = at
        if (context.checkSelfPermission(MICROPHONE) == PackageManager.PERMISSION_GRANTED) {
            voice.talk(at)
        } else {
            ask.launch(MICROPHONE)
        }
    }
    DisposableEffect(voice) { onDispose { voice.leave() } }
    KeepScreenOn(speech.busy)
    BackHandler(enabled = writing.state.mode != Mode.Idle) { writing.back() }
    // Later, so it goes first. What is being said is never thrown away by a button of the phone.
    BackHandler(enabled = speech != SpeechState.Off) { voice.close() }
    var discarded by remember { mutableStateOf<Draft?>(null) }
    LaunchedEffect(discarded) {
        if (discarded != null) {
            delay(UNDO_MS)
            discarded = null
        }
    }
    var notSaved by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel, writing) {
        merge(viewModel.notSaved, writing.notSaved).collectLatest {
            notSaved = true
            delay(UNDO_MS)
            notSaved = false
        }
    }
    val events =
        remember(writing) {
            DockEvents(
                open = writing::open,
                full = writing::full,
                discard = { discarded = writing.discard() },
                translate = writing::translate,
                choose = writing::choose,
                again = writing::again,
                differently = writing::differently,
                compare = writing::compare,
                checkBack = writing::checkBack,
                write = writing::write,
                send = writing::send,
                sendAsIs = writing::sendAsIs,
                talk = talk,
            )
        }
    val speechEvents =
        remember(voice, writing) {
            SpeechEvents(
                finish = voice::finishTalking,
                cancel = voice::cancel,
                talk = { talk(voice.target) },
                download = voice::download,
                keepWriting = {
                    voice.close()
                    writing.open()
                },
                openSettings = { context.openAppSettings() },
                writeRecovered = voice::writeRecovered,
                dropRecovered = voice::dropRecovered,
            )
        }
    ChatScreen(
        state,
        me,
        today(),
        viewModel.opened,
        onSettings = onSettings,
        viewModel::loadOlder,
        viewModel::read,
        viewModel::rate,
        dock =
            DockUi(
                writing.state,
                writing.field,
                writing.progress,
                writing.focus,
                events,
                undo =
                    discarded?.let { old ->
                        {
                            writing.restore(old)
                            discarded = null
                        }
                    },
                speech = speech,
                speechEvents = speechEvents,
                notSaved = notSaved,
            ),
    )
}

/** What the sheet says before signing out with messages still waiting. */
@Composable
fun Losing(
    onSignOut: () -> Unit,
    onCancel: () -> Unit,
) {
    val t = LocalCopy.current
    WarnNote(t.unsentLost)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        OutlineButton(t.cancel, onCancel, Modifier.weight(1f))
        PrimaryButton(t.signOut, onSignOut, Modifier.weight(1f))
    }
}

/** What the dock shows and can do. */
class DockUi(
    val state: DockState,
    val field: TextFieldState,
    val progress: Progress? = null,
    val focus: Int = 0,
    val events: DockEvents = DockEvents(),
    /** Brings a deleted text back. Null once it is gone for good. */
    val undo: (() -> Unit)? = null,
    val speech: SpeechState = SpeechState.Off,
    val speechEvents: SpeechEvents = SpeechEvents(),
    /** Something didn't get through. */
    val notSaved: Boolean = false,
)

private const val MICROPHONE = Manifest.permission.RECORD_AUDIO

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

private fun Context.openAppSettings() =
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

private const val UNDO_MS = 6000L

/** The most of the height the dock takes. The rest stays for the conversation. */
private const val DOCK_SHARE = 0.86f

/** The conversation, with the dock below it, or the editor over it. */
@Composable
fun ChatScreen(
    state: ChatState?,
    me: Person,
    today: LocalDate,
    opened: MutableSet<String>,
    onSettings: () -> Unit = {},
    onLoadOlder: () -> Unit = {},
    onRead: (ids: List<String>) -> Unit = {},
    onRate: (id: String, rating: String) -> Unit = { _, _ -> },
    waiting: Set<String> = state?.waiting.orEmpty(),
    dock: DockUi? = null,
) = Wallpaper {
    val t = LocalCopy.current
    val editing =
        dock != null && dock.speech == SpeechState.Off && dock.state.mode == Mode.Typing && dock.state.full
    // Under the editor nothing is seen, so nothing counts as read, and TalkBack doesn't find it.
    val under = if (editing) Modifier.clearAndSetSemantics {} else Modifier
    Column(Modifier.fillMaxSize().then(under)) {
        Header(
            t.partner,
            // The one you are talking to.
            start = {
                val partner = Person.entries.first { it != me }
                Box(
                    Modifier
                        .padding(start = 8.dp)
                        .size(48.dp)
                        .border(2.dp, Zweisam.colors.partner.color, CircleShape),
                    Alignment.Center,
                ) { Avatar(partner, 40.dp, state?.pictures?.get(partner)) }
            },
            subtitle = t.reading,
            end = {
                IconButton(
                    Icons.Settings,
                    t.settings,
                    onSettings,
                    Modifier.background(Zweisam.colors.muted, CircleShape),
                )
            },
        )
        // With a dock, the space behind the phone's bar is the dock's. The keyboard is not.
        val bottom =
            if (dock == null) WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom) else WindowInsets.ime
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .windowInsetsPadding(bottom),
        ) {
            val height = maxHeight
            Column(Modifier.fillMaxSize()) {
                if (state?.offline == true) {
                    Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp)) { WarnNote(t.offline) }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        state == null -> {}

                        state.loading -> {
                            Loading()
                        }

                        state.messages.isEmpty() -> {
                            Empty()
                        }

                        else -> {
                            val read = if (editing) NOTHING_READ else onRead
                            MessageList(state, me, today, opened, onLoadOlder, read, onRate, waiting)
                        }
                    }
                    if (dock?.notSaved == true) {
                        Box(Modifier.align(Alignment.TopCenter).padding(top = 10.dp)) { Toast(t.notSaved) }
                    }
                    dock?.undo?.let {
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)) { Discarded(it) }
                    }
                }
                if (dock != null && !editing) {
                    Dock(
                        dock.state,
                        dock.field,
                        dock.progress,
                        dock.focus,
                        me,
                        dock.events,
                        Modifier.heightIn(max = height * DOCK_SHARE),
                        dock.speech,
                        dock.speechEvents,
                    )
                }
            }
        }
    }
    if (dock != null && editing) {
        // It takes the touches, so none reach the conversation below.
        Editor(dock.state, dock.field, dock.focus, me, dock.events, Modifier.pointerInput(Unit) {})
    }
}

private val NOTHING_READ: (List<String>) -> Unit = {}

@Composable
private fun Loading() {
    val t = LocalCopy.current
    val pulse by rememberInfiniteTransition()
        .animateFloat(1f, 0.55f, infiniteRepeatable(tween(900), RepeatMode.Reverse))
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = pulse }
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 16.dp)
            .semantics { contentDescription = t.loading },
        Arrangement.spacedBy(10.dp, Alignment.Bottom),
    ) {
        Placeholder(0.68f, 62, Alignment.Start)
        Placeholder(0.58f, 62, Alignment.End)
        Placeholder(0.68f, 84, Alignment.Start)
        Placeholder(0.58f, 62, Alignment.End)
    }
}

@Composable
private fun Placeholder(
    width: Float,
    height: Int,
    side: Alignment.Horizontal,
) = Column(Modifier.fillMaxWidth(), horizontalAlignment = side) {
    Box(
        Modifier
            .fillMaxWidth(width)
            .height(height.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Zweisam.colors.muted),
    )
}

private val emptyShape = RoundedCornerShape(28.dp)

@Composable
private fun Empty() {
    val t = LocalCopy.current
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(
            Modifier
                .rising()
                .widthIn(max = 300.dp)
                .shadow(8.dp, emptyShape)
                .background(Zweisam.colors.card)
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .semantics(mergeDescendants = true) {},
            Arrangement.spacedBy(8.dp),
            Alignment.CenterHorizontally,
        ) {
            Logo(56.dp)
            Text(t.emptyTitle, style = Zweisam.type.title, textAlign = TextAlign.Center)
            Text(t.emptyText, color = Zweisam.colors.mutedForeground, textAlign = TextAlign.Center)
        }
    }
}

/** Fades in from a little below, once. */
@Composable
private fun Modifier.rising(): Modifier {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(500)) }
    return graphicsLayer {
        alpha = shown.value
        translationY = (1 - shown.value) * 12.dp.toPx()
    }
}
