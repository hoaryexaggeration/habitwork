package com.habitwork.app.domain.focus

import com.habitwork.app.core.time.TimeProvider
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

object FocusStatisticsCalculator {
    /**
     * Counts completed sessions only. Cancelled sessions are not mixed into
     * completed focus totals. Day buckets use each session's saved timezone.
     */
    fun calculate(
        sessions: List<FocusSession>,
        today: LocalDate,
        weekStart: LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
        weekEnd: LocalDate = today,
    ): FocusStatistics {
        val completed = sessions.filter {
            it.status == FocusSessionStatus.COMPLETED && it.endedAtEpochMillis != null
        }
        val total = completed.sumOf { it.focusElapsedMillis }
        var todayTotal = 0L
        var weekTotal = 0L
        for (session in completed) {
            val day = dayOf(session)
            if (day == today) todayTotal += session.focusElapsedMillis
            if (!day.isBefore(weekStart) && !day.isAfter(weekEnd)) {
                weekTotal += session.focusElapsedMillis
            }
        }
        val count = completed.size
        return FocusStatistics(
            todayFocusMillis = todayTotal,
            weekFocusMillis = weekTotal,
            completedSessions = count,
            totalFocusMillis = total,
            averageFocusMillis = if (count == 0) 0L else total / count,
            totalInterruptions = completed.sumOf { it.interruptionCount },
        )
    }

    private fun dayOf(session: FocusSession): LocalDate =
        Instant.ofEpochMilli(session.endedAtEpochMillis ?: session.startedAtEpochMillis)
            .atZone(ZoneId.of(session.timezoneId))
            .toLocalDate()
}
