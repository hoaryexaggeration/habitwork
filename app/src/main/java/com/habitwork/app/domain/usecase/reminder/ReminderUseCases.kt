package com.habitwork.app.domain.usecase.reminder

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.domain.reminder.HabitReminder
import com.habitwork.app.domain.reminder.ReminderScheduler
import com.habitwork.app.domain.reminder.ReminderType
import com.habitwork.app.domain.reminder.VibrationPreset
import com.habitwork.app.domain.reminder.toEntity
import com.habitwork.app.domain.reminder.toHabitReminder
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReminderRepository
import java.time.DayOfWeek

class AddReminderUseCase(
    private val reminderRepository: ReminderRepository,
    private val habitRepository: HabitRepository,
    private val scheduler: ReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        habitId: Long,
        hour: Int,
        minute: Int,
        weekdays: Set<DayOfWeek> = emptySet(),
        type: ReminderType = ReminderType.URGENT,
        enabled: Boolean = true,
        snoozeMinutes: Int = 10,
        soundUri: String? = null,
        vibration: VibrationPreset = VibrationPreset.SHORT,
    ): Long {
        val habit = habitRepository.getHabit(habitId)
            ?: throw IllegalArgumentException("Habit not found")
        val reminder = HabitReminder(
            habitId = habitId,
            hour = hour,
            minute = minute,
            weekdays = weekdays,
            type = type,
            enabled = enabled,
            snoozeMinutes = snoozeMinutes,
            soundUri = normalizeSoundUri(soundUri),
            vibration = vibration,
            createdAtEpochMillis = timeProvider.nowMillis(),
        )
        val id = reminderRepository.insertReminder(reminder.toEntity())
        val saved = reminder.copy(id = id)
        if (saved.enabled && habit.state == HabitState.ACTIVE) {
            scheduler.schedule(saved, habit.name)
        } else {
            scheduler.cancel(saved.id)
        }
        return id
    }

    private fun normalizeSoundUri(value: String?): String? =
        value?.trim()?.takeIf { it.isNotEmpty() }
}

class UpdateReminderUseCase(
    private val reminderRepository: ReminderRepository,
    private val habitRepository: HabitRepository,
    private val scheduler: ReminderScheduler,
) {
    suspend operator fun invoke(reminder: HabitReminder): HabitReminder {
        require(reminder.id > 0) { "Reminder id must be positive" }
        val habit = habitRepository.getHabit(reminder.habitId)
            ?: throw IllegalArgumentException("Habit not found")
        val normalized = reminder.copy(
            soundUri = reminder.soundUri?.trim()?.takeIf { it.isNotEmpty() }
        )
        reminderRepository.updateReminder(normalized.toEntity())
        scheduler.cancel(normalized.id)
        if (normalized.enabled && habit.state == HabitState.ACTIVE) {
            scheduler.schedule(normalized, habit.name)
        }
        return normalized
    }
}

class DeleteReminderUseCase(
    private val reminderRepository: ReminderRepository,
    private val scheduler: ReminderScheduler,
) {
    suspend operator fun invoke(reminderId: Long) {
        scheduler.cancel(reminderId)
        reminderRepository.deleteReminder(reminderId)
    }
}

class ToggleReminderUseCase(
    private val reminderRepository: ReminderRepository,
    private val habitRepository: HabitRepository,
    private val scheduler: ReminderScheduler,
) {
    suspend operator fun invoke(reminderId: Long, enabled: Boolean): HabitReminder {
        val entity = reminderRepository.getReminder(reminderId)
            ?: throw IllegalArgumentException("Reminder not found")
        val habit = habitRepository.getHabit(entity.habitId)
            ?: throw IllegalArgumentException("Habit not found")
        val updatedEntity = entity.copy(enabled = enabled)
        reminderRepository.updateReminder(updatedEntity)
        val reminder = updatedEntity.toHabitReminder()
        if (enabled && habit.state == HabitState.ACTIVE) {
            scheduler.cancel(reminder.id)
            scheduler.schedule(reminder, habit.name)
        } else {
            scheduler.cancel(reminder.id)
        }
        return reminder
    }
}
