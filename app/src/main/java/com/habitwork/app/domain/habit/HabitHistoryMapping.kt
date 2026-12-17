package com.habitwork.app.domain.habit

import com.habitwork.app.data.db.HabitScheduleEntity
import java.time.DayOfWeek

/** Encodes weekdays as sorted ISO day numbers ("1" = Monday to "7" = Sunday). */
object WeekdayCodec {
    fun encode(days: Set<DayOfWeek>): String =
        days.map { it.value }.distinct().sorted().joinToString(",")

    fun decode(value: String): Set<DayOfWeek> {
        if (value.isBlank()) return emptySet()
        return value.split(",").map { token ->
            val day = token.trim().toIntOrNull()
                ?: throw IllegalArgumentException("Invalid weekday value: $token")
            if (day !in 1..7) {
                throw IllegalArgumentException("Invalid weekday value: $token")
            }
            DayOfWeek.of(day)
        }.toSet()
    }
}

fun HabitScheduleEntity.toHabitSchedule(): HabitSchedule = HabitSchedule(
    id = id,
    habitId = habitId,
    rule = ScheduleRule(
        kind = kind,
        effectiveFrom = effectiveFrom,
        intervalDays = intervalDays,
        weekdays = WeekdayCodec.decode(weekdays),
        effectiveUntil = effectiveUntil,
    ),
    timezoneId = timezoneId,
)
