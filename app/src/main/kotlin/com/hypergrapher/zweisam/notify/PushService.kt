package com.hypergrapher.zweisam.notify

import com.hypergrapher.zweisam.App
import com.hypergrapher.zweisam.asr.Lang
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage

/** What `convex/pushSend.ts` sends. */
@Serializable
data class Payload(
    val title: String,
    val lang: String,
    val unread: Int,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Null if it is something else. */
        fun read(bytes: ByteArray): Payload? =
            try {
                json.decodeFromString<Payload>(bytes.decodeToString())
            } catch (_: IllegalArgumentException) {
                null
            }
    }
}

class PushService : PushService() {
    private val container get() = (application as App).container

    override fun onNewEndpoint(
        endpoint: PushEndpoint,
        instance: String,
    ) {
        val keys = endpoint.pubKeySet ?: return
        val address = Address(endpoint.url, keys.pubKey, keys.auth)
        container.scope.launch { container.push.arrived(address) }
    }

    override fun onMessage(
        message: PushMessage,
        instance: String,
    ) {
        if (!message.decrypted) return
        val payload = Payload.read(message.content) ?: return
        // Not while the conversation is on screen, and not for somebody who signed out.
        if (container.chatOnScreen || container.sessions.signedIn.value == null) return
        val lang = if (payload.lang == Lang.German.code) Lang.German else Lang.Turkish
        container.notifications.show(lang, payload.title, payload.unread)
    }

    override fun onRegistrationFailed(
        reason: FailedReason,
        instance: String,
    ) = container.push.failed()

    override fun onUnregistered(instance: String) {
        container.scope.launch { container.push.gone() }
    }
}
