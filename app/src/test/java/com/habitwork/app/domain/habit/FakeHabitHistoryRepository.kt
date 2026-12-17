package com.habitwork.app.domain.habit

import com.habitwork.app.data.db.HabitCompletionEntity
import com.habitwork.app.data.db.HabitRelapseEntity
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.HabitStreakSnapshotEntity
import com.habitwork.app.data.db.StreakFreezeEntity
import com.habitwork.app.domain.repository.HabitHistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

class FakeHabitHistoryRepository : HabitHistoryRepository {
    private val schedules = linkedMapOf<Long, HabitScheduleEntity>()
    private val completions = linkedMapOf<Pair<Long, LocalDate>, HabitCompletionEntity>()
    private val relapses = linkedMapOf<Long, HabitRelapseEntity>()
    private val freezes = linkedMapOf<Pair<Long, LocalDate>, StreakFreezeEntity>()
    private val snapshots = linkedMapOf<Long, HabitStreakSnapshotEntity>()
    private var nextId = 1L

    override val allSchedules: Flow<List<HabitScheduleEntity>>
        get() = flowOf(schedules.values.toList())
    override val allCompletions: Flow<List<HabitCompletionEntity>>
        get() = flowOf(completions.values.toList())
    override val allRelapses: Flow<List<HabitRelapseEntity>>
        get() = flowOf(relapses.values.toList())
    override val allFreezes: Flow<List<StreakFreezeEntity>>
        get() = flowOf(freezes.values.toList())

    override suspend fun getSchedulesForHabit(habitId: Long): List<HabitScheduleEntity> =
        schedules.values
            .filter { it.habitId == habitId }
            .sortedWith(compareBy({ it.effectiveFrom }, { it.id }))

    override suspend fun getSchedule(id: Long): HabitScheduleEntity? = schedules[id]

    override suspend fun insertSchedule(schedule: HabitScheduleEntity): Long {
        val id = if (schedule.id == 0L) nextId++ else schedule.id
        schedules[id] = schedule.copy(id = id)
        return id
    }

    override suspend fun updateSchedule(schedule: HabitScheduleEntity) {
        schedules[schedule.id] = schedule
    }

    override suspend fun deleteSchedule(id: Long) {
        schedules.remove(id)
    }

    override suspend fun getCompletionsForHabit(habitId: Long): List<HabitCompletionEntity> =
        completions.values
            .filter { it.habitId == habitId }
            .sortedBy { it.scheduledLocalDate }

    override suspend fun getCompletion(habitId: Long, date: LocalDate): HabitCompletionEntity? =
        completions[habitId to date]

    override suspend fun insertCompletion(completion: HabitCompletionEntity): Long {
        val key = completion.habitId to completion.scheduledLocalDate
        require(completions[key] == null) { "Duplicate completion" }
        val id = if (completion.id == 0L) nextId++ else completion.id
        completions[key] = completion.copy(id = id)
        return id
    }

    override suspend fun deleteCompletion(habitId: Long, date: LocalDate): Int =
        if (completions.remove(habitId to date) != null) 1 else 0

    override suspend fun getRelapsesForHabit(habitId: Long): List<HabitRelapseEntity> =
        relapses.values.filter { it.habitId == habitId }.sortedBy { it.occurredAtEpochMillis }

    override suspend fun insertRelapse(relapse: HabitRelapseEntity): Long {
        val id = if (relapse.id == 0L) nextId++ else relapse.id
        relapses[id] = relapse.copy(id = id)
        return id
    }

    override suspend fun updateRelapse(relapse: HabitRelapseEntity) {
        relapses[relapse.id] = relapse
    }

    override suspend fun deleteRelapse(id: Long) {
        relapses.remove(id)
    }

    override suspend fun getFreezesForHabit(habitId: Long): List<StreakFreezeEntity> =
        freezes.values.filter { it.habitId == habitId }.sortedBy { it.localDate }

    override suspend fun getFreeze(habitId: Long, date: LocalDate): StreakFreezeEntity? =
        freezes[habitId to date]

    override suspend fun insertFreeze(freeze: StreakFreezeEntity): Long {
        val key = freeze.habitId to freeze.localDate
        require(freezes[key] == null) { "Duplicate freeze" }
        val id = if (freeze.id == 0L) nextId++ else freeze.id
        freezes[key] = freeze.copy(id = id)
        return id
    }

    override suspend fun deleteFreeze(habitId: Long, date: LocalDate): Int =
        if (freezes.remove(habitId to date) != null) 1 else 0

    override suspend fun getSnapshot(habitId: Long): HabitStreakSnapshotEntity? = snapshots[habitId]

    override suspend fun upsertSnapshot(snapshot: HabitStreakSnapshotEntity) {
        snapshots[snapshot.habitId] = snapshot
    }

    override suspend fun deleteSnapshot(habitId: Long) {
        snapshots.remove(habitId)
    }
}
