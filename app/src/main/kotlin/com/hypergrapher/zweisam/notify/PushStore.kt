package com.hypergrapher.zweisam.notify

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val OFF = booleanPreferencesKey("off")
private val ASKED = booleanPreferencesKey("asked")
private val ENDPOINT = stringPreferencesKey("endpoint")
private val P256DH = stringPreferencesKey("p256dh")
private val AUTH = stringPreferencesKey("auth")

/** Where this phone is reached, as `push:subscribe` takes it. Private: whoever has it can ring the phone. */
data class Address(
    val endpoint: String,
    val p256dh: String,
    val auth: String,
)

/** What the phone remembers about its notifications. */
class PushStore(
    private val data: DataStore<Preferences>,
) {
    /** Switched off in the settings of the app. */
    val off: Flow<Boolean> = data.data.map { it[OFF] == true }.distinctUntilChanged()

    /** The question of Android 13 was shown. */
    val asked: Flow<Boolean> = data.data.map { it[ASKED] == true }.distinctUntilChanged()

    /** Null while the phone isn't signed up. */
    val address: Flow<Address?> =
        data.data
            .map {
                val endpoint = it[ENDPOINT]
                val p256dh = it[P256DH]
                val auth = it[AUTH]
                if (endpoint == null || p256dh == null || auth == null) null else Address(endpoint, p256dh, auth)
            }.distinctUntilChanged()

    suspend fun switch(on: Boolean) {
        data.edit { it[OFF] = !on }
    }

    suspend fun asked() {
        data.edit { it[ASKED] = true }
    }

    suspend fun keep(address: Address?) {
        data.edit {
            if (address == null) {
                it.remove(ENDPOINT)
                it.remove(P256DH)
                it.remove(AUTH)
            } else {
                it[ENDPOINT] = address.endpoint
                it[P256DH] = address.p256dh
                it[AUTH] = address.auth
            }
        }
    }

    companion object {
        fun open(context: Context) = PushStore(context.applicationContext.pushData)
    }
}

/** Once per app: a second one for the same file throws. */
private val Context.pushData by preferencesDataStore("push", ReplaceFileCorruptionHandler { emptyPreferences() })
