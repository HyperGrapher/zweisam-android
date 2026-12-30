package com.hypergrapher.zweisam.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.ui.Avatar
import com.hypergrapher.zweisam.ui.Header
import com.hypergrapher.zweisam.ui.IconButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.Logo
import com.hypergrapher.zweisam.ui.WarnNote
import com.hypergrapher.zweisam.ui.Zweisam
import com.hypergrapher.zweisam.ui.glow
import com.hypergrapher.zweisam.ui.held
import java.time.LocalDate

@Composable
fun ChatPage(
    viewModel: ChatViewModel,
    me: Person,
    onSignOut: () -> Unit,
    onLogoHeld: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val click = rememberClick()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, me, lifecycle) {
        // Only while the app is in front.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.arrived.collect { author -> if (author != me.id) click() }
        }
    }
    ChatScreen(
        state,
        me,
        today(),
        viewModel.opened,
        onSignOut,
        onLogoHeld,
        viewModel::loadOlder,
        viewModel::read,
        viewModel::rate,
    )
}

/** The conversation. Writing comes with A3. */
@Composable
fun ChatScreen(
    state: ChatState?,
    me: Person,
    today: LocalDate,
    opened: MutableSet<String>,
    onSignOut: () -> Unit = {},
    onLogoHeld: () -> Unit = {},
    onLoadOlder: () -> Unit = {},
    onRead: (ids: List<String>) -> Unit = {},
    onRate: (id: String, rating: String) -> Unit = { _, _ -> },
    waiting: Set<String> = emptySet(),
) {
    val t = LocalCopy.current
    Column(Modifier.fillMaxSize().glow(0.45f)) {
        Header(
            t.partner,
            // The one you are talking to. Held, it opens the speed page, only until A4.
            start = {
                val partner = Person.entries.first { it != me }
                Box(Modifier.padding(start = 10.dp).held(onLogoHeld)) {
                    Avatar(partner, 40.dp, state?.pictures?.get(partner))
                }
            },
            subtitle = t.reading,
            // Only until A5, when the settings take this place.
            end = { IconButton(Icons.SignOut, t.signOut, onSignOut) },
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ),
        ) {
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
                        MessageList(state, me, today, opened, onLoadOlder, onRead, onRate, waiting)
                    }
                }
            }
        }
    }
}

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
            .clip(RoundedCornerShape(18.dp))
            .background(Zweisam.colors.muted),
    )
}

@Composable
private fun Empty() {
    val t = LocalCopy.current
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(
            Modifier.widthIn(max = 270.dp).rising().semantics(mergeDescendants = true) {},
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
