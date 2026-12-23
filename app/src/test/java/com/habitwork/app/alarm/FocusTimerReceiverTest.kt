package com.habitwork.app.alarm

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.AppContainer
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.ElapsedRealtimeProvider
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.domain.focus.FocusPhase
import com.habitwork.app.domain.focus.FocusSessionConfig
import com.habitwork.app.domain.focus.FocusSessionKind
import com.habitwork.app.domain.focus.FocusSessionStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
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
class FocusTimerReceiverTest {

    private class FakeElapsed(var elapsed: Long = 10_000L, var boot: Int? = 7) : ElapsedRealtimeProvider {
        override fun elapsedRealtimeMillis(): Long = elapsed
        override fun bootCount(): Int? = boot
        fun advance(ms: Long) { elapsed += ms }
    }

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var elapsed: FakeElapsed
    private val time = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), ZoneId.of("UTC"))
    private lateinit var container: AppContainer
    private lateinit var alarmManager: AlarmManager
    private lateinit var notificationManager: NotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        elapsed = FakeElapsed()
        container = AppContainer(context, db, time, elapsed)
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun advance(ms: Long) {
        elapsed.advance(ms)
        time.setInstant(time.nowInstant().plusMillis(ms))
    }

    private fun config(kind: FocusSessionKind, focusSeconds: Int, breakSeconds: Int = 0, rounds: Int = 1) =
        FocusSessionConfig(kind, focusSeconds, breakSeconds, rounds)

    @Test
    fun phaseEndAlarmAdvancesPomodoroShowsAlertAndSchedulesNextPhase() = runBlocking {
        container.startFocusSessionUseCase(config(FocusSessionKind.POMODORO, 10, 5, 2))
        advance(10_000L)

        FocusTimerReceiver.handle(container)

        val breakSession = container.focusRepository.getActiveSessionSnapshot()!!
        assertEquals(FocusPhase.BREAK, breakSession.currentPhase)
        assertEquals(1, breakSession.currentRound)
        assertEquals(FocusSessionStatus.RUNNING, breakSession.status)
        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(time.nowMillis() + 5_000L, alarms.single().triggerAtTime)
        val alert = shadowOf(notificationManager).getNotification(FocusNotifications.ALERT_ID)
        assertNotNull(alert)
        assertEquals("Break time", alert.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertNotNull(shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID))

        advance(5_000L)
        FocusTimerReceiver.handle(container)
        val focusSession = container.focusRepository.getActiveSessionSnapshot()!!
        assertEquals(FocusPhase.FOCUS, focusSession.currentPhase)
        assertEquals(2, focusSession.currentRound)
        assertEquals(
            time.nowMillis() + 10_000L,
            shadowOf(alarmManager).scheduledAlarms.single().triggerAtTime,
        )
    }

    @Test
    fun phaseEndAlarmCompletesCountdownAndPostsCompletionAlert() = runBlocking {
        container.startFocusSessionUseCase(config(FocusSessionKind.COUNTDOWN, 60))
        advance(60_000L)

        FocusTimerReceiver.handle(container)

        assertNull(container.focusRepository.getActiveSessionSnapshot())
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
        assertNull(shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID))
        val alert = shadowOf(notificationManager).getNotification(FocusNotifications.ALERT_ID)
        assertNotNull(alert)
        assertEquals("Focus session complete", alert.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        val completed = container.focusRepository.getAllSessionsSnapshot().single()
        assertEquals(FocusSessionStatus.COMPLETED, completed.status)
    }

    @Test
    fun earlyAlarmKeepsPhaseAndReschedulesRemainingTime() = runBlocking {
        container.startFocusSessionUseCase(config(FocusSessionKind.COUNTDOWN, 60))
        advance(20_000L)

        FocusTimerReceiver.handle(container)

        val active = container.focusRepository.getActiveSessionSnapshot()!!
        assertEquals(FocusSessionStatus.RUNNING, active.status)
        assertEquals(20_000L, active.phaseElapsedMillis)
        assertEquals(
            time.nowMillis() + 40_000L,
            shadowOf(alarmManager).scheduledAlarms.single().triggerAtTime,
        )
        assertNull(shadowOf(notificationManager).getNotification(FocusNotifications.ALERT_ID))
    }

    @Test
    fun timeChangeReschedulesAlarmFromMonotonicRemainingTime() = runBlocking {
        container.startFocusSessionUseCase(config(FocusSessionKind.COUNTDOWN, 60))
        // Wall clock jumps forward one hour, monotonic time moves only 20 seconds.
        advance(20_000L)
        time.setInstant(time.nowInstant().plusSeconds(3_600))
        val beforeWall = time.nowMillis()

        BootReceiver.rescheduleAll(container)

        val active = container.focusRepository.getActiveSessionSnapshot()!!
        assertEquals(FocusSessionStatus.RUNNING, active.status)
        assertEquals(20_000L, active.phaseElapsedMillis)
        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(beforeWall + 40_000L, alarms.single().triggerAtTime)
    }

    @Test
    fun bootChangePausesSessionCancelsAlarmAndShowsPausedNotification() = runBlocking {
        container.startFocusSessionUseCase(config(FocusSessionKind.COUNTDOWN, 60))
        advance(25_000L)
        // The app saves a monotonic checkpoint when it goes to the background.
        container.recoverFocusSessionUseCase()
        elapsed.boot = 8
        elapsed.advance(500_000L)

        BootReceiver.rescheduleAll(container)

        val active = container.focusRepository.getActiveSessionSnapshot()!!
        assertEquals(FocusSessionStatus.PAUSED, active.status)
        assertTrue(active.pausedAfterReboot)
        assertEquals(25_000L, active.phaseElapsedMillis)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
        val ongoing = shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID)
        assertNotNull(ongoing)
        val text = ongoing.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        assertTrue(text.contains("Paused"))
    }

    @Test
    fun noActiveSessionCancelsStaleNotificationAndAlarm() = runBlocking {
        container.startFocusSessionUseCase(config(FocusSessionKind.COUNTDOWN, 60))
        val cancelled = container.cancelFocusSessionUseCase()
        assertEquals(FocusSessionStatus.CANCELLED, cancelled.status)

        FocusTimerReceiver.handle(container)

        assertNull(shadowOf(notificationManager).getNotification(FocusNotifications.ONGOING_ID))
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
    }
}
