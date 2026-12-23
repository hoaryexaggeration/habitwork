package com.habitwork.app.domain.focus

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusTimerEngineTest {

    private val wall = 1_000_000L
    private val elapsed = 10_000L
    private val boot = 42

    private fun countdown(seconds: Int = 60) = FocusSessionConfig(
        kind = FocusSessionKind.COUNTDOWN,
        focusSeconds = seconds,
        breakSeconds = 0,
        rounds = 1,
    )

    private fun pomodoro(focusMinutes: Int = 10, restMinutes: Int = 5, rounds: Int = 2) = FocusSessionConfig(
        kind = FocusSessionKind.POMODORO,
        focusSeconds = focusMinutes * 60,
        breakSeconds = restMinutes * 60,
        rounds = rounds,
    )

    private fun interval(work: Int = 5, rest: Int = 2, rounds: Int = 3) = FocusSessionConfig(
        kind = FocusSessionKind.INTERVAL,
        focusSeconds = work,
        breakSeconds = rest,
        rounds = rounds,
    )

    private fun stopwatch() = FocusSessionConfig(
        kind = FocusSessionKind.STOPWATCH,
        focusSeconds = 0,
        breakSeconds = 0,
        rounds = 1,
    )

    private fun start(config: FocusSessionConfig) = FocusTimerEngine.start(
        config = config,
        nowWallMillis = wall,
        nowElapsedMillis = elapsed,
        bootCount = boot,
        timezoneId = "UTC",
    )

    @Test
    fun classicPresetsMatchOwnerChoices() {
        assertEquals(8, FocusPresets.all.size)
        val pomodoroPreset = FocusPresets.all.first { it.id == "pomodoro_25_5_4" }
        assertEquals(25 * 60, pomodoroPreset.config.focusSeconds)
        assertEquals(5 * 60, pomodoroPreset.config.breakSeconds)
        assertEquals(4, pomodoroPreset.config.rounds)
        val countdownMinutes = FocusPresets.all
            .filter { it.config.kind == FocusSessionKind.COUNTDOWN }
            .map { it.config.focusSeconds / 60 }
        assertEquals(listOf(5, 15, 25, 45), countdownMinutes)
        val stopwatchPreset = FocusPresets.all.first { it.config.kind == FocusSessionKind.STOPWATCH }
        assertEquals(0, stopwatchPreset.config.focusSeconds)
        val intervalPreset = FocusPresets.all.first { it.config.kind == FocusSessionKind.INTERVAL }
        assertEquals(30, intervalPreset.config.focusSeconds)
        assertEquals(15, intervalPreset.config.breakSeconds)
        assertEquals(8, intervalPreset.config.rounds)
        val habitPreset = FocusPresets.all.first { it.config.kind == FocusSessionKind.HABIT }
        assertEquals(10 * 60, habitPreset.config.focusSeconds)
    }

    @Test(expected = IllegalArgumentException::class)
    fun countdownRejectsBreak() {
        FocusSessionConfig(FocusSessionKind.COUNTDOWN, 60, 5, 1)
    }

    @Test
    fun startCreatesRunningCountdownWithFullTime() {
        val session = start(countdown(60))
        assertEquals(FocusSessionStatus.RUNNING, session.status)
        assertEquals(FocusPhase.FOCUS, session.currentPhase)
        assertEquals(60_000L, FocusTimerEngine.remainingMillis(session, elapsed, boot))
        assertEquals(0L, FocusTimerEngine.totalElapsedMillis(session, elapsed, boot))
    }

    @Test
    fun wallClockJumpDoesNotChangeActiveTime() {
        val session = start(countdown(60))
        // Wall clock moved forward one hour, monotonic moved 10 seconds.
        val remaining = FocusTimerEngine.remainingMillis(session, elapsed + 10_000L, boot)
        assertEquals(50_000L, remaining)
        val reconciled = FocusTimerEngine.reconcile(session, wall + 3_600_000L, elapsed + 10_000L, boot)
        assertEquals(10_000L, reconciled.phaseElapsedMillis)
        assertEquals(wall + 3_600_000L, reconciled.lastResumedAtEpochMillis)
    }

    @Test
    fun countdownCompletesAtZeroAndCountsFullFocus() {
        val session = start(countdown(60))
        val done = FocusTimerEngine.reconcile(session, wall + 60_000L, elapsed + 60_000L, boot)
        assertEquals(FocusSessionStatus.COMPLETED, done.status)
        assertEquals(60_000L, done.elapsedMillis)
        assertEquals(60_000L, done.focusElapsedMillis)
        assertEquals(wall + 60_000L, done.endedAtEpochMillis)
    }

    @Test
    fun pauseStopsTimeAndAddsInterruption() {
        val session = start(countdown(60))
        val paused = FocusTimerEngine.pause(session, wall + 10_000L, elapsed + 10_000L, boot)
        assertEquals(FocusSessionStatus.PAUSED, paused.status)
        assertEquals(10_000L, paused.phaseElapsedMillis)
        assertEquals(1, paused.interruptionCount)
        assertNull(paused.lastResumedElapsedRealtime)
        // Ten minutes later while paused no time is added.
        assertEquals(50_000L, FocusTimerEngine.remainingMillis(paused, elapsed + 610_000L, boot))
        val resumed = FocusTimerEngine.resume(paused, wall + 610_000L, elapsed + 610_000L, boot)
        assertEquals(FocusSessionStatus.RUNNING, resumed.status)
        assertFalse(resumed.pausedAfterReboot)
        assertEquals(40_000L, FocusTimerEngine.remainingMillis(resumed, elapsed + 620_000L, boot))
    }

    @Test
    fun sameBootProcessDeathKeepsElapsedTime() {
        val session = start(countdown(60))
        // Process died and reopened after 30 seconds on the same boot.
        val recovered = FocusTimerEngine.reconcile(session, wall + 30_000L, elapsed + 30_000L, boot)
        assertEquals(FocusSessionStatus.RUNNING, recovered.status)
        assertEquals(30_000L, recovered.phaseElapsedMillis)
        assertEquals(30_000L, FocusTimerEngine.remainingMillis(recovered, elapsed + 30_000L, boot))
        assertFalse(recovered.pausedAfterReboot)
    }

    @Test
    fun processDeathPastPhaseEndAdvancesWhenReconciled() {
        val session = start(pomodoro(focusMinutes = 10, restMinutes = 5, rounds = 2))
        // 16 minutes later: 10m focus, 5m break, 1m into second focus.
        val recovered = FocusTimerEngine.reconcile(session, wall + 960_000L, elapsed + 960_000L, boot)
        assertEquals(FocusSessionStatus.RUNNING, recovered.status)
        assertEquals(2, recovered.currentRound)
        assertEquals(FocusPhase.FOCUS, recovered.currentPhase)
        assertEquals(60_000L, recovered.phaseElapsedMillis)
        assertEquals(600_000L, recovered.focusElapsedMillis)
        assertEquals(900_000L, recovered.elapsedMillis)
    }

    @Test
    fun rebootPausesAtSavedTimeAndMarksRecovery() {
        val session = start(countdown(60))
        val afterBoot = FocusTimerEngine.reconcile(session, wall + 500_000L, elapsed + 500_000L, boot + 1)
        assertEquals(FocusSessionStatus.PAUSED, afterBoot.status)
        assertTrue(afterBoot.pausedAfterReboot)
        assertEquals(0L, afterBoot.phaseElapsedMillis)
        assertEquals(0L, FocusTimerEngine.totalElapsedMillis(afterBoot, elapsed + 999_000L, boot + 1))
        assertEquals(60_000L, FocusTimerEngine.remainingMillis(afterBoot, elapsed + 999_000L, boot + 1))
    }

    @Test
    fun backwardsElapsedRealtimePausesAsReboot() {
        val session = start(countdown(60))
        val recovered = FocusTimerEngine.reconcile(session, wall + 1_000L, elapsed - 1_000L, boot)
        assertEquals(FocusSessionStatus.PAUSED, recovered.status)
        assertTrue(recovered.pausedAfterReboot)
    }

    @Test
    fun rebootDoesNotAddTimeToPartiallyElapsedPhase() {
        val running = FocusTimerEngine.reconcile(start(countdown(60)), wall + 10_000L, elapsed + 10_000L, boot)
        assertEquals(10_000L, running.phaseElapsedMillis)
        val paused = FocusTimerEngine.pause(running, wall + 10_000L, elapsed + 10_000L, boot)
        assertEquals(10_000L, paused.phaseElapsedMillis)
        val afterReboot = FocusTimerEngine.reconcile(paused, wall + 40_000L, elapsed + 40_000L, boot + 1)
        assertEquals(FocusSessionStatus.PAUSED, afterReboot.status)
        assertEquals(10_000L, afterReboot.phaseElapsedMillis)
    }

    @Test
    fun pomodoroAlternatesFocusAndBreakThenCompletesAfterLastFocus() {
        val session = start(pomodoro(focusMinutes = 10, restMinutes = 5, rounds = 2))
        val break1 = FocusTimerEngine.reconcile(session, wall + 600_000L, elapsed + 600_000L, boot)
        assertEquals(1, break1.currentRound)
        assertEquals(FocusPhase.BREAK, break1.currentPhase)
        assertEquals(FocusSessionStatus.RUNNING, break1.status)
        val focus2 = FocusTimerEngine.reconcile(session, wall + 900_000L, elapsed + 900_000L, boot)
        assertEquals(2, focus2.currentRound)
        assertEquals(FocusPhase.FOCUS, focus2.currentPhase)
        val done = FocusTimerEngine.reconcile(session, wall + 1_500_000L, elapsed + 1_500_000L, boot)
        assertEquals(FocusSessionStatus.COMPLETED, done.status)
        assertEquals(1_200_000L, done.focusElapsedMillis)
        assertEquals(1_500_000L, done.elapsedMillis)
    }

    @Test
    fun intervalCreatesWorkAndRestPhasesAcrossRounds() {
        val session = start(interval(work = 5, rest = 2, rounds = 3))
        val rest1 = FocusTimerEngine.reconcile(session, wall + 5_000L, elapsed + 5_000L, boot)
        assertEquals(FocusPhase.BREAK, rest1.currentPhase)
        assertEquals(1, rest1.currentRound)
        val work2 = FocusTimerEngine.reconcile(session, wall + 7_000L, elapsed + 7_000L, boot)
        assertEquals(FocusPhase.FOCUS, work2.currentPhase)
        assertEquals(2, work2.currentRound)
        val done = FocusTimerEngine.reconcile(session, wall + 19_000L, elapsed + 19_000L, boot)
        assertEquals(FocusSessionStatus.COMPLETED, done.status)
        assertEquals(15_000L, done.focusElapsedMillis)
        assertEquals(19_000L, done.elapsedMillis)
    }

    @Test
    fun skipFocusMovesToBreakAndKeepsElapsedFocus() {
        val session = start(pomodoro(focusMinutes = 10, restMinutes = 5, rounds = 2))
        val skipped = FocusTimerEngine.skip(session, wall + 4_000L, elapsed + 4_000L, boot)
        assertEquals(FocusSessionStatus.RUNNING, skipped.status)
        assertEquals(FocusPhase.BREAK, skipped.currentPhase)
        assertEquals(1, skipped.currentRound)
        assertEquals(4_000L, skipped.focusElapsedMillis)
        assertEquals(0L, skipped.phaseElapsedMillis)
    }

    @Test
    fun skipLastFocusCompletesSession() {
        val session = start(countdown(60))
        val skipped = FocusTimerEngine.skip(session, wall + 10_000L, elapsed + 10_000L, boot)
        assertEquals(FocusSessionStatus.COMPLETED, skipped.status)
        assertEquals(10_000L, skipped.focusElapsedMillis)
    }

    @Test
    fun skipBreakMovesToNextRound() {
        val breakSession = FocusTimerEngine.reconcile(
            start(pomodoro(focusMinutes = 10, restMinutes = 5, rounds = 2)),
            wall + 600_000L,
            elapsed + 600_000L,
            boot,
        )
        val skipped = FocusTimerEngine.skip(breakSession, wall + 630_000L, elapsed + 630_000L, boot)
        assertEquals(FocusPhase.FOCUS, skipped.currentPhase)
        assertEquals(2, skipped.currentRound)
        assertEquals(600_000L, skipped.focusElapsedMillis)
    }

    @Test
    fun stopwatchCountsUpAndCompletesOnlyOnAction() {
        val session = start(stopwatch())
        assertNull(FocusTimerEngine.remainingMillis(session, elapsed + 3_000_000L, boot))
        val reconciled = FocusTimerEngine.reconcile(session, wall + 3_000_000L, elapsed + 3_000_000L, boot)
        assertEquals(FocusSessionStatus.RUNNING, reconciled.status)
        assertEquals(3_000_000L, FocusTimerEngine.totalFocusElapsedMillis(reconciled, elapsed + 3_000_000L, boot))
        val done = FocusTimerEngine.complete(reconciled, wall + 3_000_000L, elapsed + 3_000_000L, boot)
        assertEquals(FocusSessionStatus.COMPLETED, done.status)
        assertEquals(3_000_000L, done.focusElapsedMillis)
    }

    @Test
    fun cancelSavesCancelledSessionWithElapsedTime() {
        val session = start(countdown(60))
        val cancelled = FocusTimerEngine.cancel(session, wall + 20_000L, elapsed + 20_000L, boot)
        assertEquals(FocusSessionStatus.CANCELLED, cancelled.status)
        assertEquals(20_000L, cancelled.focusElapsedMillis)
        assertFalse(cancelled.isActive)
    }

    @Test
    fun manualCompleteCountsTimeSpentSoFar() {
        val session = start(countdown(60))
        val done = FocusTimerEngine.complete(session, wall + 15_000L, elapsed + 15_000L, boot)
        assertEquals(FocusSessionStatus.COMPLETED, done.status)
        assertEquals(15_000L, done.focusElapsedMillis)
    }

    @Test
    fun timedPhaseElapsedCapsAtPhaseDuration() {
        val session = start(countdown(60))
        val total = FocusTimerEngine.totalElapsedMillis(session, elapsed + 120_000L, boot)
        assertEquals(60_000L, total)
    }

    @Test
    fun statisticsCountCompletedSessionsOnly() {
        val day = LocalDate.of(2026, 12, 20)
        val zone = ZoneId.of("UTC")
        val endMillis = day.atStartOfDay(zone).plusHours(12).toInstant().toEpochMilli()
        val completed = FocusSession(
            id = 1,
            kind = FocusSessionKind.COUNTDOWN,
            status = FocusSessionStatus.COMPLETED,
            focusSeconds = 1500,
            breakSeconds = 0,
            rounds = 1,
            focusElapsedMillis = 1_500_000,
            interruptionCount = 2,
            timezoneId = "UTC",
            startedAtEpochMillis = endMillis - 1_500_000,
            endedAtEpochMillis = endMillis,
        )
        val cancelled = completed.copy(
            id = 2,
            status = FocusSessionStatus.CANCELLED,
            focusElapsedMillis = 600_000,
            interruptionCount = 5,
            endedAtEpochMillis = endMillis + 1_000,
        )
        val stats = FocusStatisticsCalculator.calculate(
            sessions = listOf(completed, cancelled),
            today = day,
            weekStart = LocalDate.of(2026, 12, 14),
            weekEnd = LocalDate.of(2026, 12, 20),
        )
        assertEquals(1, stats.completedSessions)
        assertEquals(1_500_000L, stats.totalFocusMillis)
        assertEquals(1_500_000L, stats.todayFocusMillis)
        assertEquals(1_500_000L, stats.weekFocusMillis)
        assertEquals(1_500_000L, stats.averageFocusMillis)
        assertEquals(2, stats.totalInterruptions)
    }
}
