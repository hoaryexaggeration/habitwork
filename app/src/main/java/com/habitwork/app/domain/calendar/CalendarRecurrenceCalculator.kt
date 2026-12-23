package com.habitwork.app.domain.calendar

import com.habitwork.app.core.time.TimeProvider
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Pure recurrence rules for calendar events. Occurrence start days are always
 * on or after the event start day and (when set) on or before the recurrence
 * end day. WEEKDAYS uses the given weekday set, or Monday to Friday when the
 * set is empty.
 */
object CalendarRecurrenceCalculator {
    private val DEFAULT_WEEKDAYS: Set<DayOfWeek> = setOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
    )

    fun occursOn(
        date: LocalDate,
        startDate: LocalDate,
        kind: CalendarRecurrenceKind,
        intervalDays: Int = 1,
        weekdays: Set<DayOfWeek> = emptySet(),
    ): Boolean {
        if (date.isBefore(startDate)) return false
        return when (kind) {
            CalendarRecurrenceKind.NONE -> date == startDate
            CalendarRecurrenceKind.DAILY -> true
            CalendarRecurrenceKind.WEEKDAYS -> date.dayOfWeek in weekdays.ifEmpty { DEFAULT_WEEKDAYS }
            CalendarRecurrenceKind.EVERY_N_DAYS -> {
                require(intervalDays in 1..365) { "Recurrence interval must be 1 to 365 days" }
                ChronoUnit.DAYS.between(startDate, date) % intervalDays == 0L
            }
            CalendarRecurrenceKind.MONTHLY -> {
                val targetDay = minOf(startDate.dayOfMonth, date.lengthOfMonth())
                date.dayOfMonth == targetDay
            }
        }
    }

    /** Returns occurrence start days in [fromDate]..[toDate], in ascending order. */
    fun occurrenceStartDates(
        startDate: LocalDate,
        kind: CalendarRecurrenceKind,
        fromDate: LocalDate,
        toDate: LocalDate,
        intervalDays: Int = 1,
        weekdays: Set<DayOfWeek> = emptySet(),
        untilDate: LocalDate? = null,
    ): List<LocalDate> {
        require(intervalDays in 1..365) { "Recurrence interval must be 1 to 365 days" }
        val first = maxOf(startDate, fromDate)
        val last = if (untilDate != null) minOf(toDate, untilDate) else toDate
        if (last.isBefore(first)) return emptyList()
        if (kind == CalendarRecurrenceKind.NONE) {
            return if (!startDate.isBefore(first) && !startDate.isAfter(last)) {
                listOf(startDate)
            } else emptyList()
        }
        val result = mutableListOf<LocalDate>()
        var date = first
        while (!date.isAfter(last)) {
            if (occursOn(date, startDate, kind, intervalDays, weekdays)) {
                result.add(date)
            }
            date = date.plusDays(1)
        }
        return result
    }

    /**
     * Returns the next reminder trigger instant after [afterEpochMillis], or
     * null when the event has no reminder or no future occurrence.
     */
    fun nextReminderTriggerMillis(
        event: CalendarEvent,
        afterEpochMillis: Long,
        searchDays: Long = 400L,
    ): Long? {
        val minutesBefore = event.reminderMinutesBefore ?: return null
        if (event.allDay) return null
        val zone = event.zone
        val startDate = event.startDate
        val untilDate = event.recurrenceUntilDayKey?.let { CalendarEvent.parseDay(it) }
        val afterDate = Instant.ofEpochMilli(afterEpochMillis).atZone(zone).toLocalDate()
        val fromDate = if (event.recurrenceKind == CalendarRecurrenceKind.NONE) {
            startDate
        } else {
            maxOf(startDate, afterDate.minusDays(1))
        }
        val toDate = fromDate.plusDays(searchDays)
        val dates = occurrenceStartDates(
            startDate = startDate,
            kind = event.recurrenceKind,
            fromDate = fromDate,
            toDate = toDate,
            intervalDays = event.recurrenceIntervalDays,
            weekdays = event.recurrenceWeekdays,
            untilDate = untilDate,
        )
        val startHour = event.startHour ?: return null
        val startMinute = event.startMinute ?: return null
        for (date in dates) {
            val startMillis = date.atTime(LocalTime.of(startHour, startMinute))
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
            val triggerMillis = startMillis - minutesBefore * 60_000L
            if (triggerMillis > afterEpochMillis) return triggerMillis
        }
        return null
    }
}
