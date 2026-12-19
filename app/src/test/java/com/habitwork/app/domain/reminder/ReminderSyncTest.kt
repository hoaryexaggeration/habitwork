package com.habitwork.app.domain.reminder

import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.HabitState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderSyncTest {

    private fun reminder(id: Long, habitId: Long, enabled: Boolean = true) = HabitReminderEntity(
        id = id,
        habitId = habitId,
        hour = 8,
        minute = 0,
        enabled = enabled,
        createdAtEpochMillis = 1L,
    )

    @Test
    fun activeHabitSchedulesEnabledAndCancelsDisabledReminders() = runTest {
        val habit = HabitEntity(id = 1L, name = "Read", kind = HabitKind.ROUTINE, state = HabitState.ACTIVE)
        val scheduler = FakeReminderScheduler()

        syncHabitReminders(
            habit = habit,
            reminders = listOf(reminder(10L, 1L), reminder(11L, 1L, enabled = false)),
            scheduler = scheduler,
        )

        assertEquals(listOf(10L), scheduler.scheduled.map { it.first.id })
        assertEquals(listOf(11L), scheduler.cancelled)
    }

    @Test
    fun relapsedHabitCancelsAllReminders() = runTest {
        val habit = HabitEntity(id = 1L, name = "No sugar", kind = HabitKind.ABSTINENCE, state = HabitState.RELAPSED)
        val scheduler = FakeReminderScheduler()

        syncHabitReminders(
            habit = habit,
            reminders = listOf(reminder(10L, 1L), reminder(11L, 1L)),
            scheduler = scheduler,
        )

        assertTrue(scheduler.scheduled.isEmpty())
        assertEquals(listOf(10L, 11L), scheduler.cancelled)
    }
}
