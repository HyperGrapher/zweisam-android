package com.hypergrapher.zweisam.speech

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hypergrapher.zweisam.asr.Setup
import kotlinx.coroutines.flow.first

private val THREADS = intPreferencesKey("threads")
private val FAST = booleanPreferencesKey("fastCores")

/** How this phone writes down fastest. Nothing private, so it stays when somebody signs out. */
class SpeechSettings(
    private val store: DataStore<Preferences>,
) {
    /** Null until the speed test has run. */
    suspend fun setup(): Setup? =
        store.data.first().let { saved -> saved[THREADS]?.let { Setup(it, saved[FAST] == true) } }

    suspend fun save(setup: Setup) {
        store.edit {
            it[THREADS] = setup.threads
            it[FAST] = setup.fastCores
        }
    }

    companion object {
        fun open(context: Context) = SpeechSettings(context.applicationContext.speechStore)
    }
}

private val Context.speechStore by preferencesDataStore("speech")
