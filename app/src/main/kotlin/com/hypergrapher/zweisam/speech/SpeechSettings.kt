package com.hypergrapher.zweisam.speech

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hypergrapher.zweisam.asr.Setup
import kotlinx.coroutines.flow.first

private val THREADS = intPreferencesKey("threads")
private val FAST = booleanPreferencesKey("fastCores")
private val SECONDS = doublePreferencesKey("seconds")

/** How this phone writes down fastest. Nothing private, so it stays when somebody signs out. */
class SpeechSettings(
    private val store: DataStore<Preferences>,
) {
    /** Null until the speed test has run. */
    suspend fun setup(): Setup? =
        store.data.first().let { saved -> saved[THREADS]?.let { Setup(it, saved[FAST] == true) } }

    /** How long 10 seconds of speech took with it. */
    suspend fun seconds(): Double? = store.data.first()[SECONDS]

    suspend fun save(
        setup: Setup,
        seconds: Double,
    ) {
        store.edit {
            it[THREADS] = setup.threads
            it[FAST] = setup.fastCores
            it[SECONDS] = seconds
        }
    }

    companion object {
        fun open(context: Context) = SpeechSettings(context.applicationContext.speechStore)
    }
}

private val Context.speechStore by preferencesDataStore("speech", ReplaceFileCorruptionHandler { emptyPreferences() })
