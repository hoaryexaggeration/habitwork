package com.habitwork.app.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.data.db.ReminderStateEntity
import com.habitwork.app.data.repository.HabitRepository
import com.habitwork.app.data.repository.ReminderRepository
import com.habitwork.app.domain.reminder.toHabitReminder
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
class AndroidReminderSchedulerTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var habitRepository: HabitRepository
    private lateinit var reminderRepository: ReminderRepository
    private lateinit var scheduler: AndroidReminderScheduler
    private lateinit var alarmManager: AlarmManager
    private val nowInstant = Instant.parse("2026-05-10T09:00:00Z")
    private val time = FixedTimeProvider(nowInstant, ZoneId.of("UTC"))

    @Before
    fun setUp() {
        AppClock.provider = time
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        habitRepository = HabitRepository(db)
        reminderRepository = ReminderRepository(db)
        scheduler = AndroidReminderScheduler(context, reminderRepository, habitRepository, time)
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    }

    @After
    fun tearDown() {
        db.close()
        AppClock.reset()
    }

    private suspend fun insertHabit(
        name: String = "Read",
        state: HabitState = HabitState.ACTIVE,
    ): Long = habitRepository.insertHabit(
        HabitEntity(name = name, kind = HabitKind.ROUTINE, state = state)
    )

    private suspend fun insertReminder(
        habitId: Long,
        hour: Int,
        minute: Int,
        enabled: Boolean = true,
    ): Long = reminderRepository.insertReminder(
        HabitReminderEntity(
            habitId = habitId,
            hour = hour,
            minute = minute,
            enabled = enabled,
            createdAtEpochMillis = nowInstant.toEpochMilli(),
        )
    )

    @Test
    fun scheduleSetsOneMainAlarmAndReplacesIt() = runBlocking {
        val habitId = insertHabit()
        val reminderId = insertReminder(habitId, hour = 10, minute = 0)
        val reminder = reminderRepository.getReminder(reminderId)!!.toHabitReminder()

        scheduler.schedule(reminder, "Read")

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(Instant.parse("2026-05-10T10:00:00Z").toEpochMilli(), alarms.single().triggerAtTime)
        val saved = shadowOf(alarms.single().operation).savedIntent
        assertEquals(AlarmReceiver.REMINDER_ACTION, saved.action)
        assertEquals(reminderId, saved.getLongExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1))
        assertEquals("habitwork://reminder/$reminderId/main", saved.dataString)

        scheduler.schedule(reminder, "Read")
        assertEquals(1, shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun snoozeUsesDistinctIdentityAndCancelClearsEverything() = runBlocking {
        val habitId = insertHabit()
        val reminderId = insertReminder(habitId, hour = 10, minute = 0)
        val reminder = reminderRepository.getReminder(reminderId)!!.toHabitReminder()

        scheduler.schedule(reminder, "Read")
        scheduler.snooze(reminder, "Read", 5)

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(2, alarms.size)
        val main = alarms.first { shadowOf(it.operation).savedIntent.action == AlarmReceiver.REMINDER_ACTION }
        val snooze = alarms.first { shadowOf(it.operation).savedIntent.action == AlarmReceiver.REMINDER_SNOOZE_ACTION }
        assertNotEquals(main.operation, snooze.operation)
        assertEquals("habitwork://reminder/$reminderId/snooze", shadowOf(snooze.operation).savedIntent.dataString)
        assertEquals(nowInstant.toEpochMilli() + 5 * 60_000L, snooze.triggerAtTime)
        assertEquals(
            nowInstant.toEpochMilli() + 5 * 60_000L,
            reminderRepository.getState(reminderId)!!.snoozeUntilEpochMillis,
        )

        scheduler.cancel(reminderId)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
        assertNull(reminderRepository.getState(reminderId))
    }

    @Test
    fun dismissCancelsSnoozeAndSetsNextMainOccurrence() = runBlocking {
        val habitId = insertHabit()
        val reminderId = insertReminder(habitId, hour = 8, minute = 0)
        val reminder = reminderRepository.getReminder(reminderId)!!.toHabitReminder()

        scheduler.schedule(reminder, "Read")
        scheduler.snooze(reminder, "Read", 5)
        scheduler.dismiss(reminder, "Read")

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(AlarmReceiver.REMINDER_ACTION, shadowOf(alarms.single().operation).savedIntent.action)
        assertEquals(Instant.parse("2026-05-11T08:00:00Z").toEpochMilli(), alarms.single().triggerAtTime)
        assertNull(reminderRepository.getState(reminderId))
    }

    @Test
    fun rescheduleAllIsIdempotentAndCancelsDisabledOrRelapsedReminders() = runBlocking {
        val activeHabit = insertHabit(name = "Read", state = HabitState.ACTIVE)
        val relapsedHabit = insertHabit(name = "No sugar", state = HabitState.RELAPSED)
        val enabledId = insertReminder(activeHabit, hour = 10, minute = 0, enabled = true)
        val disabledId = insertReminder(activeHabit, hour = 11, minute = 0, enabled = false)
        val relapsedId = insertReminder(relapsedHabit, hour = 12, minute = 0, enabled = true)
        reminderRepository.upsertState(ReminderStateEntity(disabledId, snoozeUntilEpochMillis = 123L))
        reminderRepository.upsertState(ReminderStateEntity(relapsedId, snoozeUntilEpochMillis = 456L))

        scheduler.rescheduleAll()
        scheduler.rescheduleAll()

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        val saved = shadowOf(alarms.single().operation).savedIntent
        assertEquals(enabledId, saved.getLongExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1))
        assertEquals(Instant.parse("2026-05-10T10:00:00Z").toEpochMilli(), alarms.single().triggerAtTime)
        assertNull(reminderRepository.getState(disabledId))
        assertNull(reminderRepository.getState(relapsedId))
    }

    @Test
    fun rescheduleAllRestoresFutureSnoozeAndCancelsExpiredSnooze() = runBlocking {
        val habitId = insertHabit()
        val reminderId = insertReminder(habitId, hour = 10, minute = 0)
        val future = nowInstant.toEpochMilli() + 15 * 60_000L
        reminderRepository.upsertState(ReminderStateEntity(reminderId, snoozeUntilEpochMillis = future))

        scheduler.rescheduleAll()

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(2, alarms.size)
        val snooze = alarms.first { shadowOf(it.operation).savedIntent.action == AlarmReceiver.REMINDER_SNOOZE_ACTION }
        assertEquals(future, snooze.triggerAtTime)
        assertEquals(future, reminderRepository.getState(reminderId)!!.snoozeUntilEpochMillis)

        time.setInstant(Instant.parse("2026-05-10T10:30:00Z"))
        scheduler.rescheduleAll()
        val after = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, after.size)
        assertEquals(AlarmReceiver.REMINDER_ACTION, shadowOf(after.single().operation).savedIntent.action)
        assertNull(reminderRepository.getState(reminderId)!!.snoozeUntilEpochMillis)
    }

    @Test
    fun cancelOrphanIsSafeForMissingReminder() = runBlocking {
        scheduler.cancelOrphan(999L)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
    }
}
