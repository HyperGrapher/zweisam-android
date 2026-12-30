package com.hypergrapher.zweisam.notify

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hypergrapher.zweisam.settings.Notify
import com.hypergrapher.zweisam.ui.GhostButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.Sheet
import kotlinx.coroutines.launch

/** Only a name, and only asked for where the phone has it, see [Notifications.needsPermission]. */
@SuppressLint("InlinedApi")
private const val PERMISSION = Manifest.permission.POST_NOTIFICATIONS

/** What the settings row and the question need to know and can do. */
class Notifying(
    /** Null while the server has no notifications. */
    val row: Notify?,
    /** Android 13 and later, and not asked yet. */
    val ask: Boolean,
    val switch: (Boolean) -> Unit,
    val answer: (Boolean) -> Unit,
)

@Composable
fun rememberNotifying(
    push: Push,
    store: PushStore,
    notifications: Notifications,
): Notifying {
    val scope = rememberCoroutineScope()
    val possible by push.possible.collectAsStateWithLifecycle()
    val failed by push.failed.collectAsStateWithLifecycle()
    val off by push.off.collectAsStateWithLifecycle(false)
    val asked by store.asked.collectAsStateWithLifecycle(true)
    // The phone's settings can change while the app is away.
    var looked by remember { mutableIntStateOf(0) }
    val look = {
        looked++
        push.lookAgain()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { look() }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { look() }
    val allowed = remember(looked) { notifications.allowed() }
    val needsPermission = remember(looked) { notifications.needsPermission() }
    return Notifying(
        row = if (possible) Notify(!off && allowed, !off && !allowed, failed && !off) else null,
        ask = possible && needsPermission && !asked && !off,
        switch = { on ->
            scope.launch { push.switch(on) }
            if (on && needsPermission) permission.launch(PERMISSION)
        },
        answer = { yes ->
            scope.launch { store.asked() }
            if (yes) permission.launch(PERMISSION)
        },
    )
}

/** The question of Android 13, `a6/notify-ask`. */
@Composable
fun NotifyAsk(answer: (Boolean) -> Unit) {
    val t = LocalCopy.current
    Sheet(t.notifyTitle, { answer(false) }) { NotifyQuestion(answer) }
}

@Composable
fun NotifyQuestion(answer: (Boolean) -> Unit) {
    val t = LocalCopy.current
    Text(t.notifyText)
    PrimaryButton(t.notifyOn, { answer(true) }, Modifier.fillMaxWidth(), Icons.Bell)
    GhostButton(t.notNow, { answer(false) }, Modifier.fillMaxWidth())
}
