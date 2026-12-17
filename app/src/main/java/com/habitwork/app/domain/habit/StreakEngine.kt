package com.habitwork.app.domain.habit

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class StreakCalculation(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val today: LocalDate,
    val todayStatus: CompletionDayStatus,
)

/**
 * Pure routine streak rules built from schedules, completions and freezes.
 *
 * Rules:
 * - Only scheduled dates count.
 * - A completed scheduled day adds one to the run.
 * - A frozen scheduled day keeps the run but does not add one.
 * - A missed past scheduled day resets the run.
 * - Today is pending until it is completed, frozen or the day ends.
 * - Non-scheduled days never break or extend a run.
 */
object StreakEngine {

    fun currentSchedule(schedules: List<HabitSchedule>): HabitSchedule? =
        schedules.maxWithOrNull(
            compareBy<HabitSchedule> { it.rule.effectiveFrom }.thenBy { it.id }
        )

    fun todayFor(
        schedules: List<HabitSchedule>,
        nowInstant: Instant,
        fallbackZoneId: String,
    ): LocalDate {
        val zoneId = currentSchedule(schedules)?.timezoneId ?: fallbackZoneId
        return nowInstant.atZone(ZoneId.of(zoneId)).toLocalDate()
    }

    fun calculateRoutine(
        schedules: List<HabitSchedule>,
        completedDates: Set<LocalDate>,
        frozenDates: Set<LocalDate>,
        today: LocalDate,
    ): StreakCalculation {
        val rules = schedules.map { it.rule }
        val todayScheduled = rules.any { it.isScheduledOn(today) }
        val todayStatus = CompletionEngine.statusFor(
            date = today,
            today = today,
            isScheduled = todayScheduled,
            isCompleted = today in completedDates,
            isFrozen = today in frozenDates,
        )
        if (rules.isEmpty()) {
            return StreakCalculation(
                currentStreakDays = 0,
                longestStreakDays = 0,
                today = today,
                todayStatus = todayStatus,
            )
        }

        val start = rules.minOf { it.effectiveFrom }
        var run = 0
        var longest = 0
        var date = start
        while (!date.isAfter(today)) {
            val scheduled = rules.any { it.isScheduledOn(date) }
            if (scheduled) {
                val completed = date in completedDates
                val frozen = date in frozenDates
                when {
                    completed -> {
                        run += 1
                        if (run > longest) longest = run
                    }
                    frozen -> {
                        // A freeze protects the run but is not a completion.
                        if (run > longest) longest = run
                    }
                    date.isBefore(today) -> run = 0
                    // Today stays pending and never breaks the run before it ends.
                }
            }
            date = date.plusDays(1)
        }
        return StreakCalculation(
            currentStreakDays = run,
            longestStreakDays = longest,
            today = today,
            todayStatus = todayStatus,
        )
    }
}
