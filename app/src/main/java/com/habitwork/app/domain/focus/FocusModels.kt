package com.habitwork.app.domain.focus

import java.time.ZoneId

enum class FocusSessionKind(val title: String) {
    POMODORO("Pomodoro"),
    COUNTDOWN("Countdown"),
    STOPWATCH("Stopwatch"),
    INTERVAL("Interval"),
    HABIT("Habit timer"),
}

enum class FocusSessionStatus {
    RUNNING,
    PAUSED,
    COMPLETED,
    CANCELLED,
}

enum class FocusPhase {
    FOCUS,
    BREAK,
}

/**
 * Timer shape. Durations are stored in seconds.
 *
 * POMODORO and INTERVAL have [rounds] focus/work phases and a break/rest
 * phase after each one except the last. COUNTDOWN, STOPWATCH and HABIT use
 * one focus phase and no break.
 */
data class FocusSessionConfig(
    val kind: FocusSessionKind,
    val focusSeconds: Int,
    val breakSeconds: Int,
    val rounds: Int,
) {
    init {
        require(rounds in 1..99) { "Rounds must be 1 to 99" }
        when (kind) {
            FocusSessionKind.STOPWATCH -> {
                require(focusSeconds == 0) { "Stopwatch has no fixed focus time" }
                require(breakSeconds == 0) { "Stopwatch has no break" }
                require(rounds == 1) { "Stopwatch has one phase" }
            }
            FocusSessionKind.COUNTDOWN,
            FocusSessionKind.HABIT -> {
                require(focusSeconds in 1..86400) { "Timer must be 1 second to 24 hours" }
                require(breakSeconds == 0) { "This timer has no break" }
                require(rounds == 1) { "This timer has one phase" }
            }
            FocusSessionKind.POMODORO,
            FocusSessionKind.INTERVAL -> {
                require(focusSeconds in 1..86400) { "Focus time must be 1 second to 24 hours" }
                require(breakSeconds in 1..86400) { "Break time must be 1 second to 24 hours" }
            }
        }
    }
}

data class FocusPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val config: FocusSessionConfig,
)

object FocusPresets {
    val all: List<FocusPreset> = listOf(
        FocusPreset(
            id = "pomodoro_25_5_4",
            title = "Pomodoro 25/5",
            subtitle = "25 min focus · 5 min break · 4 rounds",
            config = FocusSessionConfig(
                kind = FocusSessionKind.POMODORO,
                focusSeconds = 25 * 60,
                breakSeconds = 5 * 60,
                rounds = 4,
            ),
        ),
        FocusPreset(
            id = "countdown_5",
            title = "Countdown 5",
            subtitle = "5 min",
            config = FocusSessionConfig(
                kind = FocusSessionKind.COUNTDOWN,
                focusSeconds = 5 * 60,
                breakSeconds = 0,
                rounds = 1,
            ),
        ),
        FocusPreset(
            id = "countdown_15",
            title = "Countdown 15",
            subtitle = "15 min",
            config = FocusSessionConfig(
                kind = FocusSessionKind.COUNTDOWN,
                focusSeconds = 15 * 60,
                breakSeconds = 0,
                rounds = 1,
            ),
        ),
        FocusPreset(
            id = "countdown_25",
            title = "Countdown 25",
            subtitle = "25 min",
            config = FocusSessionConfig(
                kind = FocusSessionKind.COUNTDOWN,
                focusSeconds = 25 * 60,
                breakSeconds = 0,
                rounds = 1,
            ),
        ),
        FocusPreset(
            id = "countdown_45",
            title = "Countdown 45",
            subtitle = "45 min",
            config = FocusSessionConfig(
                kind = FocusSessionKind.COUNTDOWN,
                focusSeconds = 45 * 60,
                breakSeconds = 0,
                rounds = 1,
            ),
        ),
        FocusPreset(
            id = "stopwatch",
            title = "Stopwatch",
            subtitle = "Count up until you complete",
            config = FocusSessionConfig(
                kind = FocusSessionKind.STOPWATCH,
                focusSeconds = 0,
                breakSeconds = 0,
                rounds = 1,
            ),
        ),
        FocusPreset(
            id = "interval_30_15_8",
            title = "Interval 30/15",
            subtitle = "30 s work · 15 s rest · 8 rounds",
            config = FocusSessionConfig(
                kind = FocusSessionKind.INTERVAL,
                focusSeconds = 30,
                breakSeconds = 15,
                rounds = 8,
            ),
        ),
        FocusPreset(
            id = "habit_10",
            title = "Habit timer 10",
            subtitle = "10 min",
            config = FocusSessionConfig(
                kind = FocusSessionKind.HABIT,
                focusSeconds = 10 * 60,
                breakSeconds = 0,
                rounds = 1,
            ),
        ),
    )
}

data class FocusSession(
    val id: Long = 0,
    val kind: FocusSessionKind,
    val status: FocusSessionStatus = FocusSessionStatus.RUNNING,
    val focusSeconds: Int,
    val breakSeconds: Int,
    val rounds: Int,
    val currentRound: Int = 1,
    val currentPhase: FocusPhase = FocusPhase.FOCUS,
    val elapsedMillis: Long = 0,
    val focusElapsedMillis: Long = 0,
    val phaseElapsedMillis: Long = 0,
    val interruptionCount: Int = 0,
    val linkedTaskId: Long? = null,
    val linkedHabitId: Long? = null,
    val timezoneId: String = "UTC",
    val startedAtEpochMillis: Long = 0,
    val lastResumedAtEpochMillis: Long? = null,
    val lastResumedElapsedRealtime: Long? = null,
    val lastBootCount: Int? = null,
    val endedAtEpochMillis: Long? = null,
    val pausedAfterReboot: Boolean = false,
    val promptResolved: Boolean = false,
) {
    init {
        require(currentRound in 1..rounds) { "Current round is out of range" }
        require(elapsedMillis >= 0) { "Elapsed time must not be negative" }
        require(focusElapsedMillis >= 0) { "Focus time must not be negative" }
        require(phaseElapsedMillis >= 0) { "Phase time must not be negative" }
        require(interruptionCount >= 0) { "Interruption count must not be negative" }
        ZoneId.of(timezoneId)
        require(linkedTaskId == null || linkedTaskId > 0) { "Linked task id must be positive" }
        require(linkedHabitId == null || linkedHabitId > 0) { "Linked habit id must be positive" }
    }

    val config: FocusSessionConfig
        get() = FocusSessionConfig(kind, focusSeconds, breakSeconds, rounds)

    val isActive: Boolean
        get() = status == FocusSessionStatus.RUNNING || status == FocusSessionStatus.PAUSED

    val isCompleted: Boolean
        get() = status == FocusSessionStatus.COMPLETED

    val hasFixedPhaseDuration: Boolean
        get() = kind != FocusSessionKind.STOPWATCH

    val currentPhaseDurationMillis: Long?
        get() = if (kind == FocusSessionKind.STOPWATCH) {
            null
        } else {
            if (currentPhase == FocusPhase.FOCUS) focusSeconds * 1000L else breakSeconds * 1000L
        }

    val totalPlannedMillis: Long
        get() = when (kind) {
            FocusSessionKind.STOPWATCH -> 0L
            FocusSessionKind.COUNTDOWN,
            FocusSessionKind.HABIT -> focusSeconds * 1000L
            FocusSessionKind.POMODORO,
            FocusSessionKind.INTERVAL -> {
                val focusTotal = focusSeconds * rounds * 1000L
                val breakTotal = breakSeconds * (rounds - 1) * 1000L
                focusTotal + breakTotal
            }
        }
}

data class FocusStatistics(
    val todayFocusMillis: Long = 0,
    val weekFocusMillis: Long = 0,
    val completedSessions: Int = 0,
    val totalFocusMillis: Long = 0,
    val averageFocusMillis: Long = 0,
    val totalInterruptions: Int = 0,
)
