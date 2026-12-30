package com.hypergrapher.zweisam.notify

import android.content.Context
import org.unifiedpush.android.connector.UnifiedPush

/** Signs the phone up with Google, the way Chrome does. */
interface Registrar {
    /** The answer comes to [PushService]. */
    fun register(key: String)

    fun unregister()
}

class UnifiedPushRegistrar(
    private val context: Context,
) : Registrar {
    override fun register(key: String) {
        // Always this app itself, never another push app on the phone, so there is nothing to choose.
        UnifiedPush.saveDistributor(context, context.packageName)
        UnifiedPush.register(context, vapid = key)
    }

    override fun unregister() = UnifiedPush.unregister(context)
}
