package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.domain.reminder.ReminderScheduler
import com.habitwork.app.domain.reminder.syncHabitReminders
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReminderRepository
import com.habitwork.app.util.HabitUtils

/** Restarts an abstinence habit, marks its latest open relapse recovered and schedules reminders. */
class RestartHabitUseCase(
    private val repository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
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
        val reminders = reminderRepository.getRemindersForHabit(habit.id)
        syncHabitReminders(updated, reminders, reminderScheduler)
        return updated
    }
}
