package com.habitwork.app.domain.usecase.habit

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.domain.habit.ScheduleRule
import com.habitwork.app.domain.habit.StreakEngine
import com.habitwork.app.domain.habit.WeekdayCodec
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import java.time.DayOfWeek
import java.time.LocalDate

sealed class ScheduleUpdateOutcome {
    data class Updated(val schedule: HabitScheduleEntity) : ScheduleUpdateOutcome()
    data class Rejected(val reason: ScheduleUpdateRejection) : ScheduleUpdateOutcome()
}

enum class ScheduleUpdateRejection {
    HABIT_NOT_FOUND,
    NOT_ROUTINE,
    PAST_EFFECTIVE_DATE,
    INVALID_RULE,
}

/**
 * Changes a routine habit schedule from [effectiveFrom] onward.
 *
 * Past dates keep the previous schedule. An open schedule is closed the day
 * before the new schedule starts. If a schedule already starts on the same
 * date, its rule is updated in place. Future schedules from that date are
 * replaced.
 */
class UpdateHabitScheduleUseCase(
    private val habitRepository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        habitId: Long,
        kind: ScheduleKind,
        intervalDays: Int = 1,
        weekdays: Set<DayOfWeek> = emptySet(),
        effectiveFrom: LocalDate? = null,
        timezoneId: String = timeProvider.zoneId().id,
    ): ScheduleUpdateOutcome {
        val habit = habitRepository.getHabit(habitId)
            ?: return ScheduleUpdateOutcome.Rejected(ScheduleUpdateRejection.HABIT_NOT_FOUND)
        if (habit.kind != HabitKind.ROUTINE) {
            return ScheduleUpdateOutcome.Rejected(ScheduleUpdateRejection.NOT_ROUTINE)
        }

        val existingEntities = historyRepository.getSchedulesForHabit(habitId)
        val existingSchedules = existingEntities.map { it.toHabitSchedule() }
        val current = StreakEngine.currentSchedule(existingSchedules)
        val today = current?.let {
            StreakEngine.todayFor(listOf(it), timeProvider.nowInstant(), timeProvider.zoneId().id)
        } ?: timeProvider.today()
        val start = effectiveFrom ?: today
        if (start.isBefore(today)) {
            return ScheduleUpdateOutcome.Rejected(ScheduleUpdateRejection.PAST_EFFECTIVE_DATE)
        }

        val rule = try {
            ScheduleRule(
                kind = kind,
                effectiveFrom = start,
                intervalDays = intervalDays,
                weekdays = weekdays,
            )
        } catch (e: IllegalArgumentException) {
            return ScheduleUpdateOutcome.Rejected(ScheduleUpdateRejection.INVALID_RULE)
        }
        val now = timeProvider.nowMillis()
        val encodedWeekdays = WeekdayCodec.encode(rule.weekdays)
        val exactStart = existingEntities.firstOrNull { it.effectiveFrom == start }

        existingEntities.forEach { entity ->
            when {
                entity.id == exactStart?.id -> Unit
                entity.effectiveFrom >= start -> historyRepository.deleteSchedule(entity.id)
                entity.effectiveUntil == null || !entity.effectiveUntil.isBefore(start) -> {
                    historyRepository.updateSchedule(
                        entity.copy(effectiveUntil = start.minusDays(1))
                    )
                }
            }
        }

        if (exactStart != null) {
            val updated = exactStart.copy(
                kind = rule.kind,
                intervalDays = rule.intervalDays,
                weekdays = encodedWeekdays,
                timezoneId = timezoneId,
                effectiveFrom = start,
                effectiveUntil = exactStart.effectiveUntil?.takeIf { !it.isBefore(start) },
            )
            historyRepository.updateSchedule(updated)
            return ScheduleUpdateOutcome.Updated(updated)
        }

        val inserted = HabitScheduleEntity(
            habitId = habitId,
            kind = rule.kind,
            intervalDays = rule.intervalDays,
            weekdays = encodedWeekdays,
            timezoneId = timezoneId,
            effectiveFrom = start,
            effectiveUntil = null,
            createdAtEpochMillis = now,
        )
        val id = historyRepository.insertSchedule(inserted)
        return ScheduleUpdateOutcome.Updated(inserted.copy(id = id))
    }
}
