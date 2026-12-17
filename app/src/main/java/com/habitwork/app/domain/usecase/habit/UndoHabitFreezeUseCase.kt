package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.domain.repository.HabitHistoryRepository
import java.time.LocalDate

/** Removes one freeze row. Returns true when a row was deleted. */
class UndoHabitFreezeUseCase(
    private val historyRepository: HabitHistoryRepository,
) {
    suspend operator fun invoke(habitId: Long, date: LocalDate): Boolean =
        historyRepository.deleteFreeze(habitId, date) > 0
}
