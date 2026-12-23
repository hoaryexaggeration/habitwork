package com.habitwork.app.domain.task

import com.habitwork.app.core.time.TimeProvider
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Pure recurrence rules for tasks. A task recurrence starts from the task's
 * local due day. The next due day is always strictly after the current one.
 */
object TaskRecurrenceCalculator {
    fun nextDayKey(
        currentDayKey: String,
        kind: TaskRecurrenceKind,
        intervalDays: Int = 1,
        weekdays: Set<java.time.DayOfWeek> = emptySet(),
    ): String? {
        if (kind == TaskRecurrenceKind.NONE) return null
        val current = LocalDate.parse(currentDayKey, TimeProvider.DAY_FORMATTER)
        val next = when (kind) {
            TaskRecurrenceKind.NONE -> return null
            TaskRecurrenceKind.DAILY -> current.plusDays(1)
            TaskRecurrenceKind.WEEKDAYS -> nextWeekday(current)
            TaskRecurrenceKind.EVERY_N_DAYS -> {
                require(intervalDays in 1..365) { "Recurrence interval must be 1 to 365 days" }
                current.plusDays(intervalDays.toLong())
            }
            TaskRecurrenceKind.MONTHLY -> {
                val targetMonth = current.plusMonths(1)
                val day = minOf(current.dayOfMonth, targetMonth.lengthOfMonth())
                targetMonth.withDayOfMonth(day)
            }
            TaskRecurrenceKind.WEEKLY -> {
                require(weekdays.isNotEmpty()) { "Weekdays must not be empty" }
                var candidate = current.plusDays(1)
                var guard = 0
                while (candidate.dayOfWeek !in weekdays && guard < 8) {
                    candidate = candidate.plusDays(1)
                    guard++
                }
                candidate
            }
        }
        return next.format(TimeProvider.DAY_FORMATTER)
    }

    private fun nextWeekday(date: LocalDate): LocalDate {
        var candidate = date.plusDays(1)
        while (candidate.dayOfWeek == DayOfWeek.SATURDAY || candidate.dayOfWeek == DayOfWeek.SUNDAY) {
            candidate = candidate.plusDays(1)
        }
        return candidate
    }

    /**
     * Returns the trigger time for a task reminder on its local due date.
     * DST gaps move forward and overlaps use the earlier valid offset.
     */
    fun reminderTriggerMillis(
        dayKey: String,
        hour: Int,
        minute: Int,
        zone: ZoneId,
    ): Long {
        require(hour in 0..23) { "hour must be 0 to 23" }
        require(minute in 0..59) { "minute must be 0 to 59" }
        val date = LocalDate.parse(dayKey, TimeProvider.DAY_FORMATTER)
        return date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
    }

    /** Returns true when a pending task is overdue for the given local today. */
    fun isOverdue(
        dayKey: String,
        status: com.habitwork.app.data.db.TaskStatus,
        archived: Boolean,
        today: LocalDate,
    ): Boolean {
        if (archived || status != com.habitwork.app.data.db.TaskStatus.PENDING) return false
        return LocalDate.parse(dayKey, TimeProvider.DAY_FORMATTER).isBefore(today)
    }
}
