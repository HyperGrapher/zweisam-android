package com.hypergrapher.zweisam.settings

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hypergrapher.zweisam.Person
import com.hypergrapher.zweisam.backend.ChatBackend
import com.hypergrapher.zweisam.backend.Phrase
import com.hypergrapher.zweisam.backend.Summary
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

    /**
     * Without a connection nothing is sent: Convex would keep it back without a word. False if so, and then it is
     * said.
     */
    private fun call(
        failed: Said = Said.NotSaved,
        work: suspend (ChatBackend) -> Unit,
    ): Boolean {
        if (!network.value) {
            saying.trySend(failed)
            return false
        }
        viewModelScope.launch {
            try {
                work(backends.filterNotNull().first())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The library throws its own errors.
                saying.trySend(failed)
            }
        }
        return true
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

    /** True if it is on its way, so the sheet can close. */
    fun save(
        id: String?,
        tr: String,
        de: String,
        note: String,
    ): Boolean = call { it.savePhrase(id, tr.trim(), de.trim(), note.trim().ifEmpty { null }) }

    fun delete(phrase: Phrase): Boolean = call { it.removePhrase(phrase._id) }

    /** The conversation, for both. The phone's copy goes with the server's next answer. */
    fun clearChats() {
        call(Said.NotCleared) {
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
        val sent =
            call(Said.PhotoFailed) { backend ->
                try {
                    backend.uploadAvatar(withContext(io) { toJpeg(chosen, crop) })
                    picture.value = null
                } finally {
                    uploading.value = false
                }
            }
        if (!sent) uploading.value = false
    }
}
