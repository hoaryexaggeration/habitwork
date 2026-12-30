package com.habitwork.app.alarm

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.MainActivity
import com.habitwork.app.TestApplication
import com.habitwork.app.domain.social.NudgeNotificationPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class NudgeNotificationsTest {

    private lateinit var context: Context
    private lateinit var manager: NotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    @Test
    fun channelIsCreatedWithExpectedSettings() {
        NudgeNotifications.ensureChannel(context)

        val channel = manager.getNotificationChannel(NudgeNotifications.CHANNEL_NUDGES)
        assertNotNull(channel)
        assertEquals("social_nudges", channel.id)
        assertEquals("Social nudges", channel.name)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
    }

    @Test
    fun openIntentTargetsMainActivityAndOpensNudges() {
        val intent = NudgeNotifications.openNudgesIntent(context)

        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertTrue(intent.getBooleanExtra(NudgeNotifications.EXTRA_OPEN_SOCIAL_NUDGES, false))
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0)
    }

    @Test
    fun notificationUsesNudgeChannelTextAndTapIntent() {
        val plan = NudgeNotificationPlan(
            title = "@bob_2 nudged you",
            text = "7-day walk",
            nudgeIds = listOf("n1"),
        )

        val notification = NudgeNotifications.buildNotification(context, plan)

        assertEquals(NudgeNotifications.CHANNEL_NUDGES, notification.channelId)
        assertEquals("@bob_2 nudged you", notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("7-day walk", notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertTrue(notification.flags and Notification.FLAG_AUTO_CANCEL != 0)
        val contentIntent = notification.contentIntent
        assertNotNull(contentIntent)
        val saved = shadowOf(contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, saved.component?.className)
        assertTrue(saved.getBooleanExtra(NudgeNotifications.EXTRA_OPEN_SOCIAL_NUDGES, false))
    }

    @Test
    fun showPostsNotification() {
        val plan = NudgeNotificationPlan(
            title = "@bob_2 nudged you",
            text = "7-day walk",
            nudgeIds = listOf("n1"),
        )

        NudgeNotifications.show(context, plan)

        val posted = shadowOf(manager).getNotification(NudgeNotifications.NOTIFICATION_ID)
        assertNotNull(posted)
        assertEquals(
            "@bob_2 nudged you",
            posted.extras.getCharSequence(Notification.EXTRA_TITLE).toString(),
        )
    }
}
