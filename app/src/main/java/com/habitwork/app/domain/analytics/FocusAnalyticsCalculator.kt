package com.habitwork.app.domain.analytics

import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionStatus
import java.time.Instant
import java.time.ZoneId

data class FocusTotals(
    val completedSessions: Int = 0,
    val totalFocusMillis: Long = 0L,
    val averageFocusMillis: Long = 0L,
    val totalInterruptions: Int = 0,
    val dailyFocusMillis: List<DailyDuration> = emptyList(),
) {
    val hasFocusData: Boolean
        get() = completedSessions > 0
}

/**
 * Focus totals formula.
 *
 * Only completed sessions with an end time count. Each session is placed on
 * the local date of its saved timezone. Cancelled, running and paused sessions
 * are excluded. Average is total focus time divided by completed sessions.
 */
object FocusAnalyticsCalculator {

    fun calculate(sessions: List<FocusSession>, range: AnalyticsRange): FocusTotals {
        val totalsByDay = range.dates().associateWith { 0L }.toMutableMap()
        var count = 0
        var total = 0L
        var interruptions = 0

        for (session in sessions) {
            if (session.status != FocusSessionStatus.COMPLETED) continue
            val endedAt = session.endedAtEpochMillis ?: continue
            val day = Instant.ofEpochMilli(endedAt)
                .atZone(ZoneId.of(session.timezoneId))
                .toLocalDate()
            if (!range.contains(day)) continue
            count++
            total += session.focusElapsedMillis
            interruptions += session.interruptionCount
            totalsByDay[day] = (totalsByDay[day] ?: 0L) + session.focusElapsedMillis
        }

        return FocusTotals(
            completedSessions = count,
            totalFocusMillis = total,
            averageFocusMillis = if (count == 0) 0L else total / count,
            totalInterruptions = interruptions,
            dailyFocusMillis = totalsByDay.entries
                .sortedBy { it.key }
                .map { DailyDuration(date = it.key, millis = it.value) },
        )
    }
}
