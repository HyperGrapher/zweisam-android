package com.hypergrapher.zweisam.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hypergrapher.zweisam.asr.Attempt
import com.hypergrapher.zweisam.asr.SpeedTest
import com.hypergrapher.zweisam.asr.fastest
import com.hypergrapher.zweisam.crash.CrashReport
import com.hypergrapher.zweisam.speech.SpeedState.Step
import com.hypergrapher.zweisam.speech.SpeedState.Voice
import com.hypergrapher.zweisam.text.Copy
import com.hypergrapher.zweisam.text.clock
import com.hypergrapher.zweisam.ui.CopyButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.Logo
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.Page
import com.hypergrapher.zweisam.ui.PrimaryButton
import com.hypergrapher.zweisam.ui.Problem
import com.hypergrapher.zweisam.ui.ProgressBar
import com.hypergrapher.zweisam.ui.Zweisam
import kotlin.math.roundToInt

private const val MEGA = 1_000_000f
private val numberWidth = 88.dp

@Composable
fun SpeedPage(viewModel: SpeedViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
            if (allowed) viewModel.talk() else viewModel.microphoneBlocked()
        }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onVisible() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onHidden() }
    KeepScreenOn(state.isBusy)
    SpeedScreen(
        state,
        SpeedActions(
            start = viewModel::start,
            talk = {
                val microphone = Manifest.permission.RECORD_AUDIO
                if (context.checkSelfPermission(microphone) == PackageManager.PERMISSION_GRANTED) {
                    viewModel.talk()
                } else {
                    ask.launch(microphone)
                }
            },
            finish = viewModel::finishTalking,
            cancel = viewModel::cancelTalking,
            openSettings = { context.openAppSettings() },
        ),
    )
}

class SpeedActions(
    val start: () -> Unit = {},
    val talk: () -> Unit = {},
    val finish: () -> Unit = {},
    val cancel: () -> Unit = {},
    val openSettings: () -> Unit = {},
)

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

@Composable
fun SpeedScreen(
    state: SpeedState,
    actions: SpeedActions = SpeedActions(),
) {
    val t = LocalCopy.current
    val muted = Zweisam.colors.mutedForeground
    Page(t.speedTitle, start = { Box(Modifier.padding(start = 9.dp, end = 9.dp)) { Logo(24.dp) } }) {
        when (val step = state.step) {
            Step.NoAddress -> {
                Problem(t.addressMissing)
            }

            is Step.Before -> {
                Text(t.speedBefore((step.totalBytes / MEGA).roundToInt()), color = muted)
                PrimaryButton(t.speedStart, actions.start, Modifier.fillMaxWidth())
            }

            is Step.Loading -> {
                Download(step)
            }

            Step.LoadFailed -> {
                Problem(t.modelFailed)
                PrimaryButton(t.tryAgain, actions.start, Modifier.fillMaxWidth())
            }

            Step.TestFailed -> {
                Problem(t.speedFailed)
                PrimaryButton(t.tryAgain, actions.start, Modifier.fillMaxWidth())
            }

            Step.Testing -> {
                Text(t.speedIntro, color = muted)
                Numbers(state.attempts, finished = false)
                Status(t.testing)
            }

            Step.Done -> {
                Text(t.speedIntro, color = muted)
                Numbers(state.attempts, finished = true)
                Voice(state.voice, actions)
                if (state.voice !is Voice.Listening && state.voice != Voice.Writing) {
                    CopyButton(
                        t.copyResults,
                        { results(state, t, CrashReport.device) },
                        primary = false,
                        Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Download(step: Step.Loading) {
    val t = LocalCopy.current

    fun mega(bytes: Long) = (bytes / MEGA).roundToInt()
    Status(t.modelLoading)
    ProgressBar(step.bytes.toFloat() / step.totalBytes, t.modelLoading)
    Text(
        "${mega(step.bytes)} / ${mega(step.totalBytes)} MB",
        Modifier.fillMaxWidth(),
        textAlign = TextAlign.End,
        color = Zweisam.colors.mutedForeground,
        style = Zweisam.type.body.copy(fontSize = 15.sp, fontFeatureSettings = "tnum"),
    )
}

/** A line that a screen reader says by itself. */
@Composable
private fun Status(text: String) =
    Text(
        text,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        fontWeight = FontWeight.Bold,
    )

/** A row for each number of threads. The row with the best number is marked. */
@Composable
private fun Numbers(
    attempts: List<Attempt>,
    finished: Boolean,
) {
    val t = LocalCopy.current
    val best = if (finished) attempts.fastest()?.setup?.threads else null
    val head = Zweisam.type.body.copy(fontSize = 14.sp, lineHeight = 20.3.sp, fontWeight = FontWeight.SemiBold)
    val muted = Zweisam.colors.mutedForeground
    Column {
        TableRow(t.cores, t.allCores, t.fastCores, head, muted, Modifier.padding(bottom = 6.dp))
        for (threads in SpeedTest.THREADS) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Zweisam.colors.border))
            val isBest = threads == best
            val style =
                Zweisam.type.body.copy(
                    fontSize = 15.sp,
                    lineHeight = 21.75.sp,
                    fontWeight = if (isBest) FontWeight.Bold else FontWeight.Normal,
                    fontFeatureSettings = "tnum",
                )

            fun number(fast: Boolean): String {
                val attempt = attempts.find { it.setup.threads == threads && it.setup.fastCores == fast } ?: return ""
                return attempt.ms?.let { t.shortSeconds(it / 1000) } ?: "–"
            }
            TableRow(
                threads.toString(),
                number(fast = false),
                number(fast = true),
                style,
                if (isBest) Zweisam.colors.primary else Zweisam.colors.foreground,
                Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun TableRow(
    first: String,
    second: String,
    third: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier,
) = Row(modifier.semantics(mergeDescendants = true) {}) {
    Text(first, Modifier.weight(1f), color, style = style)
    Text(second, Modifier.width(numberWidth), color, textAlign = TextAlign.End, style = style)
    Text(third, Modifier.width(numberWidth), color, textAlign = TextAlign.End, style = style)
}

@Composable
private fun Voice(
    voice: Voice,
    actions: SpeedActions,
) {
    val t = LocalCopy.current
    val wide = Modifier.fillMaxWidth()
    val speak = @Composable { PrimaryButton(t.speakTen, actions.talk, wide, Icons.Mic) }
    when (voice) {
        Voice.Off -> {
            speak()
        }

        is Voice.Listening -> {
            Listening(voice, actions)
        }

        Voice.Writing -> {
            Status(t.writingDown)
        }

        is Voice.Written -> {
            Column(
                wide
                    .clip(RoundedCornerShape(14.dp))
                    .background(Zweisam.colors.muted)
                    .padding(horizontal = 14.dp, vertical = 11.dp)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val body = Zweisam.type.body.copy(fontSize = 15.5.sp, lineHeight = 22.5.sp)
                Text(
                    t.ownVoice(clock(voice.seconds)),
                    color = Zweisam.colors.mutedForeground,
                    style = Zweisam.type.label,
                )
                Text(voice.text, style = body)
            }
            speak()
        }

        Voice.NothingHeard -> {
            Problem(t.nothingHeard, t.speakCloser)
            speak()
        }

        Voice.Blocked -> {
            Problem(t.micBlocked, t.micAllow)
            PrimaryButton(t.openSettings, actions.openSettings, wide)
            OutlineButton(t.tryAgain, actions.talk, wide)
        }

        Voice.Broken -> {
            Problem(t.micBroken)
            speak()
        }

        Voice.Failed -> {
            Problem(t.writingFailed)
            speak()
        }
    }
}

@Composable
private fun Listening(
    voice: Voice.Listening,
    actions: SpeedActions,
) {
    val t = LocalCopy.current
    val center = Modifier.fillMaxWidth()
    Text(
        t.listening,
        center.semantics { liveRegion = LiveRegionMode.Polite },
        color = Zweisam.colors.mutedForeground,
        textAlign = TextAlign.Center,
        style = Zweisam.type.label,
    )
    // The newest sound is on the right, the older bars move to the left.
    Row(
        center.height(64.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (level in voice.levels) {
            Box(
                Modifier
                    .width(5.dp)
                    .fillMaxHeight(0.08f + 0.92f * level)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Zweisam.colors.primary),
            )
        }
    }
    Text(
        clock(voice.seconds),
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
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlineButton(t.cancel, actions.cancel)
        PrimaryButton(t.done, actions.finish, Modifier.weight(1f), Icons.Check)
    }
}

/** What "copy results" copies. The sentence of the clip is public, but what the person said stays on the phone. */
internal fun results(
    state: SpeedState,
    t: Copy,
    device: String,
): String =
    buildList {
        add(device)
        add("${t.resultsHead}:")
        add("${t.cores}: ${t.allCores} / ${t.fastCores}")
        for (threads in SpeedTest.THREADS) {
            val row = state.attempts.filter { it.setup.threads == threads }.sortedBy { it.setup.fastCores }
            add("$threads: " + row.joinToString(" / ") { it.ms?.let { ms -> t.shortSeconds(ms / 1000) } ?: "–" })
        }
        state.attempts.fastest()?.let { add("“${it.text}”") }
        (state.voice as? Voice.Written)?.let {
            add(t.writtenAfter(clock(it.seconds), t.shortSeconds(it.waitedMs / 1000.0)))
        }
    }.joinToString("\n")
