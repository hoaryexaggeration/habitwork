package com.habitwork.app.domain.focus

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusProgressTest {

    private fun runningSession(
        kind: FocusSessionKind = FocusSessionKind.COUNTDOWN,
        focusSeconds: Int = 100,
        breakSeconds: Int = 0,
        currentPhase: FocusPhase = FocusPhase.FOCUS,
    ): FocusSession = FocusSession(
        kind = kind,
        focusSeconds = focusSeconds,
        breakSeconds = breakSeconds,
        rounds = 1,
        currentPhase = currentPhase,
        lastResumedElapsedRealtime = 1_000L,
        lastBootCount = 3,
    )

    @Test
    fun progressGrowsFromElapsedTime() {
        val session = runningSession(focusSeconds = 100)
        assertEquals(0f, FocusProgress.phaseFraction(session, 1_000L, 3), 0.0001f)
        assertEquals(0.25f, FocusProgress.phaseFraction(session, 26_000L, 3), 0.0001f)
        assertEquals(0.5f, FocusProgress.phaseFraction(session, 51_000L, 3), 0.0001f)
    }

    @Test
    fun progressIsCappedAtOne() {
        val session = runningSession(focusSeconds = 100)
        assertEquals(1f, FocusProgress.phaseFraction(session, 500_000L, 3), 0.0001f)
    }

    @Test
    fun pausedSessionUsesSavedPhaseElapsed() {
        val session = runningSession(focusSeconds = 100).copy(
            status = FocusSessionStatus.PAUSED,
            phaseElapsedMillis = 40_000L,
            lastResumedElapsedRealtime = null,
            lastBootCount = null,
        )
        assertEquals(0.4f, FocusProgress.phaseFraction(session, 999_000L, 3), 0.0001f)
    }

    @Test
    fun stopwatchHasNoFixedProgress() {
        val session = runningSession(kind = FocusSessionKind.STOPWATCH, focusSeconds = 0)
        assertEquals(0f, FocusProgress.phaseFraction(session, 90_000L, 3), 0.0001f)
    }
}
