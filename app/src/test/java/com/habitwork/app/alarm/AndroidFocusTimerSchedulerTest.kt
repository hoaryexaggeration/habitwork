package com.habitwork.app.alarm

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.ElapsedRealtimeProvider
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.domain.focus.FocusPhase
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionConfig
import com.habitwork.app.domain.focus.FocusSessionKind
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.focus.FocusTimerEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class AndroidFocusTimerSchedulerTest {

    private class FakeElapsed(var elapsed: Long = 10_000L, var boot: Int? = 7) : ElapsedRealtimeProvider {
        override fun elapsedRealtimeMillis(): Long = elapsed
        override fun bootCount(): Int? = boot
    }

    private lateinit var context: Context
    private lateinit var scheduler: AndroidFocusTimerScheduler
    private lateinit var alarmManager: AlarmManager
    private lateinit var notificationManager: NotificationManager
    private lateinit var elapsed: FakeElapsed
    private val time = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), ZoneId.of("UTC"))

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        elapsed = FakeElapsed()
        scheduler = AndroidFocusTimerScheduler(context, elapsed, time)
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    private fun countdown(seconds: Int = 60): FocusSession = FocusTimerEngine.start(
        config = FocusSessionConfig(FocusSessionKind.COUNTDOWN, seconds, 0, 1),
        nowWallMillis = time.nowMillis(),
        nowElapsedMillis = elapsed.elapsedRealtimeMillis(),
        bootCount = elapsed.bootCount(),
        timezoneId = "UTC",
    )

    private fun pomodoro(): FocusSession = FocusTimerEngine.start(
        config = FocusSessionConfig(FocusSessionKind.POMODORO, 10, 5, 2),
        nowWallMillis = time.nowMillis(),
        nowElapsedMillis = elapsed.elapsedRealtimeMillis(),
        bootCount = elapsed.bootCount(),
        timezoneId = "UTC",
    )

    private fun stopwatch(): FocusSession = FocusTimerEngine.start(
        config = FocusSessionConfig(FocusSessionKind.STOPWATCH, 0, 0, 1),
        nowWallMillis = time.nowMillis(),
        nowElapsedMillis = elapsed.elapsedRealtimeMillis(),
        bootCount = elapsed.bootCount(),
        timezoneId = "UTC",
    )

    @Test
    fun runningCountdownShowsOngoingNotificationAndSchedulesExactPhaseAlarm() = runBlocking {
        val session = countdown(60)

        scheduler.sync(session)

        assertNotNull(notificationManager.getNotificationChannel(FocusNotifications.CHANNEL_FOCUS))
        assertNotNull(notificationManager.getNotificationChannel(FocusNotifications.CHANNEL_FOCUS_ALERTS))
        val notification = shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID)
        assertNotNull(notification)
        assertEquals(FocusNotifications.CHANNEL_FOCUS, notification.channelId)
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        val text = notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        assertTrue(text.contains("Countdown"))
        assertTrue(text.contains("01:00") || text.contains("00:59"))

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(time.nowMillis() + 60_000L, alarms.single().triggerAtTime)
        val saved = shadowOf(alarms.single().operation).savedIntent
        assertEquals(FocusTimerReceiver.ACTION_FOCUS_PHASE_END, saved.action)
        assertEquals("habitwork://focus/phase_end", saved.dataString)

        scheduler.sync(session)
        assertEquals(1, shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun pausedSessionCancelsAlarmAndShowsPausedText() = runBlocking {
        val running = countdown(60)
        scheduler.sync(running)
        val paused = FocusTimerEngine.pause(running, time.nowMillis(), elapsed.elapsedRealtimeMillis(), elapsed.bootCount())

        scheduler.sync(paused)

        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
        val notification = shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID)
        assertNotNull(notification)
        val text = notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        assertTrue(text.contains("Paused"))
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
    }

    @Test
    fun stopwatchHasNoPhaseAlarm() = runBlocking {
        scheduler.sync(stopwatch())
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
        assertNotNull(shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID))
    }

    @Test
    fun completedSessionCancelsOngoingAndPostsHighImportanceAlert() = runBlocking {
        val running = countdown(60)
        scheduler.sync(running)
        val completed = FocusTimerEngine.complete(
            running,
            time.nowMillis() + 60_000L,
            elapsed.elapsedRealtimeMillis() + 60_000L,
            elapsed.bootCount(),
        )

        scheduler.sync(completed)

        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
        assertNull(shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID))
        val alert = shadowOf(notificationManager).getNotification(FocusNotifications.ALERT_ID)
        assertNotNull(alert)
        assertEquals(FocusNotifications.CHANNEL_FOCUS_ALERTS, alert.channelId)
        val title = alert.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        assertEquals("Focus session complete", title)
        val channel = notificationManager.getNotificationChannel(FocusNotifications.CHANNEL_FOCUS_ALERTS)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
    }

    @Test
    fun cancelledAndNullSessionsCancelOngoingAndAlarm() = runBlocking {
        val running = countdown(60)
        scheduler.sync(running)
        val cancelled = FocusTimerEngine.cancel(
            running,
            time.nowMillis(),
            elapsed.elapsedRealtimeMillis(),
            elapsed.bootCount(),
        )
        scheduler.sync(cancelled)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
        assertNull(shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID))
        assertNull(shadowOf(notificationManager).getNotification(FocusNotifications.ALERT_ID))

        scheduler.sync(running)
        assertNotNull(shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID))
        scheduler.sync(null)
        assertNull(shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID))
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
    }

    @Test
    fun phaseAlertShowsNextPhaseWithAgendaChannel() = runBlocking {
        val running = pomodoro()
        val breakSession = FocusTimerEngine.reconcile(
            running,
            time.nowMillis() + 10_000L,
            elapsed.elapsedRealtimeMillis() + 10_000L,
            elapsed.bootCount(),
        )
        assertEquals(FocusPhase.BREAK, breakSession.currentPhase)

        scheduler.notifyPhaseEnded(breakSession)

        val alert = shadowOf(notificationManager).getNotification(FocusNotifications.ALERT_ID)
        assertNotNull(alert)
        assertEquals(FocusNotifications.CHANNEL_FOCUS_ALERTS, alert.channelId)
        val title = alert.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        assertEquals("Break time", title)
    }

}
