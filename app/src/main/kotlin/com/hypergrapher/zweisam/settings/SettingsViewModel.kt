package com.hypergrapher.zweisam.settings

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.ANSWER_MS
import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.backend.Phrase
import com.hypergrapher.zweisam.backend.Summary
import com.hypergrapher.zweisam.backend.answered
import com.hypergrapher.zweisam.dock.Engine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

/** The most `phrases:save` takes. */
const val MAX_PHRASES = 200
const val MAX_PHRASE = 80

/** For what takes several calls or sends a file. */
private const val LONG_ANSWER_MS = 60_000L

/** What to say in passing. */
enum class Said { NotSaved, PhotoFailed, Cleared, NotCleared }

data class SettingsState(
    val engine: Engine? = null,
    val summary: Summary? = null,
    val picture: String? = null,
    /** In the order of the Turkish alphabet. Null while they load. */
    val phrases: List<Phrase>? = null,
)

/** The settings, the names and the photo. Everything shown is what Convex says, live. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(
    private val me: Person,
    private val backends: Flow<ChatBackend?>,
    online: Flow<Boolean>,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val turkish = Collator.getInstance(Locale.forLanguageTag("tr"))

    private fun <T> live(query: (ChatBackend) -> Flow<T>): Flow<T?> =
        backends
            .filterNotNull()
            .flatMapLatest(query)
            .map<T, T?> { it }
            .onStart { emit(null) }

    val state: StateFlow<SettingsState> =
        combine(
            live { it.engine() },
            live { it.summary() },
            live { it.avatars() },
            live { it.phrases() },
        ) { engine, summary, avatars, phrases ->
            SettingsState(
                engine?.let(Engine::of),
                summary,
                if (me == Person.Burak) avatars?.burak else avatars?.susi,
                phrases?.sortedWith { a, b -> turkish.compare(a.tr, b.tr) },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())

    private val network = online.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private val saying = Channel<Said>(Channel.BUFFERED)
    val said: Flow<Said> = saying.receiveAsFlow()

    /** The chosen photo, to be moved and zoomed. */
    val picture = MutableStateFlow<Bitmap?>(null)
    val uploading = MutableStateFlow(false)

    private val connected =
        backends
            .filterNotNull()
            .flatMapLatest { it.connected }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** A word is on its way, and its sheet waits for the answer. */
    val saving = MutableStateFlow(false)

    /**
     * Without a connection nothing is sent: Convex would keep it back without a word. [done] only after the server has
     * answered, and [ended] either way.
     */
    private fun call(
        failed: Said = Said.NotSaved,
        within: Long = ANSWER_MS,
        ended: () -> Unit = {},
        done: () -> Unit = {},
        work: suspend (ChatBackend) -> Unit,
    ) {
        if (!network.value || !connected.value) {
            saying.trySend(failed)
            return ended()
        }
        viewModelScope.launch {
            if (answered(within) { work(backends.filterNotNull().first()) }) done() else saying.trySend(failed)
            ended()
        }
    }

    /** DeepL is only asked again if the last answer is old, the server sees to that. */
    fun refreshUsage() {
        viewModelScope.launch {
            try {
                backends.filterNotNull().first().refreshUsage()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The old number stays.
            }
        }
    }

    fun choose(engine: Engine) {
        call { it.setEngine(engine.id) }
    }

    /** [done] closes the sheet. What was typed stays in it until then. */
    fun save(
        id: String?,
        tr: String,
        de: String,
        note: String,
        done: () -> Unit = {},
    ) = word(done) { it.savePhrase(id, tr.trim(), de.trim(), note.trim().ifEmpty { null }) }

    fun delete(
        phrase: Phrase,
        done: () -> Unit = {},
    ) = word(done) { it.removePhrase(phrase._id) }

    private fun word(
        done: () -> Unit,
        work: suspend (ChatBackend) -> Unit,
    ) {
        if (saving.value) return
        saving.value = true
        call(ended = { saving.value = false }, done = done, work = work)
    }

    /** The conversation, for both. The phone's copy goes with the server's next answer. */
    fun clearChats() {
        call(Said.NotCleared, LONG_ANSWER_MS) {
            it.clearMessages()
            saying.trySend(Said.Cleared)
        }
    }

    fun removePhoto() {
        call { it.removeAvatar() }
    }

    fun open(
        files: ContentResolver,
        uri: Uri,
    ) {
        viewModelScope.launch {
            picture.value =
                try {
                    withContext(io) { readPicture(files, uri) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Whatever another app hands over may be broken.
                    saying.trySend(Said.PhotoFailed)
                    null
                }
        }
    }

    fun closePhoto() {
        picture.value = null
    }

    fun upload(crop: Crop) {
        val chosen = picture.value ?: return
        if (uploading.value) return
        uploading.value = true
        call(Said.PhotoFailed, LONG_ANSWER_MS, ended = { uploading.value = false }) { backend ->
            backend.uploadAvatar(withContext(io) { toJpeg(chosen, crop) })
            picture.value = null
        }
    }
}
