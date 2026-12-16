package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.domain.alarm.HabitAlarmScheduler
import com.habitwork.app.domain.repository.HabitRepository

class DeleteHabitUseCase(
    private val repository: HabitRepository,
    private val alarmScheduler: HabitAlarmScheduler
) {
    suspend operator fun invoke(habitId: Long) {
        repository.deleteHabit(habitId)
        alarmScheduler.cancel(habitId)
    }
}
