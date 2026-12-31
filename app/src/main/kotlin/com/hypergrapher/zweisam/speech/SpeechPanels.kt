package com.hypergrapher.zweisam.speech

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.hypergrapher.zweisam.asr.MAX_RECORDING_SECONDS
import com.hypergrapher.zweisam.speech.SpeechState.Problem.What
import com.hypergrapher.zweisam.text.clock
import com.hypergrapher.zweisam.ui.GhostButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.Logo
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.Problem
import com.hypergrapher.zweisam.ui.ProgressBar
import com.hypergrapher.zweisam.ui.Zweisam
import kotlin.math.roundToInt

private const val MEGA = 1_000_000f

/** Shorter recordings are written before a bar would say anything. */
private const val LONG_SECONDS = 30f
private const val COUNTDOWN = 30

/** What the panels can ask for. */
class SpeechEvents(
    val finish: () -> Unit = {},
    val cancel: () -> Unit = {},
    /** Speak, from the download panel or after a problem. */
    val talk: () -> Unit = {},
    val download: () -> Unit = {},
    val keepWriting: () -> Unit = {},
    val openSettings: () -> Unit = {},
    val writeRecovered: () -> Unit = {},
    val dropRecovered: () -> Unit = {},
)

/** Everything between the tap on the microphone and the text, in the dock. */
@Composable
fun ColumnScope.SpeechPanel(
    state: SpeechState,
    events: SpeechEvents,
) {
    when (state) {
        SpeechState.Off -> {}

        is SpeechState.Download -> {
            Download(state, events)
        }

        is SpeechState.Recording -> {
            Listening(state, events)
        }

        is SpeechState.Writing -> {
            Writing(state)
        }

        is SpeechState.Problem -> {
            Problem(state.what, events)
        }

        is SpeechState.Recovered -> {
            Recovered(state, events)
        }
    }
}

@Composable
private fun Title(text: String) =
    Text(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, fontWeight = FontWeight.Bold)

@Composable
private fun muted() = Zweisam.type.small.copy(color = Zweisam.colors.mutedForeground, fontFeatureSettings = "tnum")

@Composable
private fun Download(
    state: SpeechState.Download,
    events: SpeechEvents,
) {
    val t = LocalCopy.current

    fun mega(bytes: Long) = (bytes / MEGA).roundToInt()
    if (state.step == SpeechState.Download.Step.Failed) {
        Problem(t.modelFailed)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
            OutlineButton(t.tryAgain, events.download)
            PrimaryButton(t.keepWriting, events.keepWriting, Modifier.weight(1f))
        }
        return
    }
    val ready = state.step == SpeechState.Download.Step.Ready
    val of = "${mega(state.bytes)} / ${mega(state.totalBytes)} MB"
    Title(if (ready) t.modelReady else t.modelLoading)
    ProgressBar(state.bytes.toFloat() / state.totalBytes, t.modelLoading)
    if (ready) {
        Text(of, Modifier.fillMaxWidth(), textAlign = TextAlign.End, style = muted())
    } else {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(t.modelNote(mega(state.totalBytes)), Modifier.weight(1f), style = muted())
            Text(of, style = muted())
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        GhostButton(t.keepWriting, events.keepWriting)
        if (ready) PrimaryButton(t.speak, events.talk, Modifier.weight(1f), Icons.Mic)
    }
}

@Composable
private fun Listening(
    state: SpeechState.Recording,
    events: SpeechEvents,
) {
    val t = LocalCopy.current
    val center = Modifier.fillMaxWidth()
    val left = MAX_RECORDING_SECONDS - state.seconds
    Text(
        t.listening,
        center.semantics { liveRegion = LiveRegionMode.Polite },
        color = Zweisam.colors.mutedForeground,
        textAlign = TextAlign.Center,
        style = Zweisam.type.label,
    )
    Voice(state.levels)
    Text(
        clock(state.seconds),
        center,
        textAlign = TextAlign.Center,
        style =
            Zweisam.type.body.copy(
                fontSize = 32.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
    )
    if (left <= COUNTDOWN) {
        Text(
            t.secondsLeft(maxOf(0, left)),
            center,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
        )
    }
    Row(center, Arrangement.spacedBy(10.dp)) {
        OutlineButton(t.cancel, events.cancel)
        PrimaryButton(t.done, events.finish, Modifier.weight(1f), Icons.Check)
    }
}

/**
 * The voice as light and liquid. Until the first picture is drawn, and for good where the phone can't or motion is
 * turned off, the plain bars.
 */
@Composable
private fun Voice(levels: List<Float>) {
    val context = LocalContext.current
    val still =
        remember {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } || LocalInspectionMode.current
    var drawing by remember { mutableStateOf(false) }
    val colors = Zweisam.colors
    val partner = if (colors.primary == colors.turquoise) colors.tulip else colors.turquoise

    fun Color.parts() = floatArrayOf(red, green, blue)
    Box(Modifier.fillMaxWidth().height(150.dp).clearAndSetSemantics {}, Alignment.Center) {
        if (!drawing) Bars(levels)
        if (!still) {
            AndroidView(
                factory = { OrbView(it).apply { onDrawing = { drawing = true } } },
                modifier = Modifier.fillMaxWidth().height(150.dp).testTag(if (drawing) "orb" else "orb-starting"),
                update = {
                    it.level = levels.last()
                    it.own = colors.primary.parts()
                    it.other = partner.parts()
                },
            )
        }
    }
}

/** The newest sound is on the right, the older bars move to the left. */
@Composable
private fun Bars(levels: List<Float>) =
    Row(
        Modifier.fillMaxWidth().height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (level in levels) {
            val height by animateFloatAsState(0.08f + 0.92f * level, tween(80))
            Box(
                Modifier
                    .width(5.dp)
                    .fillMaxHeight(height)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Zweisam.colors.primary),
            )
        }
    }

@Composable
private fun Writing(state: SpeechState.Writing) {
    val t = LocalCopy.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Logo(24.dp, talking = true)
        Title(t.writingDown)
    }
    if (state.total >= LONG_SECONDS) {
        val text = t.written(clock(state.written.toInt()), clock(state.total.toInt()))
        ProgressBar(state.written / state.total, t.writingDown)
        Text(text, style = muted())
    } else {
        Text(t.voiceStays, style = muted())
    }
}

@Composable
private fun Problem(
    what: What,
    events: SpeechEvents,
) {
    val t = LocalCopy.current
    Column(Modifier.fillMaxWidth()) {
        when (what) {
            What.Nothing -> Problem(t.nothingHeard, t.speakCloser)
            What.Blocked -> Problem(t.micBlocked, t.micAllow)
            What.Broken -> Problem(t.micBroken)
            What.Failed -> Problem(t.writingFailed)
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        when (what) {
            What.Blocked -> {
                OutlineButton(t.openSettings, events.openSettings)
                PrimaryButton(t.keepWriting, events.keepWriting, Modifier.weight(1f))
            }

            What.Broken -> {
                OutlineButton(t.tryAgain, events.talk)
                PrimaryButton(t.keepWriting, events.keepWriting, Modifier.weight(1f))
            }

            What.Nothing, What.Failed -> {
                OutlineButton(t.keepWriting, events.keepWriting)
                PrimaryButton(t.speakAgain, events.talk, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Recovered(
    state: SpeechState.Recovered,
    events: SpeechEvents,
) {
    val t = LocalCopy.current
    Title(if (state.failed) t.writingFailed else t.recordingKept)
    Text(t.recordingKeptText(clock(state.seconds)), style = muted())
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        OutlineButton(t.delete, events.dropRecovered)
        PrimaryButton(t.writeDown, events.writeRecovered, Modifier.weight(1f))
    }
}
