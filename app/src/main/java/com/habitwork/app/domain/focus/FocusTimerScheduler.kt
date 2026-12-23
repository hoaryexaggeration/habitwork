package com.habitwork.app.domain.focus

/**
 * Platform boundary for focus timer alarms and notifications.
 * A null session means no active session is present.
 */
interface FocusTimerScheduler {
    /** Updates the active notification and schedules or cancels the phase-end alarm. */
    suspend fun sync(session: FocusSession?)

    /** Shows a high-priority alert at the end of a phase while the session continues. */
    suspend fun notifyPhaseEnded(session: FocusSession)
}
