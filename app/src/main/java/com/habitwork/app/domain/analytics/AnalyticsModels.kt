package com.habitwork.app.domain.analytics

import java.time.LocalDate

/**
 * Inclusive local-date range used by every analytics formula.
 */
data class AnalyticsRange(
    val start: LocalDate,
    val endInclusive: LocalDate,
) {
    init {
        require(!endInclusive.isBefore(start)) { "Range end must not be before start" }
    }

    val dayCount: Int
        get() = (endInclusive.toEpochDay() - start.toEpochDay() + 1).toInt()

    fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(endInclusive)

    fun dates(): List<LocalDate> {
        val result = ArrayList<LocalDate>(dayCount)
        var date = start
        while (!date.isAfter(endInclusive)) {
            result += date
            date = date.plusDays(1)
        }
        return result
    }

    companion object {
        const val MAX_DAYS = 3660

        /** Range of [days] days that ends on [today]. */
        fun lastDays(today: LocalDate, days: Int): AnalyticsRange {
            require(days in 1..MAX_DAYS) { "Days must be 1 to $MAX_DAYS" }
            return AnalyticsRange(today.minusDays((days - 1).toLong()), today)
        }

        /** Range of [days] complete days that ends yesterday. */
        fun daysEndingBefore(today: LocalDate, days: Int): AnalyticsRange {
            require(days in 1..MAX_DAYS) { "Days must be 1 to $MAX_DAYS" }
            val end = today.minusDays(1)
            return AnalyticsRange(end.minusDays((days - 1).toLong()), end)
        }
    }
}

data class DailyCount(
    val date: LocalDate,
    val count: Int,
)

data class DailyDuration(
    val date: LocalDate,
    val millis: Long,
)

/** One mood value for a local day. A null mood means the day was not rated. */
data class MoodRecord(
    val date: LocalDate,
    val mood: Int?,
)

data class MoodPoint(
    val date: LocalDate,
    val mood: Int,
)

data class MoodTrend(
    val points: List<MoodPoint> = emptyList(),
    val ratedDays: Int = 0,
    val averageMood: Double? = null,
    val bestMood: Int? = null,
    val lowestMood: Int? = null,
) {
    val hasData: Boolean
        get() = ratedDays > 0
}
