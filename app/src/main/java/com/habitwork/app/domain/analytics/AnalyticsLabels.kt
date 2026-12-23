package com.habitwork.app.domain.analytics

/**
 * Plain-language labels shown next to analytics values so every number has a
 * clear meaning.
 */
object AnalyticsLabels {
    const val MOOD_AVERAGE =
        "Average of rated days only. Days without a mood rating are skipped."

    const val HABIT_COMPLETION_RATE =
        "Completed scheduled days divided by scheduled days in the range. " +
            "Today counts only when completed. Frozen days count as scheduled, not completed."

    const val STREAK_TREND =
        "Current streak today compared with the streak 7 days ago, from schedules and real history."

    const val TASK_THROUGHPUT =
        "Tasks with a completion date in the range. Older completed tasks without a " +
            "completion date are counted separately."

    const val FOCUS_TOTAL =
        "Completed focus sessions only. Cancelled and active sessions are not included."

    const val ACHIEVEMENTS =
        "Achievements use real history only. No unlock dates are invented."

    const val EMPTY_HISTORY =
        "Not enough history yet. Values appear after you record real entries."
}
