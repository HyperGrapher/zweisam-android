package com.hypergrapher.zweisam.chat

import android.content.ClipData
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.store.MessageRow
import com.hypergrapher.zweisam.text.dayLabel
import com.hypergrapher.zweisam.text.dayOf
import com.hypergrapher.zweisam.ui.DecorativeIcon
import com.hypergrapher.zweisam.ui.IconButton
import com.hypergrapher.zweisam.ui.Icons
import com.hypergrapher.zweisam.ui.LocalCopy
import com.hypergrapher.zweisam.ui.Toast
import com.hypergrapher.zweisam.ui.Zweisam
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/** Older messages load before the top is reached: with this many left above. */
private const val EARLY = 8

/** From this many messages up, a button leads back to the end. */
private const val FAR = 6
private const val COPIED_MS = 2000L
private const val APPEAR_MS = 320

/** How long an unread message stays highlighted, once it is on screen. */
const val HIGHLIGHT_MS = 5000L

/** The pause between two highlights that fade. */
const val STAGGER_MS = 600L

/** What the list remembers between two answers. Nothing on screen depends on it. */
private class Place {
    /** Until the backend has answered, or the person moves the list. */
    var placing = true
    var known = emptySet<String>()
    var newest: String? = null

    /** What has been highlighted already, so it doesn't light up again. */
    val lit = mutableSetOf<String>()
}

/** Which message has its menu open, and where the finger was. */
private data class Picked(
    val key: String,
    val finger: Int?,
)

/**
 * The messages, newest at the bottom. On opening at the first unread one, otherwise at the end. A new one scrolls only
 * if the person is at the end; otherwise a button leads to it.
 */
@Composable
fun MessageList(
    state: ChatState,
    me: Person,
    today: LocalDate,
    opened: MutableSet<String>,
    onLoadOlder: () -> Unit,
    onRead: (ids: List<String>) -> Unit,
    onRate: (id: String, rating: String) -> Unit,
    /** Sent from here and not arrived yet. The outbox comes with A3. */
    waiting: Set<String> = emptySet(),
) {
    val t = LocalCopy.current
    val messages = state.messages
    val keys = remember(messages) { messages.map { it.clientId } }
    val unread = remember(messages) { messages.filter { it.author != me.id && it.readAt == null } }
    val list = rememberLazyListState()
    val place = remember { Place() }
    var placed by remember { mutableStateOf(false) }
    var below by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<Picked?>(null) }
    var copies by remember { mutableIntStateOf(0) }
    var announced by remember { mutableStateOf("") }
    val highlighted = remember { mutableStateSetOf<String>() }
    val fresh = remember { mutableStateSetOf<String>() }
    val density = LocalDensity.current
    val gap = with(density) { 14.dp.roundToPx() }
    val slack = with(density) { 40.dp.roundToPx() }
    val inset = with(density) { 24.dp.roundToPx() }
    val scope = rememberCoroutineScope()

    val dragged by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) place.placing = false }

    LaunchedEffect(keys, state.live) {
        val before = place.known
        val newest = place.newest
        place.known = keys.toHashSet()
        place.newest = keys.firstOrNull()
        // What is newer than everything that was here.
        val new = keys.take(keys.indexOfFirst { it in before }.coerceAtLeast(0))
        if (new.isNotEmpty()) {
            fresh += new
            messages.firstOrNull { it.clientId == new.first() && it.author != me.id }?.let {
                announced = "${t.newMessage}: ${it.translated}"
            }
        }
        if (place.placing) {
            list.show(keys.indexOf(unread.lastOrNull()?.clientId), gap)
            if (state.live) place.placing = false
            placed = true
        } else if (new.isNotEmpty()) {
            val atEnd = list.layoutInfo.visibleItemsInfo.any { it.key == newest && it.offset >= -slack }
            val sent = new.lastOrNull { key -> messages.any { it.clientId == key && it.author == me.id } }
            val target = sent ?: new.last()
            if (sent != null || atEnd) {
                list.show(keys.indexOf(target), gap)
            } else if (below == null) {
                below = target
            }
        }
    }

    LaunchedEffect(list) {
        snapshotFlow { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset <= slack }
            .collect { atEnd -> if (atEnd) below = null }
    }

    val older by rememberUpdatedState(onLoadOlder)
    LaunchedEffect(messages.size, state.live, placed) {
        if (!placed) return@LaunchedEffect
        snapshotFlow {
            val last = list.layoutInfo.visibleItemsInfo.lastOrNull()
            last != null && last.index >= messages.size - EARLY
        }.distinctUntilChanged()
            .collect { near -> if (near) older() }
    }

    /** The keys of the messages that can be seen, without those that only peek over an edge. */
    fun onScreen(): List<Any> {
        val info = list.layoutInfo
        return info.visibleItemsInfo
            .filter {
                it.offset + it.size > info.viewportStartOffset + inset &&
                    it.offset < info.viewportEndOffset - inset
            }.map { it.key }
    }

    // What came in and wasn't read is highlighted.
    LaunchedEffect(unread) {
        unread.forEach { if (place.lit.add(it.clientId)) highlighted += it.clientId }
    }

    // Each one fades a while after somebody could see it, and never two at once: the oldest first.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(placed) {
        if (!placed) return@LaunchedEffect
        // Away from the app, the time starts again.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val timed = mutableSetOf<Any>()
            val turn = Mutex()
            snapshotFlow { onScreen().filter { it in highlighted } }.collect { seen ->
                // Newest first on screen, so from the end.
                seen.asReversed().filter(timed::add).forEach { key ->
                    launch {
                        delay(HIGHLIGHT_MS)
                        turn.withLock {
                            highlighted.remove(key)
                            delay(STAGGER_MS)
                        }
                    }
                }
            }
        }
    }

    // Read is what is on screen while somebody looks, and only once the list has found its place.
    val read by rememberUpdatedState(onRead)
    LaunchedEffect(unread, placed, state.live) {
        if (!placed || !state.live || unread.isEmpty()) return@LaunchedEffect
        val ids = unread.associate { it.clientId to it.id }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow { onScreen().mapNotNull { ids[it] } }
                .distinctUntilChanged()
                .collect { if (it.isNotEmpty()) read(it) }
        }
    }

    LaunchedEffect(copies) {
        if (copies > 0) {
            delay(COPIED_MS)
            copies = 0
        }
    }
    val clipboard = LocalClipboard.current
    val copy = { text: String ->
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Zweisam", text)))
            copies++
        }
        Unit
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val bubble = (maxWidth - 28.dp) * 0.86f
        LazyColumn(
            Modifier.fillMaxSize(),
            list,
            PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp),
            reverseLayout = true,
            verticalArrangement = Arrangement.Bottom,
        ) {
            itemsIndexed(messages, key = { _, message -> message.clientId }) { index, message ->
                val day = dayOf(message.createdAt)
                val newer = messages.getOrNull(index - 1)
                val older = messages.getOrNull(index + 1)
                val mine = message.author == me.id
                val received = !mine
                val key = message.clientId
                val ratings =
                    listOf(
                        Triple(Icons.Good, t.good, "good"),
                        Triple(Icons.Odd, t.odd, "odd"),
                    )
                // Without a translation there is one text to copy and nothing to judge.
                val asIs = message.original == message.translated
                val copying =
                    if (asIs) {
                        listOf(MenuLine(Icons.Copy, t.copy, null) { copy(message.original) })
                    } else {
                        listOf(
                            MenuLine(Icons.Copy, t.copyTranslation, null) { copy(message.translated) },
                            MenuLine(Icons.Copy, t.copyBoth, null) {
                                copy("${message.original}\n\n${message.translated}")
                            },
                        )
                    }
                val groups =
                    listOfNotNull(
                        copying,
                        ratings
                            .map { (icon, name, rating) ->
                                MenuLine(icon, name, message.rating == rating) { onRate(message.id, rating) }
                            }.takeIf { received && !asIs },
                    )
                val firstOfDay = older == null || dayOf(older.createdAt) != day
                val joinedAbove = !firstOfDay && older.author == message.author
                val joinedBelow = newer != null && newer.author == message.author && dayOf(newer.createdAt) == day
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = if (joinedAbove) 3.dp else 12.dp)
                        .appearing(key in fresh) { fresh -= key },
                    Arrangement.spacedBy(12.dp),
                ) {
                    if (firstOfDay) Day(dayLabel(day, today, me.lang))
                    Bubble(
                        message,
                        me,
                        joinedAbove = joinedAbove,
                        joinedBelow = joinedBelow,
                        picture = state.pictures[Person.entries.first { it != me }],
                        maxWidth = bubble,
                        waiting = key in waiting,
                        picked = picked?.key == key,
                        highlighted = key in highlighted,
                        open = key in opened,
                        actions = groups.flatten().map { MenuEntry(it.name, it.choose) },
                        onToggle = { grows ->
                            place.placing = false
                            if (key in opened) {
                                // The bottom stays where it is, and with it the button under the finger.
                                opened -= key
                            } else {
                                opened += key
                                // Opens downwards: the start stays where it is.
                                list.requestScrollToItem(
                                    list.firstVisibleItemIndex,
                                    list.firstVisibleItemScrollOffset + grows,
                                )
                            }
                        },
                        onPick = { finger -> picked = Picked(key, finger) },
                    ) {
                        picked?.takeIf { it.key == key }?.let {
                            MessageMenu(received, it.finger, groups) { picked = null }
                        }
                    }
                }
            }
            if (state.more) {
                item(key = "more") {
                    Box(Modifier.fillMaxWidth(), Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 3.dp)
                    }
                }
            }
        }
        FloatingDay(list, messages, today, me, Modifier.align(Alignment.TopCenter).padding(top = 8.dp))
        val down = { index: Int ->
            scope.launch { list.show(index, gap, animated = true) }
            Unit
        }
        val far by remember { derivedStateOf { list.firstVisibleItemIndex > FAR } }
        if (below != null) {
            Button(
                onClick = { down(keys.indexOf(below)) },
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .heightIn(min = 48.dp)
                    .shadow(6.dp, CircleShape)
                    .background(Zweisam.colors.mine.fill),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(Color.Transparent, Zweisam.colors.onFill),
                elevation = null,
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                DecorativeIcon(Icons.Down, 18.dp)
                Spacer(Modifier.width(6.dp))
                Text(t.newMessage, style = Zweisam.type.button.copy(fontSize = 15.sp))
            }
        } else if (far) {
            // Back to the end after reading far up.
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .shadow(6.dp, CircleShape)
                    .background(Zweisam.colors.muted, CircleShape),
            ) {
                IconButton(Icons.Down, t.toEnd, { down(-1) })
            }
        }
        if (copies > 0) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp)) { Toast(t.copied, Icons.Check) }
        }
        if (announced.isNotEmpty()) {
            // Only for a screen reader.
            Box(
                Modifier.size(1.dp).semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = announced
                },
            )
        }
    }
}

/** To the end, or to the start of the message at [index] if that is further up. */
private suspend fun LazyListState.show(
    index: Int,
    gap: Int,
    animated: Boolean = false,
) {
    if (index < 0) {
        scrollToItem(0)
        return
    }
    if (animated) animateScrollToItem(index) else scrollToItem(index)
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val height = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
    // Past the end there is nothing to scroll to, so a short one just stays at the bottom.
    scrollBy((item.size + gap + layoutInfo.beforeContentPadding - height).toFloat())
}

/** The day of the oldest message on screen, while the list moves. */
@Composable
private fun FloatingDay(
    list: LazyListState,
    messages: List<MessageRow>,
    today: LocalDate,
    me: Person,
    modifier: Modifier,
) {
    val top by remember {
        derivedStateOf {
            list.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: -1
        }
    }
    val shown by animateFloatAsState(
        if (list.isScrollInProgress) 1f else 0f,
        tween(250, if (list.isScrollInProgress) 0 else 600),
    )
    val message = messages.getOrNull(top) ?: return
    if (shown > 0f) {
        Box(modifier.graphicsLayer { alpha = shown }.clearAndSetSemantics {}) {
            Chip(dayLabel(dayOf(message.createdAt), today, me.lang))
        }
    }
}

@Composable
private fun Day(label: String) = Box(Modifier.fillMaxWidth().padding(top = 4.dp), Alignment.Center) { Chip(label) }

@Composable
private fun Chip(label: String) =
    Text(
        label,
        Modifier
            .shadow(2.dp, CircleShape)
            .background(Zweisam.colors.card)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        color = Zweisam.colors.mutedForeground,
        style = Zweisam.type.label.copy(fontSize = 13.sp, lineHeight = 18.sp),
    )

private val spring = CubicBezierEasing(0.2f, 1.2f, 0.4f, 1f)

/** A new message rises into its place. Compose leaves it out when the phone's animations are off. */
@Composable
private fun Modifier.appearing(
    new: Boolean,
    done: () -> Unit,
): Modifier {
    val shown = remember { Animatable(if (new) 0f else 1f) }
    LaunchedEffect(new) {
        if (new) {
            shown.snapTo(0f)
            shown.animateTo(1f, tween(APPEAR_MS, easing = spring))
            done()
        }
    }
    return graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        translationY = (1 - shown.value) * 14.dp.toPx()
        scaleX = 0.94f + 0.06f * shown.value
        scaleY = scaleX
    }
}

/** "Today" turns into "yesterday" at midnight, also in an app that stays open. */
@Composable
fun today(): LocalDate {
    val day by produceState(LocalDate.now()) {
        while (true) {
            value = LocalDate.now()
            delay(30_000)
        }
    }
    return day
}
