package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.domain.repository.HabitHistoryRepository
import java.time.LocalDate

/** Deletes one completion row (undo). Returns true when a row was removed. */
class UndoHabitCompletionUseCase(
    private val historyRepository: HabitHistoryRepository,
) {
    suspend operator fun invoke(habitId: Long, date: LocalDate): Boolean =
        historyRepository.deleteCompletion(habitId, date) > 0
}
