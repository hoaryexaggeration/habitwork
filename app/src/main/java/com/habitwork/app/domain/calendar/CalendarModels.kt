package com.habitwork.app.domain.calendar

import com.habitwork.app.core.time.TimeProvider
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

enum class CalendarEventType { EVENT, TIME_BLOCK }

enum class CalendarRecurrenceKind { NONE, DAILY, WEEKDAYS, EVERY_N_DAYS, MONTHLY }

enum class CalendarItemType { EVENT, TIME_BLOCK, TASK, HABIT, FOCUS }

/**
 * A calendar event in its own timezone.
 *
 * All-day events have null times and an inclusive [endDayKey].
 * Timed events store local date and time in [timezoneId].
 */
data class CalendarEvent(
    val id: Long = 0,
    val title: String,
    val notes: String = "",
    val location: String = "",
    val eventType: CalendarEventType = CalendarEventType.EVENT,
    val startDayKey: String,
    val startHour: Int? = null,
    val startMinute: Int? = null,
    val endDayKey: String = startDayKey,
    val endHour: Int? = null,
    val endMinute: Int? = null,
    val allDay: Boolean = false,
    val timezoneId: String = "UTC",
    val taskId: Long? = null,
    val recurrenceKind: CalendarRecurrenceKind = CalendarRecurrenceKind.NONE,
    val recurrenceIntervalDays: Int = 1,
    val recurrenceWeekdays: Set<DayOfWeek> = emptySet(),
    val recurrenceUntilDayKey: String? = null,
    val recurrenceSeriesId: String? = null,
    val reminderMinutesBefore: Int? = null,
    val createdAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
) {
    init {
        require(title.isNotBlank() && title.length <= 120) {
            "Event title must be 1 to 120 characters"
        }
        require(notes.length <= 2000) { "Event notes are too long" }
        require(location.length <= 200) { "Event location is too long" }
        val startDate = parseDay(startDayKey)
        val endDate = parseDay(endDayKey)
        require(!endDate.isBefore(startDate)) { "Event end day must not be before start day" }
        val startH = startHour
        val startM = startMinute
        val endH = endHour
        val endM = endMinute
        if (allDay) {
            require(startH == null && startM == null && endH == null && endM == null) {
                "All-day events must not have start or end times"
            }
        } else {
            require(startH != null && startM != null && endH != null && endM != null) {
                "Timed events need start and end times"
            }
            require(startH in 0..23 && startM in 0..59) {
                "Event start time is invalid"
            }
            require(endH in 0..23 && endM in 0..59) {
                "Event end time is invalid"
            }
            val start = LocalDateTime.of(startDate, LocalTime.of(startH, startM))
            val end = LocalDateTime.of(endDate, LocalTime.of(endH, endM))
            require(!end.isBefore(start)) { "Event end must not be before start" }
        }
        ZoneId.of(timezoneId)
        require(recurrenceIntervalDays in 1..365) {
            "Recurrence interval must be 1 to 365 days"
        }
        recurrenceUntilDayKey?.let { until ->
            require(!parseDay(until).isBefore(startDate)) {
                "Recurrence end must not be before event start"
            }
        }
        reminderMinutesBefore?.let { minutes ->
            require(!allDay) { "All-day events have no reminder in Phase 05" }
            require(minutes in 0..60) { "Reminder must be 0 to 60 minutes before start" }
        }
        require(taskId == null || taskId > 0) { "Linked task id must be positive" }
    }

    val zone: ZoneId get() = ZoneId.of(timezoneId)

    val startDate: LocalDate get() = parseDay(startDayKey)

    val endDate: LocalDate get() = parseDay(endDayKey)

    val isRecurring: Boolean get() = recurrenceKind != CalendarRecurrenceKind.NONE

    val durationDays: Long get() = endDate.toEpochDay() - startDate.toEpochDay()

    companion object {
        fun parseDay(dayKey: String): LocalDate =
            LocalDate.parse(dayKey, TimeProvider.DAY_FORMATTER)
    }
}

/** One shown stop of an event, converted to the display timezone for timed events. */
data class CalendarOccurrence(
    val eventId: Long,
    val startDayKey: String,
    val startHour: Int?,
    val startMinute: Int?,
    val endDayKey: String,
    val endHour: Int?,
    val endMinute: Int?,
    val allDay: Boolean,
    val itemType: CalendarItemType,
    val title: String,
    val notes: String = "",
    val location: String = "",
    val taskId: Long? = null,
    val timezoneId: String,
    val convertedTimezone: Boolean = false,
    val recurrenceKind: CalendarRecurrenceKind = CalendarRecurrenceKind.NONE,
)

/** A read-only calendar entry from a task or habit reminder. */
data class CalendarTaskInput(
    val id: Long,
    val title: String,
    val dayKey: String,
    val hour: Int? = null,
    val minute: Int? = null,
    val done: Boolean = false,
    val archived: Boolean = false,
    val listName: String? = null,
)

data class CalendarHabitInput(
    val reminderId: Long,
    val habitId: Long,
    val title: String,
    val hour: Int,
    val minute: Int,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val enabled: Boolean = true,
)

/** A read-only calendar entry from a focus session. */
data class CalendarFocusInput(
    val sessionId: Long,
    val title: String,
    val startDayKey: String,
    val startHour: Int,
    val startMinute: Int,
    val endDayKey: String,
    val endHour: Int,
    val endMinute: Int,
)

/** One item shown in a calendar view. */
data class CalendarItem(
    val key: String,
    val itemType: CalendarItemType,
    val title: String,
    val startDayKey: String,
    val startHour: Int? = null,
    val startMinute: Int? = null,
    val endDayKey: String = startDayKey,
    val endHour: Int? = null,
    val endMinute: Int? = null,
    val allDay: Boolean = false,
    val notes: String = "",
    val location: String = "",
    val eventId: Long? = null,
    val taskId: Long? = null,
    val habitId: Long? = null,
    val listName: String? = null,
    val done: Boolean = false,
    val timezoneId: String? = null,
    val convertedTimezone: Boolean = false,
    val recurrenceKind: CalendarRecurrenceKind = CalendarRecurrenceKind.NONE,
    val linkedTaskTitle: String? = null,
) {
    val isBlock: Boolean
        get() = itemType == CalendarItemType.EVENT || itemType == CalendarItemType.TIME_BLOCK

    val spansMultipleDays: Boolean
        get() = endDayKey > startDayKey

    /** True when this item is visible on [dayKey], including each day of a multi-day span. */
    fun coversDay(dayKey: String): Boolean =
        dayKey >= startDayKey && dayKey <= endDayKey

    /** All day keys this item is visible on, from start day through end day. */
    fun coveredDayKeys(): List<String> {
        if (!spansMultipleDays) return listOf(startDayKey)
        val start = CalendarEvent.parseDay(startDayKey)
        val end = CalendarEvent.parseDay(endDayKey)
        val keys = mutableListOf<String>()
        var date = start
        while (!date.isAfter(end)) {
            keys.add(date.format(TimeProvider.DAY_FORMATTER))
            date = date.plusDays(1)
        }
        return keys
    }
}

/**
 * A calendar day with its visible items. Used by views to group items by day.
 */
data class CalendarDay(
    val dayKey: String,
    val items: List<CalendarItem> = emptyList(),
) {
    val date: LocalDate get() = CalendarEvent.parseDay(dayKey)

    val isEmpty: Boolean get() = items.isEmpty()

    val allDayItems: List<CalendarItem> get() = items.filter { it.allDay }

    val timedItems: List<CalendarItem> get() = items.filter { !it.allDay }
}

/**
 * Timezone-aware date/time helpers for calendar events.
 */
object CalendarTimeZones {
    /** Converts an instant to a day key in the given zone. */
    fun dayKeyOf(instant: Instant, zone: ZoneId): String =
        instant.atZone(zone).toLocalDate().format(TimeProvider.DAY_FORMATTER)

    /** Converts an instant to hour and minute in the given zone. */
    fun timeOf(instant: Instant, zone: ZoneId): Pair<Int, Int> {
        val local = instant.atZone(zone).toLocalTime()
        return local.hour to local.minute
    }

    /** Returns true when the event zone differs from the display zone. */
    fun isConverted(eventZone: ZoneId, displayZone: ZoneId): Boolean =
        eventZone.id != displayZone.id

    /**
     * Resolves a local date-time in a zone. For a DST gap (non-existent time)
     * it uses the later offset (moves forward). For a DST overlap (ambiguous
     * time) it uses the earlier offset. This matches the calendar plan rules.
     */
    fun resolveLocalDateTime(local: LocalDateTime, zone: ZoneId): ZonedDateTime =
        local.atZone(zone)
}

/**
 * Groups a list of CalendarItems into CalendarDay objects, sorted by day key.
 */
fun List<CalendarItem>.toCalendarDays(): List<CalendarDay> =
    groupBy { it.startDayKey }
        .map { (dayKey, items) -> CalendarDay(dayKey, items.sortedBy { it.startHour ?: 0 }) }
        .sortedBy { it.dayKey }

internal fun localDateTimeOf(dayKey: String, hour: Int?, minute: Int?): LocalDateTime? {
    if (hour == null || minute == null) return null
    val day = CalendarEvent.parseDay(dayKey)
    return LocalDateTime.of(day, LocalTime.of(hour, minute))
}
