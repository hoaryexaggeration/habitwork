package com.habitwork.app.domain.analytics

/**
 * Mood trend formula.
 *
 * Only ratings in the range and in 1..10 are used. A day without a rating is
 * skipped and never filled with a guess. If one day has more than one record,
 * the latest record in the input list wins.
 */
object MoodTrendCalculator {
    const val MIN_MOOD = 1
    const val MAX_MOOD = 10

    fun calculate(records: List<MoodRecord>, range: AnalyticsRange): MoodTrend {
        val byDate = linkedMapOf<java.time.LocalDate, MoodPoint>()
        for (record in records) {
            if (!range.contains(record.date)) continue
            val mood = record.mood ?: continue
            if (mood !in MIN_MOOD..MAX_MOOD) continue
            byDate[record.date] = MoodPoint(record.date, mood)
        }
        val points = byDate.values.sortedBy { it.date }
        if (points.isEmpty()) return MoodTrend()
        return MoodTrend(
            points = points,
            ratedDays = points.size,
            averageMood = points.sumOf { it.mood }.toDouble() / points.size,
            bestMood = points.maxOf { it.mood },
            lowestMood = points.minOf { it.mood },
        )
    }
}
