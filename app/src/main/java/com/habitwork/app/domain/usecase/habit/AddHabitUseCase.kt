package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.domain.reminder.HabitReminder
import com.habitwork.app.domain.reminder.ReminderScheduler
import com.habitwork.app.domain.reminder.toEntity
import com.habitwork.app.domain.reminder.toHabitReminder
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReminderRepository

class AddHabitUseCase(
    private val repository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val timeProvider: TimeProvider
) {
    suspend operator fun invoke(
        name: String,
        kind: HabitKind,
        alarmHour: Int?,
        alarmMinute: Int?,
        iconName: String = "",
    ): Long {
        val now = timeProvider.nowMillis()
        val hasAlarm = alarmHour != null && alarmMinute != null
        if (hasAlarm) {
            require(alarmHour in 0..23) { "alarmHour must be 0 to 23" }
            require(alarmMinute in 0..59) { "alarmMinute must be 0 to 59" }
        }
        val habit = HabitEntity(
            name = name,
            kind = kind,
            state = HabitState.ACTIVE,
            streakStartEpochMillis = now,
            currentStreakMillis = now,
            alarmHour = alarmHour,
            alarmMinute = alarmMinute,
            iconName = iconName,
            createdAt = timeProvider.nowLocalDateTime()
        )
        val habitId = repository.insertHabit(habit)
        if (habitId > 0) {
            historyRepository.insertSchedule(
                HabitScheduleEntity(
                    habitId = habitId,
                    kind = ScheduleKind.DAILY,
                    intervalDays = 1,
                    weekdays = "",
                    timezoneId = timeProvider.zoneId().id,
                    effectiveFrom = timeProvider.today(),
                    effectiveUntil = null,
                    createdAtEpochMillis = now,
                )
            )
            if (hasAlarm) {
                val reminder = HabitReminder(
                    habitId = habitId,
                    hour = alarmHour!!,
                    minute = alarmMinute!!,
                    createdAtEpochMillis = now,
                )
                val reminderId = reminderRepository.insertReminder(reminder.toEntity())
                reminderScheduler.schedule(
                    reminder.copy(id = reminderId),
                    habit.name,
                )
            }
        }
        return habitId
    }
}
