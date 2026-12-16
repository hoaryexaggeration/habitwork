package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.domain.alarm.HabitAlarmScheduler
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.util.HabitUtils

class RestartHabitUseCase(
    private val repository: HabitRepository,
    private val alarmScheduler: HabitAlarmScheduler,
    private val timeProvider: TimeProvider
) {
    suspend operator fun invoke(habit: HabitEntity): HabitEntity {
        val updated = HabitUtils.startNewStreak(habit, timeProvider)
        repository.updateHabit(updated)
        alarmScheduler.schedule(updated)
        return updated
    }
}
