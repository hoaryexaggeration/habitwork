package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitCompletionEntity
import com.habitwork.app.data.db.HabitRelapseEntity
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.HabitStreakSnapshotEntity
import com.habitwork.app.data.db.StreakFreezeEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class HabitHistoryRepository(
    private val db: AppDatabase,
) : com.habitwork.app.domain.repository.HabitHistoryRepository {

    private val dao = db.habitHistoryDao()

    override val allSchedules: Flow<List<HabitScheduleEntity>> = dao.observeSchedules()
    override val allCompletions: Flow<List<HabitCompletionEntity>> = dao.observeCompletions()
    override val allRelapses: Flow<List<HabitRelapseEntity>> = dao.observeRelapses()
    override val allFreezes: Flow<List<StreakFreezeEntity>> = dao.observeFreezes()

    override suspend fun getSchedulesForHabit(habitId: Long): List<HabitScheduleEntity> =
        dao.schedulesFor(habitId)

    override suspend fun getSchedule(id: Long): HabitScheduleEntity? = dao.scheduleById(id)

    override suspend fun insertSchedule(schedule: HabitScheduleEntity): Long =
        dao.insertSchedule(schedule)

    override suspend fun updateSchedule(schedule: HabitScheduleEntity) = dao.updateSchedule(schedule)

    override suspend fun deleteSchedule(id: Long) = dao.deleteSchedule(id)

    override suspend fun getCompletionsForHabit(habitId: Long): List<HabitCompletionEntity> =
        dao.completionsFor(habitId)

    override suspend fun getCompletion(habitId: Long, date: LocalDate): HabitCompletionEntity? =
        dao.completionFor(habitId, date)

    override suspend fun insertCompletion(completion: HabitCompletionEntity): Long =
        dao.insertCompletion(completion)

    override suspend fun deleteCompletion(habitId: Long, date: LocalDate): Int =
        dao.deleteCompletion(habitId, date)

    override suspend fun getRelapsesForHabit(habitId: Long): List<HabitRelapseEntity> =
        dao.relapsesFor(habitId)

    override suspend fun insertRelapse(relapse: HabitRelapseEntity): Long =
        dao.insertRelapse(relapse)

    override suspend fun updateRelapse(relapse: HabitRelapseEntity) = dao.updateRelapse(relapse)

    override suspend fun deleteRelapse(id: Long) = dao.deleteRelapse(id)

    override suspend fun getFreezesForHabit(habitId: Long): List<StreakFreezeEntity> =
        dao.freezesFor(habitId)

    override suspend fun getFreeze(habitId: Long, date: LocalDate): StreakFreezeEntity? =
        dao.freezeFor(habitId, date)

    override suspend fun insertFreeze(freeze: StreakFreezeEntity): Long = dao.insertFreeze(freeze)

    override suspend fun deleteFreeze(habitId: Long, date: LocalDate): Int =
        dao.deleteFreeze(habitId, date)

    override suspend fun getSnapshot(habitId: Long): HabitStreakSnapshotEntity? =
        dao.snapshotFor(habitId)

    override suspend fun upsertSnapshot(snapshot: HabitStreakSnapshotEntity) =
        dao.upsertSnapshot(snapshot)

    override suspend fun deleteSnapshot(habitId: Long) = dao.deleteSnapshot(habitId)
}
