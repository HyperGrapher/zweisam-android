package com.hypergrapher.zweisam.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hypergrapher.zweisam.At
import com.hypergrapher.zweisam.BuildConfig
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.Phrase
import com.hypergrapher.zweisam.chat.Losing
import com.hypergrapher.zweisam.speech.VoiceViewModel
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.Sheet
import com.hypergrapher.zweisam.ui.Toast
import com.hypergrapher.zweisam.ui.WarnNote
import kotlinx.coroutines.delay

private const val SAID_MS = 3000L
private const val UNDO_MS = 6000L

/** The sheet for one word. [phrase] is null for a new one. */
private class Open(
    val phrase: Phrase?,
)

/** The pages over the conversation: settings, names and, once one is chosen, the photo. */
@Composable
internal fun Others(
    at: At,
    go: (At) -> Unit,
    viewModel: SettingsViewModel,
    voice: VoiceViewModel,
    me: Person,
    /** Messages that signing out would lose. */
    unsent: Boolean,
    notify: Notify?,
    onNotify: (Boolean) -> Unit,
    onSignOut: () -> Unit,
) {
    val t = LocalCopy.current
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val speed by voice.speed.collectAsStateWithLifecycle()
    val picture by viewModel.picture.collectAsStateWithLifecycle()
    val uploading by viewModel.uploading.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    var said by remember { mutableStateOf<Said?>(null) }
    var deleted by remember { mutableStateOf<Phrase?>(null) }
    var open by remember { mutableStateOf<Open?>(null) }
    var asking by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        viewModel.refreshUsage()
        viewModel.said.collect { said = it }
    }
    LaunchedEffect(said) {
        if (said != null) {
            delay(SAID_MS)
            said = null
        }
    }
    LaunchedEffect(deleted) {
        if (deleted != null) {
            delay(UNDO_MS)
            deleted = null
        }
    }
    val choose =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) viewModel.open(context.contentResolver, uri)
        }
    val back = {
        when {
            picture != null -> viewModel.closePhoto()
            at == At.Names -> go(At.Settings)
            else -> go(At.Chat)
        }
    }
    BackHandler(onBack = back)
    Box(Modifier.fillMaxSize()) {
        val chosen = picture
        when {
            chosen != null -> {
                PhotoPage(chosen, uploading, viewModel::upload, back)
            }

            at == At.Names -> {
                NamesPage(state.phrases, back) { open = Open(it) }
            }

            else -> {
                SettingsPage(
                    state,
                    me,
                    speed,
                    BuildConfig.VERSION_NAME,
                    SettingsEvents(
                        back = back,
                        choosePhoto = { choose.launch("image/*") },
                        removePhoto = viewModel::removePhoto,
                        choose = viewModel::choose,
                        names = { go(At.Names) },
                        testSpeed = voice::testSpeed,
                        signOut = { if (unsent) asking = true else onSignOut() },
                        clearChats = { clearing = true },
                        notify = onNotify,
                        phoneSettings = {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        },
                    ),
                    notify,
                )
            }
        }
        val below = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)
        said?.let {
            val text =
                when (it) {
                    Said.NotSaved -> t.notSaved
                    Said.PhotoFailed -> t.photoFailed
                    Said.Cleared -> t.chatsCleared
                    Said.NotCleared -> t.chatsNotCleared
                }
            Box(below) { Toast(text) }
        } ?: deleted?.let { old ->
            Box(below) {
                Deleted {
                    viewModel.save(null, old.tr, old.de, old.note.orEmpty())
                    deleted = null
                }
            }
        }
    }
    open?.let { sheet ->
        Sheet(t.names, { open = null }) {
            WordForm(
                sheet.phrase,
                onSave = { tr, de, note ->
                    viewModel.save(sheet.phrase?._id, tr, de, note) { if (open === sheet) open = null }
                },
                onDelete = {
                    sheet.phrase?.let {
                        viewModel.delete(it) {
                            deleted = it
                            if (open === sheet) open = null
                        }
                    }
                },
                busy = saving,
                onCancel = { open = null },
            )
        }
    }
    if (asking) Sheet(t.signOut, { asking = false }) { Losing(onSignOut, { asking = false }) }
    if (clearing) {
        Sheet(t.clearChats, { clearing = false }) {
            WarnNote(t.clearWarning)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                OutlineButton(t.cancel, { clearing = false }, Modifier.weight(1f))
                PrimaryButton(
                    t.delete,
                    {
                        clearing = false
                        viewModel.clearChats()
                    },
                    Modifier.weight(1f),
                )
            }
        }
    }
}
