package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.domain.habit.FakeHabitHistoryRepository
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.domain.reminder.FakeReminderRepository
import com.habitwork.app.domain.reminder.FakeReminderScheduler
import com.habitwork.app.domain.reminder.ReminderType
import com.habitwork.app.domain.repository.HabitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class HabitUseCasesTest {

    private val utc = ZoneId.of("UTC")
    private val nowInstant = Instant.parse("2026-05-10T09:00:00Z")
    private val time = FixedTimeProvider(nowInstant, utc)
    private val nowMillis = nowInstant.toEpochMilli()

    private class FakeHabitRepository : HabitRepository {
        val habits = linkedMapOf<Long, HabitEntity>()
        var nextId = 1L
        var insertResult: Long? = null

        override val allHabits: Flow<List<HabitEntity>> = MutableStateFlow(emptyList())

        override suspend fun getHabit(id: Long): HabitEntity? = habits[id]

        override suspend fun insertHabit(habit: HabitEntity): Long {
            val id = insertResult ?: nextId++
            if (id > 0) habits[id] = habit.copy(id = id)
            return id
        }

        override suspend fun updateHabit(habit: HabitEntity) {
            habits[habit.id] = habit
        }

        override suspend fun deleteHabit(id: Long) {
            habits.remove(id)
        }



        override suspend fun getAllHabitsSnapshot(): List<HabitEntity> = habits.values.toList()

    }

    private fun habit(
        id: Long = 5L,
        kind: HabitKind = HabitKind.ABSTINENCE,
        state: HabitState = HabitState.ACTIVE,
        startMillis: Long = Instant.parse("2026-05-07T12:00:00Z").toEpochMilli(),
        longestMillis: Long = 0L,
        relapseCount: Int = 0,
    ) = HabitEntity(
        id = id,
        name = "Test habit",
        kind = kind,
        state = state,
        streakStartEpochMillis = startMillis,
        currentStreakMillis = startMillis,
        longestStreakMillis = longestMillis,
        relapseCount = relapseCount,
    )

    private suspend fun seedReminder(
        repo: FakeReminderRepository,
        habitId: Long,
        hour: Int = 8,
        minute: Int = 30,
        enabled: Boolean = true,
    ): HabitReminderEntity {
        val id = repo.insertReminder(
            HabitReminderEntity(
                habitId = habitId,
                hour = hour,
                minute = minute,
                type = ReminderType.URGENT,
                enabled = enabled,
                snoozeMinutes = 10,
                createdAtEpochMillis = nowMillis,
            )
        )
        return repo.getReminder(id)!!
    }

    @Test
    fun addHabitUsesClockPersistsAndSchedulesCopyWithParsedId() = runTest {
        val repository = FakeHabitRepository().apply { nextId = 7L }
        val historyRepository = FakeHabitHistoryRepository()
        val reminderRepository = FakeReminderRepository()
        val scheduler = FakeReminderScheduler()
        val useCase = AddHabitUseCase(repository, historyRepository, reminderRepository, scheduler, time)

        val id = useCase("Read daily", HabitKind.ROUTINE, 8, 30)

        assertEquals(7L, id)
        val saved = repository.habits.getValue(7L)
        assertEquals("Read daily", saved.name)
        assertEquals(HabitKind.ROUTINE, saved.kind)
        assertEquals(HabitState.ACTIVE, saved.state)
        assertEquals(nowMillis, saved.streakStartEpochMillis)
        assertEquals(nowMillis, saved.currentStreakMillis)
        assertEquals(LocalDateTime.of(2026, 5, 10, 9, 0), saved.createdAt)

        val schedule = historyRepository.getSchedulesForHabit(7L).single()
        assertEquals(ScheduleKind.DAILY, schedule.kind)
        assertEquals(1, schedule.intervalDays)
        assertEquals("", schedule.weekdays)
        assertEquals("UTC", schedule.timezoneId)
        assertEquals(java.time.LocalDate.of(2026, 5, 10), schedule.effectiveFrom)
        assertNull(schedule.effectiveUntil)
        assertEquals(nowMillis, schedule.createdAtEpochMillis)

        val reminderEntity = reminderRepository.getRemindersForHabit(7L).single()
        assertEquals(8, reminderEntity.hour)
        assertEquals(30, reminderEntity.minute)
        assertEquals("", reminderEntity.weekdays)
        assertEquals(ReminderType.URGENT, reminderEntity.type)
        assertTrue(reminderEntity.enabled)
        assertEquals(10, reminderEntity.snoozeMinutes)
        assertEquals(nowMillis, reminderEntity.createdAtEpochMillis)

        assertEquals(1, scheduler.scheduled.size)
        val (scheduledReminder, scheduledName) = scheduler.scheduled.single()
        assertEquals(reminderEntity.id, scheduledReminder.id)
        assertEquals(7L, scheduledReminder.habitId)
        assertEquals("Read daily", scheduledName)
        assertTrue(scheduler.cancelled.isEmpty())
    }

    @Test
    fun addHabitWithoutAlarmCreatesNoReminder() = runTest {
        val repository = FakeHabitRepository().apply { nextId = 7L }
        val historyRepository = FakeHabitHistoryRepository()
        val reminderRepository = FakeReminderRepository()
        val scheduler = FakeReminderScheduler()
        val useCase = AddHabitUseCase(repository, historyRepository, reminderRepository, scheduler, time)

        useCase("No sugar", HabitKind.ABSTINENCE, null, null)

        assertTrue(reminderRepository.getAllRemindersSnapshot().isEmpty())
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun addHabitDoesNotScheduleWhenInsertFailsWithZeroId() = runTest {
        val repository = FakeHabitRepository().apply { insertResult = 0L }
        val historyRepository = FakeHabitHistoryRepository()
        val reminderRepository = FakeReminderRepository()
        val scheduler = FakeReminderScheduler()
        val useCase = AddHabitUseCase(repository, historyRepository, reminderRepository, scheduler, time)

        val id = useCase("No sugar", HabitKind.ABSTINENCE, 8, 30)

        assertEquals(0L, id)
        assertTrue(repository.habits.isEmpty())
        assertTrue(historyRepository.getSchedulesForHabit(0L).isEmpty())
        assertTrue(reminderRepository.getAllRemindersSnapshot().isEmpty())
        assertTrue(scheduler.scheduled.isEmpty())
        assertTrue(scheduler.cancelled.isEmpty())
    }

    @Test
    fun deleteHabitRemovesHabitAndCancelsAlarm() = runTest {
        val repository = FakeHabitRepository().apply { habits[3L] = habit(id = 3L) }
        val reminderRepository = FakeReminderRepository()
        val reminder = seedReminder(reminderRepository, habitId = 3L)
        val scheduler = FakeReminderScheduler()
        val useCase = DeleteHabitUseCase(repository, reminderRepository, scheduler)

        useCase(3L)

        assertNull(repository.getHabit(3L))
        assertEquals(listOf(reminder.id), scheduler.cancelled)
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun relapseHabitSetsRelapsedUpdatesLongestAndCancelsReminders() = runTest {
        val original = habit(id = 5L, state = HabitState.ACTIVE)
        val repository = FakeHabitRepository().apply { habits[5L] = original }
        val history = FakeHabitHistoryRepository()
        val reminderRepository = FakeReminderRepository()
        val reminder = seedReminder(reminderRepository, habitId = 5L)
        val scheduler = FakeReminderScheduler()
        val useCase = RelapseHabitUseCase(repository, history, reminderRepository, scheduler, time)

        val updated = useCase(original)

        assertEquals(HabitState.RELAPSED, updated.state)
        assertEquals(1, updated.relapseCount)
        assertEquals(0L, updated.currentStreakMillis)
        assertEquals(4L * 24 * 60 * 60 * 1000, updated.longestStreakMillis)
        assertEquals(updated, repository.habits[5L])
        assertEquals(listOf(reminder.id), scheduler.cancelled)
        assertTrue(scheduler.scheduled.isEmpty())

        val relapse = history.getRelapsesForHabit(5L).single()
        assertEquals(nowMillis, relapse.occurredAtEpochMillis)
        assertEquals(java.time.LocalDate.of(2026, 5, 10), relapse.localDate)
        assertEquals("UTC", relapse.timezoneId)
        assertNull(relapse.recoveredAtEpochMillis)
    }

    @Test
    fun relapseRejectsRoutineHabitAndWritesNoHistory() = runTest {
        val routine = habit(id = 5L, kind = HabitKind.ROUTINE, state = HabitState.ACTIVE)
        val repository = FakeHabitRepository().apply { habits[5L] = routine }
        val history = FakeHabitHistoryRepository()
        val reminderRepository = FakeReminderRepository()
        val reminder = seedReminder(reminderRepository, habitId = 5L)
        val scheduler = FakeReminderScheduler()
        val useCase = RelapseHabitUseCase(repository, history, reminderRepository, scheduler, time)

        var rejected = false
        try {
            useCase(routine)
        } catch (e: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)

        assertEquals(routine, repository.habits[5L])
        assertTrue(history.getRelapsesForHabit(5L).isEmpty())
        assertTrue(scheduler.scheduled.isEmpty())
        assertTrue(scheduler.cancelled.isEmpty())
        assertEquals(reminder, reminderRepository.getReminder(reminder.id))
    }

    @Test
    fun restartHabitSetsActiveWithClockStartAndSchedules() = runTest {
        val relapsed = habit(id = 5L, state = HabitState.RELAPSED, startMillis = 0L, relapseCount = 2)
        val repository = FakeHabitRepository().apply { habits[5L] = relapsed }
        val history = FakeHabitHistoryRepository()
        val reminderRepository = FakeReminderRepository()
        val reminder = seedReminder(reminderRepository, habitId = 5L)
        val scheduler = FakeReminderScheduler()
        val useCase = RestartHabitUseCase(repository, history, reminderRepository, scheduler, time)

        val updated = useCase(relapsed)

        assertEquals(HabitState.ACTIVE, updated.state)
        assertEquals(nowMillis, updated.streakStartEpochMillis)
        assertEquals(nowMillis, updated.currentStreakMillis)
        assertEquals(2, updated.relapseCount)
        assertEquals(updated, repository.habits[5L])
        assertEquals(1, scheduler.scheduled.size)
        assertEquals(reminder.id, scheduler.scheduled.single().first.id)
        assertEquals("Test habit", scheduler.scheduled.single().second)
        assertTrue(scheduler.cancelled.isEmpty())
    }

    @Test
    fun restartHabitMarksLatestOpenRelapseRecovered() = runTest {
        val relapsed = habit(id = 5L, state = HabitState.RELAPSED, startMillis = 0L, relapseCount = 1)
        val repository = FakeHabitRepository().apply { habits[5L] = relapsed }
        val history = FakeHabitHistoryRepository()
        val reminderRepository = FakeReminderRepository()
        seedReminder(reminderRepository, habitId = 5L)
        val openId = history.insertRelapse(
            com.habitwork.app.data.db.HabitRelapseEntity(
                habitId = 5L,
                occurredAtEpochMillis = nowMillis - 1000,
                localDate = java.time.LocalDate.of(2026, 5, 9),
                timezoneId = "UTC"
            )
        )
        val olderOpenId = history.insertRelapse(
            com.habitwork.app.data.db.HabitRelapseEntity(
                habitId = 5L,
                occurredAtEpochMillis = nowMillis - 2000,
                localDate = java.time.LocalDate.of(2026, 5, 8),
                timezoneId = "UTC"
            )
        )
        val scheduler = FakeReminderScheduler()
        val useCase = RestartHabitUseCase(repository, history, reminderRepository, scheduler, time)

        useCase(relapsed)

        val relapses = history.getRelapsesForHabit(5L)
        val open = relapses.first { it.id == openId }
        val older = relapses.first { it.id == olderOpenId }
        assertEquals(nowMillis, open.recoveredAtEpochMillis)
        assertNull(older.recoveredAtEpochMillis)
        assertFalse(relapses.isEmpty())
    }

    @Test
    fun restartRejectsRoutineHabit() = runTest {
        val routine = habit(id = 5L, kind = HabitKind.ROUTINE, state = HabitState.RELAPSED)
        val repository = FakeHabitRepository().apply { habits[5L] = routine }
        val history = FakeHabitHistoryRepository()
        val reminderRepository = FakeReminderRepository()
        val reminder = seedReminder(reminderRepository, habitId = 5L)
        val scheduler = FakeReminderScheduler()
        val useCase = RestartHabitUseCase(repository, history, reminderRepository, scheduler, time)

        var rejected = false
        try {
            useCase(routine)
        } catch (e: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
        assertTrue(scheduler.scheduled.isEmpty())
        assertEquals(reminder, reminderRepository.getReminder(reminder.id))
    }

    @Test
    fun updateHabitPersistsAndSchedules() = runTest {
        val original = habit(id = 5L)
        val repository = FakeHabitRepository().apply { habits[5L] = original }
        val reminderRepository = FakeReminderRepository()
        val reminder = seedReminder(reminderRepository, habitId = 5L)
        val scheduler = FakeReminderScheduler()
        val useCase = UpdateHabitUseCase(repository, reminderRepository, scheduler)

        val changed = original.copy(name = "Renamed")
        useCase(changed)

        assertEquals(changed, repository.habits[5L])
        assertEquals(1, scheduler.scheduled.size)
        assertEquals(reminder.id, scheduler.scheduled.single().first.id)
        assertEquals("Renamed", scheduler.scheduled.single().second)
        assertTrue(scheduler.cancelled.isEmpty())
    }

    @Test
    fun updateHabitCancelsDisabledReminder() = runTest {
        val original = habit(id = 5L)
        val repository = FakeHabitRepository().apply { habits[5L] = original }
        val reminderRepository = FakeReminderRepository()
        val reminder = seedReminder(reminderRepository, habitId = 5L, enabled = false)
        val scheduler = FakeReminderScheduler()
        val useCase = UpdateHabitUseCase(repository, reminderRepository, scheduler)

        useCase(original)

        assertEquals(listOf(reminder.id), scheduler.cancelled)
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun archiveHabitMarksArchivedStampsTimeAndCancelsReminders() = runTest {
        val original = habit(id = 5L)
        val repository = FakeHabitRepository().apply { habits[5L] = original }
        val reminderRepository = FakeReminderRepository()
        val reminder = seedReminder(reminderRepository, habitId = 5L)
        val scheduler = FakeReminderScheduler()
        val useCase = ArchiveHabitUseCase(repository, reminderRepository, scheduler, time)

        useCase(5L)

        val archived = repository.habits.getValue(5L)
        assertTrue(archived.archived)
        assertEquals(nowMillis, archived.archivedAtEpochMillis)
        assertEquals(listOf(reminder.id), scheduler.cancelled)
        assertTrue(scheduler.scheduled.isEmpty())

        // Archiving again is a no-op.
        useCase(5L)
        assertEquals(listOf(reminder.id), scheduler.cancelled)
        assertEquals(archived, repository.habits.getValue(5L))
    }

    @Test
    fun archiveHabitUnknownIdDoesNothing() = runTest {
        val repository = FakeHabitRepository()
        val reminderRepository = FakeReminderRepository()
        val scheduler = FakeReminderScheduler()
        val useCase = ArchiveHabitUseCase(repository, reminderRepository, scheduler, time)

        useCase(99L)

        assertTrue(repository.habits.isEmpty())
        assertTrue(scheduler.scheduled.isEmpty())
        assertTrue(scheduler.cancelled.isEmpty())
    }

    @Test
    fun restoreHabitClearsArchiveAndReschedulesEnabledReminders() = runTest {
        val original = habit(id = 5L).copy(archived = true, archivedAtEpochMillis = 1234L)
        val repository = FakeHabitRepository().apply { habits[5L] = original }
        val reminderRepository = FakeReminderRepository()
        val enabledReminder = seedReminder(reminderRepository, habitId = 5L, hour = 8)
        val disabledReminder = seedReminder(reminderRepository, habitId = 5L, hour = 9, enabled = false)
        val scheduler = FakeReminderScheduler()
        val useCase = RestoreHabitUseCase(repository, reminderRepository, scheduler)

        useCase(5L)

        val restored = repository.habits.getValue(5L)
        assertFalse(restored.archived)
        assertNull(restored.archivedAtEpochMillis)
        assertEquals(1, scheduler.scheduled.size)
        assertEquals(enabledReminder.id, scheduler.scheduled.single().first.id)
        assertEquals(original.name, scheduler.scheduled.single().second)
        assertEquals(listOf(disabledReminder.id), scheduler.cancelled)
    }
}
