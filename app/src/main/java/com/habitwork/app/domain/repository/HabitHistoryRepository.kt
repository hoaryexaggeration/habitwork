package com.habitwork.app.domain.repository

import com.habitwork.app.data.db.HabitCompletionEntity
import com.habitwork.app.data.db.HabitRelapseEntity
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.HabitStreakSnapshotEntity
import com.habitwork.app.data.db.StreakFreezeEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface HabitHistoryRepository {
    val allSchedules: Flow<List<HabitScheduleEntity>>
    val allCompletions: Flow<List<HabitCompletionEntity>>
    val allRelapses: Flow<List<HabitRelapseEntity>>
    val allFreezes: Flow<List<StreakFreezeEntity>>

    suspend fun getSchedulesForHabit(habitId: Long): List<HabitScheduleEntity>
    suspend fun getSchedule(id: Long): HabitScheduleEntity?
    suspend fun insertSchedule(schedule: HabitScheduleEntity): Long
    suspend fun updateSchedule(schedule: HabitScheduleEntity)
    suspend fun deleteSchedule(id: Long)

    suspend fun getCompletionsForHabit(habitId: Long): List<HabitCompletionEntity>
    suspend fun getCompletion(habitId: Long, date: LocalDate): HabitCompletionEntity?
    suspend fun insertCompletion(completion: HabitCompletionEntity): Long
    suspend fun deleteCompletion(habitId: Long, date: LocalDate): Int

    suspend fun getRelapsesForHabit(habitId: Long): List<HabitRelapseEntity>
    suspend fun insertRelapse(relapse: HabitRelapseEntity): Long
    suspend fun updateRelapse(relapse: HabitRelapseEntity)
    suspend fun deleteRelapse(id: Long)

    suspend fun getFreezesForHabit(habitId: Long): List<StreakFreezeEntity>
    suspend fun getFreeze(habitId: Long, date: LocalDate): StreakFreezeEntity?
    suspend fun insertFreeze(freeze: StreakFreezeEntity): Long
    suspend fun deleteFreeze(habitId: Long, date: LocalDate): Int

    suspend fun getSnapshot(habitId: Long): HabitStreakSnapshotEntity?
    suspend fun upsertSnapshot(snapshot: HabitStreakSnapshotEntity)
    suspend fun deleteSnapshot(habitId: Long)
}
