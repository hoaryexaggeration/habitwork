package com.habitwork.app.domain.calendar

import com.habitwork.app.core.time.TimeProvider
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Expands stored events into display occurrences for a day range and display
 * timezone. All-day events keep their day keys. Timed events convert from
 * their own timezone to [displayZone].
 */
object CalendarOccurrenceExpander {

    fun expand(
        event: CalendarEvent,
        rangeStartDayKey: String,
        rangeEndDayKey: String,
        displayZone: ZoneId,
    ): List<CalendarOccurrence> {
        val rangeStart = parseDay(rangeStartDayKey)
        val rangeEnd = parseDay(rangeEndDayKey)
        require(!rangeEnd.isBefore(rangeStart)) { "Range end must not be before range start" }
        val eventZone = event.zone
        val converted = displayZone.id != event.timezoneId
        val durationDays = event.durationDays
        val untilDate = event.recurrenceUntilDayKey?.let { CalendarEvent.parseDay(it) }

        if (event.allDay) {
            val searchFrom = rangeStart.minusDays(durationDays)
            val dates = CalendarRecurrenceCalculator.occurrenceStartDates(
                startDate = event.startDate,
                kind = event.recurrenceKind,
                fromDate = searchFrom,
                toDate = rangeEnd,
                intervalDays = event.recurrenceIntervalDays,
                weekdays = event.recurrenceWeekdays,
                untilDate = untilDate,
            )
            return dates
                .filter { start ->
                    val end = start.plusDays(durationDays)
                    !end.isBefore(rangeStart)
                }
                .map { start ->
                    val end = start.plusDays(durationDays)
                    CalendarOccurrence(
                        eventId = event.id,
                        startDayKey = formatDay(start),
                        startHour = null,
                        startMinute = null,
                        endDayKey = formatDay(end),
                        endHour = null,
                        endMinute = null,
                        allDay = true,
                        itemType = itemTypeOf(event),
                        title = event.title,
                        notes = event.notes,
                        location = event.location,
                        taskId = event.taskId,
                        timezoneId = event.timezoneId,
                        convertedTimezone = false,
                        recurrenceKind = event.recurrenceKind,
                    )
                }
        }

        val startTime = LocalTime.of(event.startHour ?: return emptyList(), event.startMinute ?: return emptyList())
        val endTime = LocalTime.of(event.endHour ?: return emptyList(), event.endMinute ?: return emptyList())
        val searchFrom = rangeStart.minusDays(durationDays + 1)
        val searchTo = rangeEnd.plusDays(1)
        val dates = CalendarRecurrenceCalculator.occurrenceStartDates(
            startDate = event.startDate,
            kind = event.recurrenceKind,
            fromDate = searchFrom,
            toDate = searchTo,
            intervalDays = event.recurrenceIntervalDays,
            weekdays = event.recurrenceWeekdays,
            untilDate = untilDate,
        )
        val rangeStartInstant = rangeStart.atStartOfDay(displayZone).toInstant()
        val rangeEndExclusive = rangeEnd.plusDays(1).atStartOfDay(displayZone).toInstant()
        val result = mutableListOf<CalendarOccurrence>()
        for (date in dates) {
            val startLocal = LocalDateTime.of(date, startTime)
            val endLocal = LocalDateTime.of(date.plusDays(durationDays), endTime)
            // Use explicit DST resolution: gap moves forward, overlap uses earlier offset.
            val startInstant = CalendarTimeZones.resolveLocalDateTime(startLocal, eventZone).toInstant()
            val endInstant = CalendarTimeZones.resolveLocalDateTime(endLocal, eventZone).toInstant()
            if (!intersects(startInstant, endInstant, rangeStartInstant, rangeEndExclusive)) continue
            val shownStart = startInstant.atZone(displayZone)
            val shownEnd = endInstant.atZone(displayZone)
            result.add(
                CalendarOccurrence(
                    eventId = event.id,
                    startDayKey = formatDay(shownStart.toLocalDate()),
                    startHour = shownStart.hour,
                    startMinute = shownStart.minute,
                    endDayKey = formatDay(shownEnd.toLocalDate()),
                    endHour = shownEnd.hour,
                    endMinute = shownEnd.minute,
                    allDay = false,
                    itemType = itemTypeOf(event),
                    title = event.title,
                    notes = event.notes,
                    location = event.location,
                    taskId = event.taskId,
                    timezoneId = event.timezoneId,
                    convertedTimezone = converted,
                    recurrenceKind = event.recurrenceKind,
                )
            )
        }
        return result
    }

    fun expandAll(
        events: List<CalendarEvent>,
        rangeStartDayKey: String,
        rangeEndDayKey: String,
        displayZone: ZoneId,
    ): List<CalendarOccurrence> {
        return events
            .flatMap { expand(it, rangeStartDayKey, rangeEndDayKey, displayZone) }
            .sortedWith(
                compareBy<CalendarOccurrence>(
                    { it.startDayKey },
                    { !it.allDay },
                    { it.startHour == null },
                    { it.startHour ?: 0 },
                    { it.startMinute ?: 0 },
                    { it.eventId },
                )
            )
    }

    private fun intersects(
        startInstant: Instant,
        endInstant: Instant,
        rangeStart: Instant,
        rangeEndExclusive: Instant,
    ): Boolean {
        if (!startInstant.isBefore(rangeEndExclusive)) return false
        if (endInstant.isAfter(rangeStart)) return true
        return startInstant == endInstant && !startInstant.isBefore(rangeStart)
    }

    private fun itemTypeOf(event: CalendarEvent): CalendarItemType =
        if (event.eventType == CalendarEventType.TIME_BLOCK) {
            CalendarItemType.TIME_BLOCK
        } else {
            CalendarItemType.EVENT
        }

    private fun parseDay(dayKey: String): LocalDate =
        LocalDate.parse(dayKey, TimeProvider.DAY_FORMATTER)

    private fun formatDay(date: LocalDate): String =
        date.format(TimeProvider.DAY_FORMATTER)
}
