package com.habitwork.app.domain.reminder

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Finds the next reminder instant strictly after a given instant.
 *
 * Empty weekdays means every day. The result uses local wall-clock time in the
 * given zone. A time in a daylight-saving gap shifts forward by the gap size.
 * A time in a daylight-saving overlap picks the earliest valid instant after
 * [after].
 */
object NextOccurrenceCalculator {

    fun nextOccurrence(
        after: Instant,
        hour: Int,
        minute: Int,
        weekdays: Set<DayOfWeek>,
        zone: ZoneId,
    ): Instant {
        require(hour in 0..23) { "hour must be 0 to 23" }
        require(minute in 0..59) { "minute must be 0 to 59" }
        var date = after.atZone(zone).toLocalDate()
        var checked = 0
        while (checked < 8) {
            if (weekdays.isEmpty() || date.dayOfWeek in weekdays) {
                val local = LocalDateTime.of(date, LocalTime.of(hour, minute))
                val offsets = zone.rules.getValidOffsets(local)
                val candidates = if (offsets.isEmpty()) {
                    listOf(local.atZone(zone).toInstant())
                } else {
                    offsets.map { local.toInstant(it) }
                }
                val next = candidates.filter { it.isAfter(after) }.minOrNull()
                if (next != null) return next
            }
            date = date.plusDays(1)
            checked += 1
        }
        error("No reminder occurrence found within 8 days")
    }
}
