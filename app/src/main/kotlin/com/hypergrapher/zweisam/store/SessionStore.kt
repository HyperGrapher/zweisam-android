package com.hypergrapher.zweisam.store

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import com.hypergrapher.zweisam.Person
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** One signing in. Not a data class: signing in again is a new one, also for the same person. */
class SignedIn(
    val person: Person,
)

/** What keeps the session unreadable on the phone. */
interface Seal {
    fun close(text: String): String

    /** Throws if the key is gone or doesn't fit. */
    fun open(sealed: String): String
}

private const val TRIES = 3
private const val TRY_AGAIN_MS = 300L

/** There is no key under the name. */
class KeyGone : GeneralSecurityException()

/**
 * Who is signed in, and the session. Two lines in one file, so that one never exists without the other: the person as
 * it is, and the session sealed. Whoever has a session is signed in, also without a network.
 *
 * [forget] deletes everything else that is private, before the session goes.
 */
class SessionStore(
    folder: File,
    private val seal: Seal,
    private val forget: () -> Unit,
) {
    private val file = AtomicFile(File(folder, "session"))
    private val mutex = Mutex()
    private var session: String? = null
    private val state = MutableStateFlow(lines()?.let { SignedIn(it.first) })

    val signedIn: StateFlow<SignedIn?> = state.asStateFlow()

    suspend fun signIn(
        person: Person,
        session: String,
    ) = locked {
        save(person, session)
        state.value = SignedIn(person)
    }

    /** Some phones lose their keys with an update. Then there is nothing left but to sign in again. */
    suspend fun read(): String? =
        locked {
            if (state.value == null) return@locked null
            session ?: opened()?.also { session = it } ?: run {
                clear()
                null
            }
        }

    /**
     * The key store of older phones can fail once and work a moment later, and signing out would lose what was not
     * sent. So it is asked three times, unless it says that the key is gone or doesn't fit.
     */
    private fun opened(): String? {
        repeat(TRIES) { attempt ->
            if (attempt > 0) Thread.sleep(TRY_AGAIN_MS)
            try {
                lines()?.let { return seal.open(it.second) }
            } catch (_: AEADBadTagException) {
                return null
            } catch (_: KeyPermanentlyInvalidatedException) {
                return null
            } catch (_: KeyGone) {
                return null
            } catch (_: Exception) {
                // Once more.
            }
        }
        return null
    }

    /** A renewed session. Not if somebody signed out, or in again, while it was on its way. */
    suspend fun renew(
        old: String,
        new: String,
    ) = locked {
        val now = state.value
        if (now != null && session == old) save(now.person, new)
    }

    /** The web app doesn't know [old] any more. */
    suspend fun end(old: String) = locked { if (session == old) clear() }

    suspend fun signOut() = locked { clear() }

    private fun clear() {
        forget()
        file.delete()
        session = null
        state.value = null
    }

    private fun save(
        person: Person,
        new: String,
    ) {
        val text = "${person.id}\n${seal.close(new)}"
        val stream = file.startWrite()
        try {
            stream.write(text.toByteArray())
            file.finishWrite(stream)
        } catch (e: IOException) {
            file.failWrite(stream)
            throw e
        }
        session = new
    }

    private fun lines(): Pair<Person, String>? {
        val lines =
            try {
                file.readFully().decodeToString().lines()
            } catch (_: IOException) {
                return null
            }
        val person = Person.entries.find { it.id == lines[0] } ?: return null
        return lines.getOrNull(1)?.let { person to it }
    }

    private suspend fun <T> locked(block: () -> T): T = withContext(Dispatchers.IO) { mutex.withLock { block() } }
}

/** AES with a key that never leaves the phone's own key store. */
class KeystoreSeal : Seal {
    override fun close(text: String): String {
        val cipher = Cipher.getInstance(AES).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }

    override fun open(sealed: String): String {
        val bytes = Base64.decode(sealed, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(AES)
        // Never a new key here: it could not open this.
        cipher.init(Cipher.DECRYPT_MODE, existing() ?: throw KeyGone(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        return cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
    }

    private fun existing(): SecretKey? =
        KeyStore.getInstance(STORE).apply { load(null) }.getKey(NAME, null) as? SecretKey

    private fun key(): SecretKey {
        existing()?.let { return it }
        val spec =
            KeyGenParameterSpec
                .Builder(NAME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).run {
            init(spec)
            generateKey()
        }
    }

    private companion object {
        const val STORE = "AndroidKeyStore"
        const val NAME = "session"
        const val AES = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
