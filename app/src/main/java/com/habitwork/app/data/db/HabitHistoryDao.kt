package com.habitwork.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface HabitHistoryDao {
    @Query("SELECT * FROM habit_schedules ORDER BY habitId, effectiveFrom, id")
    fun observeSchedules(): Flow<List<HabitScheduleEntity>>

    @Query("SELECT * FROM habit_schedules WHERE habitId = :habitId ORDER BY effectiveFrom, id")
    suspend fun schedulesFor(habitId: Long): List<HabitScheduleEntity>

    @Query("SELECT * FROM habit_schedules WHERE id = :id")
    suspend fun scheduleById(id: Long): HabitScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSchedule(schedule: HabitScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: HabitScheduleEntity)

    @Query("DELETE FROM habit_schedules WHERE id = :id")
    suspend fun deleteSchedule(id: Long)

    @Query("SELECT * FROM habit_completions ORDER BY habitId, scheduledLocalDate")
    fun observeCompletions(): Flow<List<HabitCompletionEntity>>

    @Query("SELECT * FROM habit_completions WHERE habitId = :habitId ORDER BY scheduledLocalDate")
    suspend fun completionsFor(habitId: Long): List<HabitCompletionEntity>

    @Query(
        "SELECT * FROM habit_completions WHERE habitId = :habitId " +
            "AND scheduledLocalDate = :date LIMIT 1"
    )
    suspend fun completionFor(habitId: Long, date: LocalDate): HabitCompletionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCompletion(completion: HabitCompletionEntity): Long

    @Query(
        "DELETE FROM habit_completions WHERE habitId = :habitId " +
            "AND scheduledLocalDate = :date"
    )
    suspend fun deleteCompletion(habitId: Long, date: LocalDate): Int

    @Query("SELECT * FROM habit_relapses ORDER BY habitId, occurredAtEpochMillis, id")
    fun observeRelapses(): Flow<List<HabitRelapseEntity>>

    @Query("SELECT * FROM habit_relapses WHERE habitId = :habitId ORDER BY occurredAtEpochMillis, id")
    suspend fun relapsesFor(habitId: Long): List<HabitRelapseEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRelapse(relapse: HabitRelapseEntity): Long

    @Update
    suspend fun updateRelapse(relapse: HabitRelapseEntity)

    @Query("DELETE FROM habit_relapses WHERE id = :id")
    suspend fun deleteRelapse(id: Long)

    @Query("SELECT * FROM streak_freezes ORDER BY habitId, localDate")
    fun observeFreezes(): Flow<List<StreakFreezeEntity>>

    @Query("SELECT * FROM streak_freezes WHERE habitId = :habitId ORDER BY localDate")
    suspend fun freezesFor(habitId: Long): List<StreakFreezeEntity>

    @Query("SELECT * FROM streak_freezes WHERE habitId = :habitId AND localDate = :date LIMIT 1")
    suspend fun freezeFor(habitId: Long, date: LocalDate): StreakFreezeEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFreeze(freeze: StreakFreezeEntity): Long

    @Query("DELETE FROM streak_freezes WHERE habitId = :habitId AND localDate = :date")
    suspend fun deleteFreeze(habitId: Long, date: LocalDate): Int

    @Query("SELECT * FROM habit_streak_snapshots WHERE habitId = :habitId")
    suspend fun snapshotFor(habitId: Long): HabitStreakSnapshotEntity?

    @Upsert
    suspend fun upsertSnapshot(snapshot: HabitStreakSnapshotEntity)

    @Query("DELETE FROM habit_streak_snapshots WHERE habitId = :habitId")
    suspend fun deleteSnapshot(habitId: Long)
}
