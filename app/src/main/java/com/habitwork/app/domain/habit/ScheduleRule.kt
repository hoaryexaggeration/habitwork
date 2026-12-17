package com.habitwork.app.domain.habit

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class ScheduleKind { DAILY, WEEKDAYS, EVERY_N_DAYS }

/**
 * Pure schedule rule on local calendar dates.
 *
 * A rule applies from [effectiveFrom] through [effectiveUntil], both inclusive.
 * See docs/PHASE_02_HABIT_HISTORY_DESIGN.md for the canonical rule shape.
 */
data class ScheduleRule(
    val kind: ScheduleKind,
    val effectiveFrom: LocalDate,
    val intervalDays: Int = 1,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val effectiveUntil: LocalDate? = null,
) {
    init {
        if (effectiveUntil != null) {
            require(!effectiveUntil.isBefore(effectiveFrom)) {
                "effectiveUntil must not be before effectiveFrom"
            }
        }
        when (kind) {
            ScheduleKind.DAILY -> {
                require(intervalDays == 1) { "DAILY schedule requires intervalDays = 1" }
                require(weekdays.isEmpty()) { "DAILY schedule must not set weekdays" }
            }
            ScheduleKind.WEEKDAYS -> {
                require(intervalDays == 1) { "WEEKDAYS schedule requires intervalDays = 1" }
                require(weekdays.isNotEmpty()) { "WEEKDAYS schedule requires at least one weekday" }
            }
            ScheduleKind.EVERY_N_DAYS -> {
                require(intervalDays >= 1) { "intervalDays must be at least 1" }
                require(weekdays.isEmpty()) { "EVERY_N_DAYS schedule must not set weekdays" }
            }
        }
    }

    fun isActiveOn(date: LocalDate): Boolean {
        if (date.isBefore(effectiveFrom)) return false
        if (effectiveUntil != null && date.isAfter(effectiveUntil)) return false
        return true
    }

    fun isScheduledOn(date: LocalDate): Boolean {
        if (!isActiveOn(date)) return false
        return when (kind) {
            ScheduleKind.DAILY -> true
            ScheduleKind.WEEKDAYS -> date.dayOfWeek in weekdays
            ScheduleKind.EVERY_N_DAYS ->
                ChronoUnit.DAYS.between(effectiveFrom, date) % intervalDays == 0L
        }
    }

    fun scheduledDatesBetween(
        startInclusive: LocalDate,
        endInclusive: LocalDate,
    ): List<LocalDate> {
        if (endInclusive.isBefore(startInclusive)) return emptyList()
        val result = mutableListOf<LocalDate>()
        var date = startInclusive
        while (!date.isAfter(endInclusive)) {
            if (isScheduledOn(date)) result += date
            date = date.plusDays(1)
        }
        return result
    }
}
