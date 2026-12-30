package com.habitwork.app.domain.habit

/** Detects the highest milestone crossed between two best-streak values. */
object MilestoneCelebrationDetector {

    /** Returns the highest milestone newly reached, or null when none was crossed. */
    fun newlyReached(previousBestDays: Int, newBestDays: Int): Int? {
        if (newBestDays <= previousBestDays) return null
        return HabitStatisticsEngine.MILESTONES.lastOrNull { days ->
            days > previousBestDays && days <= newBestDays
        }
    }
}
