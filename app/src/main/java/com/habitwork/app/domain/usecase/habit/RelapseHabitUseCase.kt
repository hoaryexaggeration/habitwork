package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitRelapseEntity
import com.habitwork.app.domain.reminder.ReminderScheduler
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReminderRepository
import com.habitwork.app.util.HabitUtils

/** Records a relapse for an abstinence habit and cancels its reminders. */
class RelapseHabitUseCase(
    private val repository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val timeProvider: TimeProvider
) {
    suspend operator fun invoke(habit: HabitEntity): HabitEntity {
        require(habit.kind == HabitKind.ABSTINENCE) { "Relapse applies to abstinence habits only" }
        val nowMillis = timeProvider.nowMillis()
        val zone = timeProvider.zoneId()
        val updated = HabitUtils.relapse(habit, timeProvider)
        repository.updateHabit(updated)
        historyRepository.insertRelapse(
            HabitRelapseEntity(
                habitId = habit.id,
                occurredAtEpochMillis = nowMillis,
                localDate = timeProvider.today(),
                timezoneId = zone.id,
                note = null,
                recoveredAtEpochMillis = null,
            )
        )
        reminderRepository.getRemindersForHabit(habit.id).forEach {
            reminderScheduler.cancel(it.id)
        }
        return updated
    }
}
