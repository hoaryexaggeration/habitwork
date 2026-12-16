package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.domain.alarm.HabitAlarmScheduler
import com.habitwork.app.domain.repository.HabitRepository

class UpdateHabitUseCase(
    private val repository: HabitRepository,
    private val alarmScheduler: HabitAlarmScheduler
) {
    suspend operator fun invoke(habit: HabitEntity) {
        repository.updateHabit(habit)
        alarmScheduler.schedule(habit)
    }
}
