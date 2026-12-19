package com.habitwork.app.data.repository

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
import com.habitwork.app.data.db.ReminderStateEntity
import com.habitwork.app.domain.reminder.ReminderType
import com.habitwork.app.domain.reminder.VibrationPreset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class ReminderRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: ReminderRepository
    private lateinit var habitRepository: HabitRepository

    @Before
    fun setUp() {
        AppClock.provider = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), ZoneId.of("UTC"))
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ReminderRepository(db)
        habitRepository = HabitRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
        AppClock.reset()
    }

    private suspend fun insertHabit(name: String = "Test habit"): Long =
        habitRepository.insertHabit(HabitEntity(name = name, kind = HabitKind.ROUTINE))

    @Test
    fun reminderCrudAndStateRoundTrip() = runBlocking {
        val habitId = insertHabit()
        val reminder = HabitReminderEntity(
            habitId = habitId,
            hour = 7,
            minute = 15,
            weekdays = "1,3,5",
            type = ReminderType.INFORMATIONAL,
            enabled = true,
            snoozeMinutes = 10,
            soundUri = "content://settings/system/alarm_alert",
            vibration = VibrationPreset.LONG,
            createdAtEpochMillis = 1_780_000_000_000L,
        )
        val id = repository.insertReminder(reminder)
        assertTrue(id > 0)

        val saved = repository.getReminder(id)!!
        assertEquals(habitId, saved.habitId)
        assertEquals(7, saved.hour)
        assertEquals(15, saved.minute)
        assertEquals("1,3,5", saved.weekdays)
        assertEquals(ReminderType.INFORMATIONAL, saved.type)
        assertEquals(10, saved.snoozeMinutes)
        assertEquals("content://settings/system/alarm_alert", saved.soundUri)
        assertEquals(VibrationPreset.LONG, saved.vibration)
        assertEquals(listOf(id), repository.getRemindersForHabit(habitId).map { it.id })
        assertEquals(listOf(id), repository.observeRemindersForHabit(habitId).first().map { it.id })
        assertEquals(1, repository.allReminders.first().size)

        val state = ReminderStateEntity(
            reminderId = id,
            snoozeUntilEpochMillis = 1_780_000_600_000L,
            lastTriggeredAtEpochMillis = 1_780_000_000_000L,
        )
        repository.upsertState(state)
        assertEquals(state, repository.getState(id))
        assertEquals(1, repository.getAllStates().size)

        repository.updateReminder(saved.copy(enabled = false, hour = 8))
        val updated = repository.getReminder(id)!!
        assertEquals(false, updated.enabled)
        assertEquals(8, updated.hour)

        assertEquals(1, repository.deleteReminder(id))
        assertNull(repository.getReminder(id))
        assertNull(repository.getState(id))
        assertTrue(repository.getRemindersForHabit(habitId).isEmpty())
    }

    @Test
    fun deletingHabitCascadesToRemindersAndState() = runBlocking {
        val habitId = insertHabit()
        val reminderId = repository.insertReminder(
            HabitReminderEntity(
                habitId = habitId,
                hour = 6,
                minute = 0,
                createdAtEpochMillis = 1_780_000_000_000L,
            )
        )
        repository.upsertState(
            ReminderStateEntity(
                reminderId = reminderId,
                snoozeUntilEpochMillis = 1_780_000_600_000L,
                lastTriggeredAtEpochMillis = 1_780_000_000_000L,
            )
        )

        habitRepository.deleteHabit(habitId)

        assertTrue(repository.getAllRemindersSnapshot().isEmpty())
        assertNull(repository.getState(reminderId))
    }

    @Test
    fun deleteOrphanStatesIsSafeWithCascade() = runBlocking {
        val habitId = insertHabit()
        val reminderId = repository.insertReminder(
            HabitReminderEntity(
                habitId = habitId,
                hour = 6,
                minute = 0,
                createdAtEpochMillis = 1_780_000_000_000L,
            )
        )
        repository.upsertState(ReminderStateEntity(reminderId = reminderId))
        assertEquals(0, repository.deleteOrphanStates())

        db.openHelper.writableDatabase.execSQL("DELETE FROM habit_reminders")
        assertTrue(repository.getAllStates().isEmpty())
        assertEquals(0, repository.deleteOrphanStates())
    }
}
