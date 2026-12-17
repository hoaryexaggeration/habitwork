package com.habitwork.app.data.repository

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitCompletionEntity
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitRelapseEntity
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.HabitStreakSnapshotEntity
import com.habitwork.app.data.db.StreakFreezeEntity
import com.habitwork.app.domain.habit.CompletionSource
import com.habitwork.app.domain.habit.FreezeReason
import com.habitwork.app.domain.habit.ScheduleKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class HabitHistoryRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: HabitHistoryRepository
    private lateinit var habitRepository: HabitRepository
    private var originalProvider: TimeProvider? = null
    private val utc = ZoneId.of("UTC")

    @Before
    fun setUp() {
        originalProvider = AppClock.provider
        AppClock.provider = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), utc)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = HabitHistoryRepository(db)
        habitRepository = HabitRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
        originalProvider?.let { AppClock.provider = it }
    }

    private suspend fun insertHabit(name: String = "Test habit"): Long =
        habitRepository.insertHabit(HabitEntity(name = name, kind = HabitKind.ROUTINE))

    @Test
    fun scheduleCrudAndDateRoundTrip() = runBlocking {
        val habitId = insertHabit()
        val id = repository.insertSchedule(
            HabitScheduleEntity(
                habitId = habitId,
                kind = ScheduleKind.WEEKDAYS,
                weekdays = "1,3,5",
                timezoneId = "Europe/Berlin",
                effectiveFrom = LocalDate.of(2026, 5, 11),
                effectiveUntil = LocalDate.of(2026, 6, 30),
                createdAtEpochMillis = 1_780_000_000_000L,
            )
        )
        assertTrue(id > 0)

        val saved = repository.getSchedule(id)
        assertNotNull(saved)
        assertEquals(habitId, saved!!.habitId)
        assertEquals(ScheduleKind.WEEKDAYS, saved.kind)
        assertEquals("1,3,5", saved.weekdays)
        assertEquals("Europe/Berlin", saved.timezoneId)
        assertEquals(LocalDate.of(2026, 5, 11), saved.effectiveFrom)
        assertEquals(LocalDate.of(2026, 6, 30), saved.effectiveUntil)
        assertEquals(listOf(id), repository.getSchedulesForHabit(habitId).map { it.id })
        assertEquals(1, repository.allSchedules.first().size)

        val changed = saved.copy(weekdays = "1,3", effectiveUntil = null)
        repository.updateSchedule(changed)
        assertEquals("1,3", repository.getSchedule(id)!!.weekdays)
        assertNull(repository.getSchedule(id)!!.effectiveUntil)

        repository.deleteSchedule(id)
        assertNull(repository.getSchedule(id))
        assertTrue(repository.getSchedulesForHabit(habitId).isEmpty())
    }

    @Test
    fun completionInsertRejectsDuplicateAndUndoDeletesRow() = runBlocking {
        val habitId = insertHabit()
        val date = LocalDate.of(2026, 5, 10)
        val completion = HabitCompletionEntity(
            habitId = habitId,
            scheduledLocalDate = date,
            completedAtEpochMillis = 1_780_000_000_000L,
            timezoneId = "UTC",
            note = "done",
        )
        val id = repository.insertCompletion(completion)
        assertTrue(id > 0)

        val saved = repository.getCompletion(habitId, date)
        assertEquals(id, saved!!.id)
        assertEquals(CompletionSource.MANUAL, saved.source)
        assertEquals("done", saved.note)
        assertEquals(1, repository.getCompletionsForHabit(habitId).size)
        assertEquals(1, repository.allCompletions.first().size)

        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { repository.insertCompletion(completion.copy(note = "duplicate")) }
        }
        assertEquals(1, repository.getCompletionsForHabit(habitId).size)

        assertEquals(1, repository.deleteCompletion(habitId, date))
        assertEquals(0, repository.deleteCompletion(habitId, date))
        assertNull(repository.getCompletion(habitId, date))
    }

    @Test
    fun relapseInsertUpdateRecoveryAndDelete() = runBlocking {
        val habitId = insertHabit()
        val id = repository.insertRelapse(
            HabitRelapseEntity(
                habitId = habitId,
                occurredAtEpochMillis = 1_780_000_000_000L,
                localDate = LocalDate.of(2026, 5, 10),
                timezoneId = "UTC",
                note = "evening",
            )
        )
        assertTrue(id > 0)

        val saved = repository.getRelapsesForHabit(habitId).single()
        assertNull(saved.recoveredAtEpochMillis)
        assertEquals("evening", saved.note)
        assertEquals(1, repository.allRelapses.first().size)

        repository.updateRelapse(saved.copy(recoveredAtEpochMillis = 1_780_100_000_000L))
        assertEquals(1_780_100_000_000L, repository.getRelapsesForHabit(habitId).single().recoveredAtEpochMillis)

        repository.deleteRelapse(id)
        assertTrue(repository.getRelapsesForHabit(habitId).isEmpty())
    }

    @Test
    fun freezeInsertRejectsDuplicateAndDeleteRemovesRow() = runBlocking {
        val habitId = insertHabit()
        val date = LocalDate.of(2026, 5, 9)
        val freeze = StreakFreezeEntity(
            habitId = habitId,
            localDate = date,
            reason = FreezeReason.TRAVEL,
            note = "trip",
            createdAtEpochMillis = 1_780_000_000_000L,
        )
        assertTrue(repository.insertFreeze(freeze) > 0)
        assertEquals(FreezeReason.TRAVEL, repository.getFreeze(habitId, date)!!.reason)
        assertEquals(1, repository.allFreezes.first().size)

        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { repository.insertFreeze(freeze.copy(reason = FreezeReason.REST)) }
        }
        assertEquals(1, repository.getFreezesForHabit(habitId).size)

        assertEquals(1, repository.deleteFreeze(habitId, date))
        assertNull(repository.getFreeze(habitId, date))
    }

    @Test
    fun snapshotUpsertsSingleCacheRowPerHabit() = runBlocking {
        val habitId = insertHabit()
        val first = HabitStreakSnapshotEntity(
            habitId = habitId,
            currentStreakDays = 2,
            longestStreakDays = 5,
            lastComputedForDay = LocalDate.of(2026, 5, 10),
            computedAtEpochMillis = 1_780_000_000_000L,
        )
        repository.upsertSnapshot(first)
        assertEquals(5, repository.getSnapshot(habitId)!!.longestStreakDays)

        repository.upsertSnapshot(
            first.copy(
                currentStreakDays = 3,
                lastComputedForDay = LocalDate.of(2026, 5, 11),
                computedAtEpochMillis = 1_780_100_000_000L,
            )
        )
        val updated = repository.getSnapshot(habitId)!!
        assertEquals(3, updated.currentStreakDays)
        assertEquals(LocalDate.of(2026, 5, 11), updated.lastComputedForDay)

        repository.deleteSnapshot(habitId)
        assertNull(repository.getSnapshot(habitId))
    }

    @Test
    fun deletingHabitCascadesToAllHistoryTables() = runBlocking {
        val habitId = insertHabit()
        val date = LocalDate.of(2026, 5, 10)
        repository.insertSchedule(
            HabitScheduleEntity(
                habitId = habitId,
                kind = ScheduleKind.DAILY,
                timezoneId = "UTC",
                effectiveFrom = date,
                createdAtEpochMillis = 1_780_000_000_000L,
            )
        )
        repository.insertCompletion(
            HabitCompletionEntity(
                habitId = habitId,
                scheduledLocalDate = date,
                completedAtEpochMillis = 1_780_000_000_000L,
                timezoneId = "UTC",
            )
        )
        repository.insertRelapse(
            HabitRelapseEntity(
                habitId = habitId,
                occurredAtEpochMillis = 1_780_000_000_000L,
                localDate = date,
                timezoneId = "UTC",
            )
        )
        repository.insertFreeze(
            StreakFreezeEntity(
                habitId = habitId,
                localDate = date.plusDays(1),
                createdAtEpochMillis = 1_780_000_000_000L,
            )
        )
        repository.upsertSnapshot(
            HabitStreakSnapshotEntity(
                habitId = habitId,
                currentStreakDays = 1,
                longestStreakDays = 1,
                lastComputedForDay = date,
                computedAtEpochMillis = 1_780_000_000_000L,
            )
        )

        habitRepository.deleteHabit(habitId)

        assertTrue(repository.getSchedulesForHabit(habitId).isEmpty())
        assertTrue(repository.getCompletionsForHabit(habitId).isEmpty())
        assertTrue(repository.getRelapsesForHabit(habitId).isEmpty())
        assertTrue(repository.getFreezesForHabit(habitId).isEmpty())
        assertNull(repository.getSnapshot(habitId))
        assertTrue(repository.allSchedules.first().isEmpty())
        assertTrue(repository.allCompletions.first().isEmpty())
        assertTrue(repository.allRelapses.first().isEmpty())
        assertTrue(repository.allFreezes.first().isEmpty())
    }
}
