package com.habitwork.app.domain.usecase.reminder

import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitRecurrenceEntity
import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.domain.reminder.FakeReminderRepository
import com.habitwork.app.domain.reminder.FakeReminderScheduler
import com.habitwork.app.domain.reminder.HabitReminder
import com.habitwork.app.domain.reminder.ReminderType
import com.habitwork.app.domain.reminder.VibrationPreset
import com.habitwork.app.domain.repository.HabitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

class ReminderUseCasesTest {

    private val nowInstant = Instant.parse("2026-05-10T09:00:00Z")
    private val time = FixedTimeProvider(nowInstant, ZoneId.of("UTC"))
    private val nowMillis = nowInstant.toEpochMilli()

    private class FakeHabitRepository : HabitRepository {
        val habits = linkedMapOf<Long, HabitEntity>()
        override val allHabits: Flow<List<HabitEntity>> = MutableStateFlow(emptyList())
        override val allRecurrences: Flow<List<HabitRecurrenceEntity>> = MutableStateFlow(emptyList())
        override suspend fun getHabit(id: Long): HabitEntity? = habits[id]
        override suspend fun insertHabit(habit: HabitEntity): Long = habit.id
        override suspend fun updateHabit(habit: HabitEntity) {
            habits[habit.id] = habit
        }
        override suspend fun deleteHabit(id: Long) {
            habits.remove(id)
        }
        override suspend fun insertRecurrence(recurrence: HabitRecurrenceEntity) = Unit
        override suspend fun getRecurrencesForHabit(habitId: Long): List<HabitRecurrenceEntity> = emptyList()
        override suspend fun getAllHabitsSnapshot(): List<HabitEntity> = habits.values.toList()
        override suspend fun getAllRecurrencesSnapshot(): List<HabitRecurrenceEntity> = emptyList()
    }

    private fun habit(
        id: Long = 1L,
        name: String = "Read daily",
        kind: HabitKind = HabitKind.ROUTINE,
        state: HabitState = HabitState.ACTIVE,
    ) = HabitEntity(id = id, name = name, kind = kind, state = state)

    private fun setup(habit: HabitEntity = habit()): Triple<FakeReminderRepository, FakeHabitRepository, FakeReminderScheduler> {
        val habits = FakeHabitRepository().apply { habits[habit.id] = habit }
        return Triple(FakeReminderRepository(), habits, FakeReminderScheduler())
    }

    @Test
    fun addReminderValidatesPersistsAndSchedules() = runTest {
        val (repo, habits, scheduler) = setup()
        val useCase = AddReminderUseCase(repo, habits, scheduler, time)

        val id = useCase(
            habitId = 1L,
            hour = 7,
            minute = 30,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
            type = ReminderType.INFORMATIONAL,
            snoozeMinutes = 15,
            soundUri = "  ",
            vibration = VibrationPreset.LONG,
        )

        val saved = repo.getReminder(id)!!
        assertEquals(1L, saved.habitId)
        assertEquals(7, saved.hour)
        assertEquals(30, saved.minute)
        assertEquals("1,5", saved.weekdays)
        assertEquals(ReminderType.INFORMATIONAL, saved.type)
        assertEquals(15, saved.snoozeMinutes)
        assertEquals(null, saved.soundUri)
        assertEquals(VibrationPreset.LONG, saved.vibration)
        assertEquals(nowMillis, saved.createdAtEpochMillis)
        assertEquals(1, scheduler.scheduled.size)
        assertEquals(id, scheduler.scheduled.single().first.id)
        assertEquals("Read daily", scheduler.scheduled.single().second)
        assertTrue(scheduler.cancelled.isEmpty())
    }

    @Test
    fun addDisabledOrRelapsedReminderCancelsInsteadOfScheduling() = runTest {
        val (repo, habits, scheduler) = setup()
        val add = AddReminderUseCase(repo, habits, scheduler, time)

        val disabledId = add(habitId = 1L, hour = 8, minute = 0, enabled = false)
        assertEquals(listOf(disabledId), scheduler.cancelled)
        assertTrue(scheduler.scheduled.isEmpty())

        val (repo2, habits2, scheduler2) = setup(habit = habit(state = HabitState.RELAPSED))
        val add2 = AddReminderUseCase(repo2, habits2, scheduler2, time)
        val id = add2(habitId = 1L, hour = 8, minute = 0, enabled = true)
        assertEquals(listOf(id), scheduler2.cancelled)
        assertTrue(scheduler2.scheduled.isEmpty())
    }

    @Test
    fun addReminderRejectsInvalidValuesAndMissingHabit() = runTest {
        val (repo, habits, scheduler) = setup()
        val useCase = AddReminderUseCase(repo, habits, scheduler, time)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { useCase(99L, 8, 0) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { useCase(1L, 24, 0) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { useCase(1L, 8, 60) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { useCase(1L, 8, 0, snoozeMinutes = 0) }
        }
        assertTrue(repo.getAllRemindersSnapshot().isEmpty())
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun updateReminderCancelsOldAlarmThenSchedulesNew() = runTest {
        val (repo, habits, scheduler) = setup()
        val id = repo.insertReminder(
            HabitReminderEntity(
                habitId = 1L,
                hour = 8,
                minute = 0,
                createdAtEpochMillis = nowMillis,
            )
        )
        val useCase = UpdateReminderUseCase(repo, habits, scheduler)
        val updated = HabitReminder(
            id = id,
            habitId = 1L,
            hour = 9,
            minute = 15,
            weekdays = setOf(DayOfWeek.TUESDAY),
            type = ReminderType.INFORMATIONAL,
            snoozeMinutes = 5,
        )

        useCase(updated)

        assertEquals(listOf(id), scheduler.cancelled)
        assertEquals(listOf(id), scheduler.scheduled.map { it.first.id })
        assertEquals(9, scheduler.scheduled.single().first.hour)
        assertEquals(15, scheduler.scheduled.single().first.minute)
        assertEquals(9, repo.getReminder(id)!!.hour)
        assertEquals("2", repo.getReminder(id)!!.weekdays)
    }

    @Test
    fun updateDisabledReminderOnlyCancels() = runTest {
        val (repo, habits, scheduler) = setup()
        val id = repo.insertReminder(
            HabitReminderEntity(habitId = 1L, hour = 8, minute = 0, createdAtEpochMillis = nowMillis)
        )
        val useCase = UpdateReminderUseCase(repo, habits, scheduler)

        val updated = HabitReminder(id = id, habitId = 1L, hour = 8, minute = 0, enabled = false)
        useCase(updated)

        assertEquals(listOf(id), scheduler.cancelled)
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun deleteReminderCancelsAndRemovesRow() = runTest {
        val (repo, _, scheduler) = setup()
        val id = repo.insertReminder(
            HabitReminderEntity(habitId = 1L, hour = 8, minute = 0, createdAtEpochMillis = nowMillis)
        )
        val useCase = DeleteReminderUseCase(repo, scheduler)

        useCase(id)

        assertEquals(listOf(id), scheduler.cancelled)
        assertEquals(null, repo.getReminder(id))
    }

    @Test
    fun toggleReminderOnSchedulesAndOffCancels() = runTest {
        val (repo, habits, scheduler) = setup()
        val id = repo.insertReminder(
            HabitReminderEntity(habitId = 1L, hour = 8, minute = 0, enabled = false, createdAtEpochMillis = nowMillis)
        )
        val useCase = ToggleReminderUseCase(repo, habits, scheduler)

        useCase(id, true)
        assertEquals(listOf(id), scheduler.cancelled)
        assertEquals(listOf(id), scheduler.scheduled.map { it.first.id })
        assertEquals(true, repo.getReminder(id)!!.enabled)

        useCase(id, false)
        assertEquals(false, repo.getReminder(id)!!.enabled)
        assertEquals(2, scheduler.cancelled.size)
    }

    @Test
    fun toggleMissingReminderRejects() = runTest {
        val (repo, habits, scheduler) = setup()
        val useCase = ToggleReminderUseCase(repo, habits, scheduler)
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { useCase(99L, true) }
        }
    }
}
