package com.habitwork.app.domain.focus

import com.habitwork.app.data.db.FocusPresetEntity
import com.habitwork.app.data.db.FocusSessionEntity

fun FocusSessionEntity.toFocusSession(): FocusSession = FocusSession(
    id = id,
    kind = kind,
    status = status,
    focusSeconds = focusSeconds,
    breakSeconds = breakSeconds,
    rounds = rounds,
    currentRound = currentRound,
    currentPhase = currentPhase,
    elapsedMillis = elapsedMillis,
    focusElapsedMillis = focusElapsedMillis,
    phaseElapsedMillis = phaseElapsedMillis,
    interruptionCount = interruptionCount,
    linkedTaskId = linkedTaskId,
    linkedHabitId = linkedHabitId,
    timezoneId = timezoneId,
    startedAtEpochMillis = startedAtEpochMillis,
    lastResumedAtEpochMillis = lastResumedAtEpochMillis,
    lastResumedElapsedRealtime = lastResumedElapsedRealtime,
    lastBootCount = lastBootCount,
    endedAtEpochMillis = endedAtEpochMillis,
    pausedAfterReboot = pausedAfterReboot,
    promptResolved = promptResolved,
)

fun FocusPresetEntity.toFocusPreset(): com.habitwork.app.domain.focus.FocusPreset {
    val config = com.habitwork.app.domain.focus.FocusSessionConfig(
        kind = kind,
        focusSeconds = focusSeconds,
        breakSeconds = breakSeconds,
        rounds = rounds,
    )
    val subtitle = when (kind) {
        com.habitwork.app.domain.focus.FocusSessionKind.STOPWATCH -> "Count up until you complete"
        com.habitwork.app.domain.focus.FocusSessionKind.COUNTDOWN,
        com.habitwork.app.domain.focus.FocusSessionKind.HABIT -> "${focusSeconds / 60} min"
        com.habitwork.app.domain.focus.FocusSessionKind.POMODORO ->
            "${focusSeconds / 60} min focus · ${breakSeconds / 60} min break · $rounds rounds"
        com.habitwork.app.domain.focus.FocusSessionKind.INTERVAL ->
            "${focusSeconds}s work · ${breakSeconds}s rest · $rounds rounds"
    }
    return com.habitwork.app.domain.focus.FocusPreset(
        id = "saved_$id",
        title = title,
        subtitle = subtitle,
        config = config,
    )
}

fun FocusSession.toFocusSessionEntity(): FocusSessionEntity = FocusSessionEntity(
    id = id,
    kind = kind,
    status = status,
    focusSeconds = focusSeconds,
    breakSeconds = breakSeconds,
    rounds = rounds,
    currentRound = currentRound,
    currentPhase = currentPhase,
    elapsedMillis = elapsedMillis,
    focusElapsedMillis = focusElapsedMillis,
    phaseElapsedMillis = phaseElapsedMillis,
    interruptionCount = interruptionCount,
    pausedAfterReboot = pausedAfterReboot,
    promptResolved = promptResolved,
    linkedTaskId = linkedTaskId,
    linkedHabitId = linkedHabitId,
    timezoneId = timezoneId,
    startedAtEpochMillis = startedAtEpochMillis,
    lastResumedAtEpochMillis = lastResumedAtEpochMillis,
    lastResumedElapsedRealtime = lastResumedElapsedRealtime,
    lastBootCount = lastBootCount,
    endedAtEpochMillis = endedAtEpochMillis,
)
