package com.habitwork.app.domain.focus

/** Progress within the current focus phase, from 0 to 1. Stopwatch has no fixed phase. */
object FocusProgress {

    fun phaseFraction(
        session: FocusSession,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): Float {
        val duration = session.currentPhaseDurationMillis ?: return 0f
        if (duration <= 0L) return 0f
        val elapsed = FocusTimerEngine.elapsedInPhaseMillis(
            session = session,
            nowElapsedMillis = nowElapsedMillis,
            bootCount = bootCount,
        )
        return (elapsed.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }
}
