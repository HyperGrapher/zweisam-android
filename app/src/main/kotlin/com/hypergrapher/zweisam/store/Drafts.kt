package com.hypergrapher.zweisam.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/** What was being written. */
data class Draft(
    val text: String = "",
    val voice: Boolean = false,
)

private val TEXT = stringPreferencesKey("draft")
private val VOICE = booleanPreferencesKey("draftVoice")

/** The unfinished text, so that it survives a closed app. Signing out removes it. */
class Drafts(
    private val store: DataStore<Preferences>,
) {
    suspend fun read(): Draft = store.data.first().let { Draft(it[TEXT].orEmpty(), it[VOICE] == true) }

    suspend fun save(draft: Draft) {
        store.edit {
            if (draft.text.isEmpty()) {
                it.clear()
            } else {
                it[TEXT] = draft.text
                it[VOICE] = draft.voice
            }
        }
    }

    /** Somebody signs out. */
    suspend fun clear() = save(Draft())

    companion object {
        /** DataStore allows only one per file, so it is made once for the whole app. */
        fun open(context: Context): Drafts = Drafts(context.applicationContext.draftStore)
    }
}

private val Context.draftStore by preferencesDataStore("draft", ReplaceFileCorruptionHandler { emptyPreferences() })
