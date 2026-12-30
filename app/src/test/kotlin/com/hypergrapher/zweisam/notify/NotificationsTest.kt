package com.hypergrapher.zweisam.notify

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hypergrapher.zweisam.asr.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class NotificationsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = shadowOf(context.getSystemService(NotificationManager::class.java))

    @Test
    fun `what the server sends is read, and something else is not`() {
        val sent = """{"title":"Yeni mesaj","lang":"tr","unread":3}"""
        assertEquals(Payload("Yeni mesaj", "tr", 3), Payload.read(sent.toByteArray()))
        assertNull(Payload.read("hello".toByteArray()))
    }

    @Test
    fun `there is one notification, with the title and how many`() {
        val notifications = Notifications(context)
        notifications.show(Lang.Turkish, "Yeni mesaj", 1)
        notifications.show(Lang.Turkish, "Yeni mesaj", 2)

        val shown = manager.allNotifications.single()
        assertEquals("Yeni mesaj", shown.extras.getString(Notification.EXTRA_TITLE))
        assertNull(shown.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(2, shown.number)

        notifications.cancel()
        assertEquals(0, manager.allNotifications.size)
    }
}
