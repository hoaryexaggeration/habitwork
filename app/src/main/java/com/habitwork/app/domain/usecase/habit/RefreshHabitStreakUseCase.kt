package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitStreakSnapshotEntity
import com.habitwork.app.domain.habit.StreakEngine
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.util.HabitUtils

/**
 * Rebuilds the cached streak snapshot from history. History stays the source
 * of truth; a missing or stale snapshot is always safe to replace.
 */
class RefreshHabitStreakUseCase(
    private val habitRepository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(habitId: Long): HabitStreakSnapshotEntity? {
        val habit = habitRepository.getHabit(habitId) ?: return null
        val nowInstant = timeProvider.nowInstant()
        val computedAt = nowInstant.toEpochMilli()
        val snapshot = if (habit.kind == HabitKind.ROUTINE) {
            val schedules = historyRepository.getSchedulesForHabit(habitId)
                .map { it.toHabitSchedule() }
            val today = StreakEngine.todayFor(
                schedules = schedules,
                nowInstant = nowInstant,
                fallbackZoneId = timeProvider.zoneId().id,
            )
            val completed = historyRepository.getCompletionsForHabit(habitId)
                .map { it.scheduledLocalDate }
                .toSet()
            val frozen = historyRepository.getFreezesForHabit(habitId)
                .map { it.localDate }
                .toSet()
            val result = StreakEngine.calculateRoutine(schedules, completed, frozen, today)
            HabitStreakSnapshotEntity(
                habitId = habitId,
                currentStreakDays = result.currentStreakDays,
                longestStreakDays = result.longestStreakDays,
                lastComputedForDay = today,
                computedAtEpochMillis = computedAt,
            )
        } else {
            val current = HabitUtils.calculateCurrentStreak(habit, timeProvider)
                .coerceAtLeast(0L)
                .toInt()
            val longest = (habit.longestStreakMillis / DAY_MILLIS).toInt().coerceAtLeast(0)
            HabitStreakSnapshotEntity(
                habitId = habitId,
                currentStreakDays = current,
                longestStreakDays = maxOf(current, longest),
                lastComputedForDay = timeProvider.today(),
                computedAtEpochMillis = computedAt,
            )
        }
        historyRepository.upsertSnapshot(snapshot)
        return snapshot
    }

    private companion object {
        const val DAY_MILLIS = 1000L * 60 * 60 * 24
    }
}
