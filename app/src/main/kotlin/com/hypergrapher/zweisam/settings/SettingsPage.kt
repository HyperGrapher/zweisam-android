package com.hypergrapher.zweisam.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.dock.Engine
import com.hypergrapher.zweisam.speech.SpeedRow
import com.hypergrapher.zweisam.ui.Avatar
import com.hypergrapher.zweisam.ui.DecorativeIcon
import com.hypergrapher.zweisam.ui.GhostButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.ListRow
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.OutlineButton
import com.hypergrapher.zweisam.ui.Page
import com.hypergrapher.zweisam.ui.ProgressBar
import com.hypergrapher.zweisam.ui.Rows
import com.hypergrapher.zweisam.ui.SwitchOfTwo
import com.hypergrapher.zweisam.ui.Zweisam
import java.util.Locale

/** What the settings page can ask for. */
class SettingsEvents(
    val back: () -> Unit = {},
    val choosePhoto: () -> Unit = {},
    val removePhoto: () -> Unit = {},
    val choose: (Engine) -> Unit = {},
    val names: () -> Unit = {},
    val testSpeed: () -> Unit = {},
    val signOut: () -> Unit = {},
    val clearChats: () -> Unit = {},
)

@Composable
fun SettingsPage(
    state: SettingsState,
    me: Person,
    speed: SpeedRow,
    version: String,
    events: SettingsEvents,
) {
    val t = LocalCopy.current
    Page(t.settings, events.back) {
        Photo(me, state.picture, events)
        Section(t.whoTranslates) {
            SwitchOfTwo(
                t.whoTranslates,
                Engine.Gemma.title,
                Engine.DeepL.title,
                firstChosen = state.engine != Engine.DeepL,
                onChoose = { first -> events.choose(if (first) Engine.Gemma else Engine.DeepL) },
            )
        }
        Section(t.whoIsBetter) {
            val summary = state.summary
            Rows(
                { Score(Engine.Gemma.title, summary?.gemma?.good, summary?.gemma?.odd) },
                { Score(Engine.DeepL.title, summary?.deepl?.good, summary?.deepl?.odd) },
            )
            summary?.characters?.let {
                Text(
                    t.quota(it.used.toInt(), it.limit.toInt()),
                    color = Zweisam.colors.mutedForeground,
                    style = Zweisam.type.small,
                )
            }
        }
        Rows(
            {
                ListRow(t.names, onClick = events.names) {
                    state.phrases?.takeIf { it.isNotEmpty() }?.let {
                        Text("${it.size}", color = Zweisam.colors.mutedForeground, style = Zweisam.type.small)
                    }
                    DecorativeIcon(Icons.Next, 20.dp, Zweisam.colors.mutedForeground)
                }
            },
            {
                val text =
                    when (speed) {
                        SpeedRow.Testing -> t.testing
                        SpeedRow.Missing -> t.speechMissing
                        is SpeedRow.Idle -> speed.seconds?.let { t.speed(seconds(it, me)) }
                    }
                ListRow(t.speech, text, events.testSpeed.takeIf { speed != SpeedRow.Testing }) {
                    Text(
                        t.speedTest,
                        color = Zweisam.colors.primary,
                        style = Zweisam.type.small.copy(fontWeight = FontWeight.Bold),
                    )
                }
            },
            {
                ListRow(t.version) {
                    Text(version, color = Zweisam.colors.mutedForeground, style = Zweisam.type.small)
                }
            },
        )
        OutlineButton(t.signOut, events.signOut, Modifier.fillMaxWidth(), Icons.SignOut)
        // The server only lets Burak.
        if (me == Person.Burak) {
            GhostButton(t.clearChats, events.clearChats, Modifier.fillMaxWidth(), destructive = true)
        }
    }
}

/** With one digit after the comma, as the language writes it. */
private fun seconds(
    seconds: Double,
    me: Person,
) = "%.1f".format(Locale.forLanguageTag(me.lang.code), seconds)

/** Me: a tap on the picture chooses a new one. */
@Composable
private fun Photo(
    me: Person,
    picture: String?,
    events: SettingsEvents,
) {
    val t = LocalCopy.current
    val name = if (picture == null) t.choosePhoto else t.changePhoto
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        // A ring in my colour, and the camera says what a tap does.
        Box(
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = events.choosePhoto)
                .clearAndSetSemantics {},
            Alignment.Center,
        ) {
            Box(Modifier.size(88.dp).border(2.dp, Zweisam.colors.primary, CircleShape), Alignment.Center) {
                Avatar(me, 76.dp, picture)
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset((-2).dp, (-2).dp)
                    .size(28.dp)
                    .background(Zweisam.colors.primary, CircleShape),
                Alignment.Center,
            ) { DecorativeIcon(Icons.Camera, 16.dp, Zweisam.colors.onPrimary) }
        }
        Column(Modifier.weight(1f)) {
            Text(t.myPhoto, Modifier.padding(start = 10.dp), fontWeight = FontWeight.Bold)
            Row {
                GhostButton(name, events.choosePhoto)
                if (picture != null) GhostButton(t.removePhoto, events.removePhoto)
            }
        }
    }
}

@Composable
private fun Section(
    title: String,
    content: @Composable () -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(title, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold)
    content()
}

@Composable
private fun Score(
    engine: String,
    good: Double?,
    odd: Double?,
) = Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), Arrangement.spacedBy(6.dp)) {
    val text = if (good != null && odd != null) LocalCopy.current.score(good.toInt(), odd.toInt()) else ""
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(engine, style = Zweisam.type.small.copy(fontWeight = FontWeight.SemiBold))
        Text(text, style = Zweisam.type.small.copy(fontFeatureSettings = "tnum"))
    }
    val all = (good ?: 0.0) + (odd ?: 0.0)
    ProgressBar(if (all > 0) ((good ?: 0.0) / all).toFloat() else 0f, "$engine: $text")
}
