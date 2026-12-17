package com.habitwork.app.domain.habit

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class CompletionDayStatus {
    COMPLETED,
    FROZEN,
    MISSED,
    DUE_TODAY,
    SCHEDULED,
    NOT_SCHEDULED,
}

data class HabitDayRecord(
    val date: LocalDate,
    val status: CompletionDayStatus,
)

data class HabitHistoryProjection(
    val today: LocalDate,
    val todayScheduled: Boolean,
    val completedToday: Boolean,
    val todayStatus: CompletionDayStatus?,
    val recentDays: List<HabitDayRecord>,
)

/**
 * Pure completion rules for routine habits.
 *
 * Rules:
 * - A completion row wins over the current schedule (history stays visible).
 * - A past scheduled day is missed only after that day ends.
 * - Today is due, not missed.
 * - A frozen day is not missed and is not a completion.
 */
object CompletionEngine {

    fun statusFor(
        date: LocalDate,
        today: LocalDate,
        isScheduled: Boolean,
        isCompleted: Boolean,
        isFrozen: Boolean = false,
    ): CompletionDayStatus {
        if (isCompleted) return CompletionDayStatus.COMPLETED
        if (!isScheduled) return CompletionDayStatus.NOT_SCHEDULED
        if (isFrozen) return CompletionDayStatus.FROZEN
        if (date.isAfter(today)) return CompletionDayStatus.SCHEDULED
        if (date == today) return CompletionDayStatus.DUE_TODAY
        return CompletionDayStatus.MISSED
    }

    fun historyFor(
        schedules: List<ScheduleRule>,
        completedDates: Set<LocalDate>,
        frozenDates: Set<LocalDate>,
        fromInclusive: LocalDate,
        toInclusive: LocalDate,
        today: LocalDate,
    ): List<HabitDayRecord> {
        if (toInclusive.isBefore(fromInclusive)) return emptyList()
        val result = mutableListOf<HabitDayRecord>()
        var date = fromInclusive
        while (!date.isAfter(toInclusive)) {
            val scheduled = schedules.any { it.isScheduledOn(date) }
            result += HabitDayRecord(
                date = date,
                status = statusFor(
                    date = date,
                    today = today,
                    isScheduled = scheduled,
                    isCompleted = date in completedDates,
                    isFrozen = date in frozenDates,
                ),
            )
            date = date.plusDays(1)
        }
        return result
    }

    /** Past scheduled days with no completion and no freeze. Today is never missed. */
    fun missedDates(
        fromInclusive: LocalDate,
        toInclusive: LocalDate,
        today: LocalDate,
        schedules: List<ScheduleRule>,
        completedDates: Set<LocalDate>,
        frozenDates: Set<LocalDate> = emptySet(),
    ): List<LocalDate> {
        if (toInclusive.isBefore(fromInclusive)) return emptyList()
        val result = mutableListOf<LocalDate>()
        var date = fromInclusive
        while (!date.isAfter(toInclusive)) {
            if (date.isBefore(today) &&
                date !in completedDates &&
                date !in frozenDates &&
                schedules.any { it.isScheduledOn(date) }
            ) {
                result += date
            }
            date = date.plusDays(1)
        }
        return result
    }
}

object HabitCompletionProjector {

    fun todayFor(
        schedules: List<HabitSchedule>,
        nowInstant: Instant,
        fallbackZoneId: String,
    ): LocalDate {
        val zoneId = StreakEngine.currentSchedule(schedules)?.timezoneId ?: fallbackZoneId
        return nowInstant.atZone(ZoneId.of(zoneId)).toLocalDate()
    }

    fun project(
        isRoutine: Boolean,
        schedules: List<HabitSchedule>,
        completedDates: Set<LocalDate>,
        frozenDates: Set<LocalDate>,
        nowInstant: Instant,
        fallbackZoneId: String,
        days: Int = 14,
    ): HabitHistoryProjection {
        require(days >= 1) { "days must be at least 1" }
        val today = todayFor(schedules, nowInstant, fallbackZoneId)
        if (!isRoutine) {
            return HabitHistoryProjection(
                today = today,
                todayScheduled = false,
                completedToday = false,
                todayStatus = null,
                recentDays = emptyList(),
            )
        }
        val rules = schedules.map { it.rule }
        val todayScheduled = rules.any { it.isScheduledOn(today) }
        val completedToday = today in completedDates
        val todayStatus = CompletionEngine.statusFor(
            date = today,
            today = today,
            isScheduled = todayScheduled,
            isCompleted = completedToday,
            isFrozen = today in frozenDates,
        )
        val recentDays = CompletionEngine.historyFor(
            schedules = rules,
            completedDates = completedDates,
            frozenDates = frozenDates,
            fromInclusive = today.minusDays((days - 1).toLong()),
            toInclusive = today,
            today = today,
        )
        return HabitHistoryProjection(
            today = today,
            todayScheduled = todayScheduled,
            completedToday = completedToday,
            todayStatus = todayStatus,
            recentDays = recentDays,
        )
    }
}
