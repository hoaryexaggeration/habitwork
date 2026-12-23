package com.habitwork.app.domain.focus

/**
 * Pure focus timer state machine.
 *
 * Active elapsed time uses monotonic elapsed realtime only. Wall-clock values
 * are checkpoints for display and are never used to measure active duration.
 */
object FocusTimerEngine {

    fun start(
        config: FocusSessionConfig,
        nowWallMillis: Long,
        nowElapsedMillis: Long,
        bootCount: Int?,
        timezoneId: String,
        linkedTaskId: Long? = null,
        linkedHabitId: Long? = null,
    ): FocusSession = FocusSession(
        kind = config.kind,
        status = FocusSessionStatus.RUNNING,
        focusSeconds = config.focusSeconds,
        breakSeconds = config.breakSeconds,
        rounds = config.rounds,
        currentRound = 1,
        currentPhase = FocusPhase.FOCUS,
        elapsedMillis = 0,
        focusElapsedMillis = 0,
        phaseElapsedMillis = 0,
        interruptionCount = 0,
        linkedTaskId = linkedTaskId,
        linkedHabitId = linkedHabitId,
        timezoneId = timezoneId,
        startedAtEpochMillis = nowWallMillis,
        lastResumedAtEpochMillis = nowWallMillis,
        lastResumedElapsedRealtime = nowElapsedMillis,
        lastBootCount = bootCount,
        endedAtEpochMillis = null,
        pausedAfterReboot = false,
    )

    /** Active elapsed time inside the current phase. Cap timed phases at their length. */
    fun elapsedInPhaseMillis(
        session: FocusSession,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): Long {
        val raw = rawElapsedInPhaseMillis(session, nowElapsedMillis, bootCount)
        val duration = session.currentPhaseDurationMillis ?: return raw
        return raw.coerceAtMost(duration)
    }

    /** Total active elapsed time in the current session, including current phase. */
    fun totalElapsedMillis(
        session: FocusSession,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): Long = session.elapsedMillis + elapsedInPhaseMillis(session, nowElapsedMillis, bootCount)

    /** Total active focus/work time, excluding breaks and rests. */
    fun totalFocusElapsedMillis(
        session: FocusSession,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): Long {
        val current = if (session.currentPhase == FocusPhase.FOCUS) {
            elapsedInPhaseMillis(session, nowElapsedMillis, bootCount)
        } else {
            0L
        }
        return session.focusElapsedMillis + current
    }

    /** Remaining time in the current phase. Null for a stopwatch. */
    fun remainingMillis(
        session: FocusSession,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): Long? {
        val duration = session.currentPhaseDurationMillis ?: return null
        return (duration - elapsedInPhaseMillis(session, nowElapsedMillis, bootCount)).coerceAtLeast(0L)
    }

    fun isPhaseDue(
        session: FocusSession,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): Boolean {
        if (session.status != FocusSessionStatus.RUNNING) return false
        val duration = session.currentPhaseDurationMillis ?: return false
        return rawElapsedInPhaseMillis(session, nowElapsedMillis, bootCount) >= duration
    }

    /**
     * Reconciles a running session with the current monotonic clock.
     *
     * - Same boot: adds monotonic time, re-anchors the checkpoint and advances
     *   any phase that became due.
     * - Different boot or backwards monotonic time: pauses the session at the
     *   saved elapsed time and marks [FocusSession.pausedAfterReboot].
     * - Paused or ended sessions: returned unchanged.
     */
    fun reconcile(
        session: FocusSession,
        nowWallMillis: Long,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): FocusSession {
        if (session.status != FocusSessionStatus.RUNNING) return session
        val checkpointElapsed = session.lastResumedElapsedRealtime
            ?: return pauseAfterReboot(session)
        val rebootDetected = nowElapsedMillis < checkpointElapsed ||
            (session.lastBootCount != null && bootCount != null && session.lastBootCount != bootCount)
        if (rebootDetected) {
            return pauseAfterReboot(session)
        }

        var current = session
        var phaseElapsed = session.phaseElapsedMillis + (nowElapsedMillis - checkpointElapsed)

        while (current.status == FocusSessionStatus.RUNNING) {
            val duration = current.currentPhaseDurationMillis ?: break
            if (phaseElapsed < duration) break
            phaseElapsed -= duration
            current = consumePhase(current, duration, nowWallMillis)
        }

        if (current.status != FocusSessionStatus.RUNNING) return current

        return current.copy(
            phaseElapsedMillis = phaseElapsed,
            lastResumedAtEpochMillis = nowWallMillis,
            lastResumedElapsedRealtime = nowElapsedMillis,
            lastBootCount = bootCount ?: current.lastBootCount,
            pausedAfterReboot = false,
        )
    }

    /** Pauses a running session. Each pause increments the interruption count. */
    fun pause(
        session: FocusSession,
        nowWallMillis: Long,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): FocusSession {
        require(session.status == FocusSessionStatus.RUNNING) { "Only a running session can pause" }
        val reconciled = reconcile(session, nowWallMillis, nowElapsedMillis, bootCount)
        if (reconciled.status != FocusSessionStatus.RUNNING) return reconciled
        return reconciled.copy(
            status = FocusSessionStatus.PAUSED,
            phaseElapsedMillis = reconciled.phaseElapsedMillis,
            interruptionCount = reconciled.interruptionCount + 1,
            lastResumedAtEpochMillis = null,
            lastResumedElapsedRealtime = null,
            lastBootCount = null,
            pausedAfterReboot = false,
        )
    }

    /** Resumes a paused session and anchors a new monotonic checkpoint. */
    fun resume(
        session: FocusSession,
        nowWallMillis: Long,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): FocusSession {
        require(session.status == FocusSessionStatus.PAUSED) { "Only a paused session can resume" }
        return session.copy(
            status = FocusSessionStatus.RUNNING,
            lastResumedAtEpochMillis = nowWallMillis,
            lastResumedElapsedRealtime = nowElapsedMillis,
            lastBootCount = bootCount,
            pausedAfterReboot = false,
        )
    }

    /**
     * Skips the current phase. Time already spent in the phase stays in the
     * session. The next phase starts at zero. If no phase remains, the session
     * completes.
     */
    fun skip(
        session: FocusSession,
        nowWallMillis: Long,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): FocusSession {
        require(session.isActive) { "Only an active session can skip" }
        val wasRunning = session.status == FocusSessionStatus.RUNNING
        val prepared = if (wasRunning) {
            reconcile(session, nowWallMillis, nowElapsedMillis, bootCount)
        } else {
            session
        }
        if (prepared.status != FocusSessionStatus.RUNNING && prepared.status != FocusSessionStatus.PAUSED) {
            return prepared
        }
        val spent = if (prepared.status == FocusSessionStatus.RUNNING) {
            elapsedInPhaseMillis(prepared, nowElapsedMillis, bootCount)
        } else {
            prepared.phaseElapsedMillis
        }
        val cappedSpent = prepared.currentPhaseDurationMillis?.let { spent.coerceAtMost(it) } ?: spent
        val withSpent = addPhaseTime(prepared, cappedSpent)
        val next = moveToNextPhaseOrComplete(withSpent, nowWallMillis)
        if (next.status == FocusSessionStatus.COMPLETED) return next
        return if (wasRunning) {
            next.copy(
                phaseElapsedMillis = 0,
                lastResumedAtEpochMillis = nowWallMillis,
                lastResumedElapsedRealtime = nowElapsedMillis,
                lastBootCount = bootCount,
                pausedAfterReboot = false,
            )
        } else {
            next.copy(
                phaseElapsedMillis = 0,
                status = FocusSessionStatus.PAUSED,
                lastResumedAtEpochMillis = null,
                lastResumedElapsedRealtime = null,
                lastBootCount = null,
                pausedAfterReboot = false,
            )
        }
    }

    /** Ends an active session as completed and records time already spent. */
    fun complete(
        session: FocusSession,
        nowWallMillis: Long,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): FocusSession {
        require(session.isActive) { "Only an active session can complete" }
        val prepared = if (session.status == FocusSessionStatus.RUNNING) {
            reconcile(session, nowWallMillis, nowElapsedMillis, bootCount)
        } else {
            session
        }
        if (!prepared.isActive) return prepared
        val spent = if (prepared.status == FocusSessionStatus.RUNNING) {
            elapsedInPhaseMillis(prepared, nowElapsedMillis, bootCount)
        } else {
            prepared.phaseElapsedMillis
        }
        val capped = prepared.currentPhaseDurationMillis?.let { spent.coerceAtMost(it) } ?: spent
        val withSpent = addPhaseTime(prepared, capped)
        return withSpent.copy(
            status = FocusSessionStatus.COMPLETED,
            phaseElapsedMillis = 0,
            endedAtEpochMillis = nowWallMillis,
            lastResumedAtEpochMillis = null,
            lastResumedElapsedRealtime = null,
            lastBootCount = null,
            pausedAfterReboot = false,
        )
    }

    /** Ends an active session as cancelled. */
    fun cancel(
        session: FocusSession,
        nowWallMillis: Long,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): FocusSession {
        require(session.isActive) { "Only an active session can cancel" }
        val prepared = if (session.status == FocusSessionStatus.RUNNING) {
            reconcile(session, nowWallMillis, nowElapsedMillis, bootCount)
        } else {
            session
        }
        if (!prepared.isActive) return prepared
        val spent = if (prepared.status == FocusSessionStatus.RUNNING) {
            elapsedInPhaseMillis(prepared, nowElapsedMillis, bootCount)
        } else {
            prepared.phaseElapsedMillis
        }
        val capped = prepared.currentPhaseDurationMillis?.let { spent.coerceAtMost(it) } ?: spent
        val withSpent = addPhaseTime(prepared, capped)
        return withSpent.copy(
            status = FocusSessionStatus.CANCELLED,
            phaseElapsedMillis = 0,
            endedAtEpochMillis = nowWallMillis,
            lastResumedAtEpochMillis = null,
            lastResumedElapsedRealtime = null,
            lastBootCount = null,
            pausedAfterReboot = false,
        )
    }

    private fun pauseAfterReboot(session: FocusSession): FocusSession =
        session.copy(
            status = FocusSessionStatus.PAUSED,
            lastResumedAtEpochMillis = null,
            lastResumedElapsedRealtime = null,
            lastBootCount = null,
            pausedAfterReboot = true,
        )

    private fun rawElapsedInPhaseMillis(
        session: FocusSession,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ): Long {
        if (session.status != FocusSessionStatus.RUNNING) return session.phaseElapsedMillis
        val checkpoint = session.lastResumedElapsedRealtime ?: return session.phaseElapsedMillis
        if (session.lastBootCount != null && bootCount != null && session.lastBootCount != bootCount) {
            return session.phaseElapsedMillis
        }
        val delta = (nowElapsedMillis - checkpoint).coerceAtLeast(0L)
        return session.phaseElapsedMillis + delta
    }

    private fun addPhaseTime(session: FocusSession, amountMillis: Long): FocusSession {
        val safeAmount = amountMillis.coerceAtLeast(0L)
        return session.copy(
            elapsedMillis = session.elapsedMillis + safeAmount,
            focusElapsedMillis = if (session.currentPhase == FocusPhase.FOCUS) {
                session.focusElapsedMillis + safeAmount
            } else {
                session.focusElapsedMillis
            },
        )
    }

    private fun consumePhase(session: FocusSession, phaseMillis: Long, nowWallMillis: Long): FocusSession {
        val withSpent = addPhaseTime(session, phaseMillis)
        return moveToNextPhaseOrComplete(withSpent, nowWallMillis)
    }

    private fun moveToNextPhaseOrComplete(session: FocusSession, nowWallMillis: Long): FocusSession {
        val hasBreak = session.breakSeconds > 0
        val nextRound: Int
        val nextPhase: FocusPhase
        when {
            session.currentPhase == FocusPhase.FOCUS -> {
                if (session.currentRound >= session.rounds) {
                    return completeSession(session, nowWallMillis)
                }
                if (hasBreak) {
                    nextRound = session.currentRound
                    nextPhase = FocusPhase.BREAK
                } else {
                    nextRound = session.currentRound + 1
                    nextPhase = FocusPhase.FOCUS
                }
            }
            else -> {
                if (session.currentRound >= session.rounds) {
                    return completeSession(session, nowWallMillis)
                }
                nextRound = session.currentRound + 1
                nextPhase = FocusPhase.FOCUS
            }
        }
        return session.copy(
            currentRound = nextRound,
            currentPhase = nextPhase,
            phaseElapsedMillis = 0,
        )
    }

    private fun completeSession(session: FocusSession, nowWallMillis: Long): FocusSession =
        session.copy(
            status = FocusSessionStatus.COMPLETED,
            phaseElapsedMillis = 0,
            endedAtEpochMillis = nowWallMillis,
            lastResumedAtEpochMillis = null,
            lastResumedElapsedRealtime = null,
            lastBootCount = null,
            pausedAfterReboot = false,
        )
}
