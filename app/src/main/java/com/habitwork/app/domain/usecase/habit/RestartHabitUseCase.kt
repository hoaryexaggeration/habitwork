package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.domain.alarm.HabitAlarmScheduler
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.util.HabitUtils

/** Restarts an abstinence habit and marks its latest open relapse as recovered. */
class RestartHabitUseCase(
    private val repository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val alarmScheduler: HabitAlarmScheduler,
    private val timeProvider: TimeProvider
) {
    suspend operator fun invoke(habit: HabitEntity): HabitEntity {
        require(habit.kind == HabitKind.ABSTINENCE) { "Restart applies to abstinence habits only" }
        val nowMillis = timeProvider.nowMillis()
        val updated = HabitUtils.startNewStreak(habit, timeProvider)
        repository.updateHabit(updated)
        val openRelapse = historyRepository.getRelapsesForHabit(habit.id)
            .lastOrNull { it.recoveredAtEpochMillis == null }
        if (openRelapse != null) {
            historyRepository.updateRelapse(
                openRelapse.copy(recoveredAtEpochMillis = nowMillis)
            )
        }
        alarmScheduler.schedule(updated)
        return updated
    }
}
