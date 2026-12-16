package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.domain.alarm.HabitAlarmScheduler
import com.habitwork.app.domain.repository.HabitRepository

class AddHabitUseCase(
    private val repository: HabitRepository,
    private val alarmScheduler: HabitAlarmScheduler,
    private val timeProvider: TimeProvider
) {
    suspend operator fun invoke(
        name: String,
        kind: HabitKind,
        alarmHour: Int?,
        alarmMinute: Int?
    ): Long {
        val now = timeProvider.nowMillis()
        val habit = HabitEntity(
            name = name,
            kind = kind,
            state = HabitState.ACTIVE,
            streakStartEpochMillis = now,
            currentStreakMillis = now,
            alarmHour = alarmHour,
            alarmMinute = alarmMinute,
            createdAt = timeProvider.nowLocalDateTime()
        )
        val habitId = repository.insertHabit(habit)
        if (habitId > 0) {
            alarmScheduler.schedule(habit.copy(id = habitId))
        }
        return habitId
    }
}
