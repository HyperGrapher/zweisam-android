package com.hypergrapher.zweisam.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.hypergrapher.zweisam.MainActivity
import com.hypergrapher.zweisam.R
import com.hypergrapher.zweisam.asr.Lang
import com.hypergrapher.zweisam.text.copyFor

const val CHANNEL = "messages"

/** Always the same, so there is one notification and not a pile. */
private const val ID = 1

/** Set on the intent of a tap, so the app shows the conversation, wherever it was. */
const val OPEN_CHAT = "open-chat"

/** The one notification. Never who wrote, and never what. */
class Notifications(
    private val context: Context,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** False if they are off in the phone's settings, for the app or for this kind. */
    fun allowed(): Boolean =
        manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    /** From Android 13 on the app has to ask first. */
    fun needsPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    /** Also renames it, if the language changed. */
    fun channel(lang: Lang) =
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, copyFor(lang).channelName, NotificationManager.IMPORTANCE_HIGH),
        )

    fun show(
        lang: Lang,
        title: String,
        unread: Int,
    ) {
        channel(lang)
        val tap =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(OPEN_CHAT, true),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        manager.notify(
            ID,
            Notification
                .Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setNumber(unread)
                .setContentIntent(tap)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_MESSAGE)
                .build(),
        )
    }

    fun cancel() = manager.cancel(ID)
}
