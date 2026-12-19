package com.habitwork.app.alarm

/**
 * One urgent reminder that is currently ringing or waiting to ring.
 * The newest session is the audible session. Older sessions stay active
 * with their own notifications until they are dismissed, snoozed or stopped.
 */
data class AlarmSession(
    val reminderId: Long,
    val habitName: String,
    val soundUri: String?,
    val vibrationName: String?,
)

data class AlarmSessionRemoval(
    val removed: AlarmSession?,
    val wasActive: Boolean,
    val newActive: AlarmSession?,
)

/**
 * Pure concurrency policy for urgent alarms.
 *
 * Policy:
 * - Only one reminder plays sound and vibration at a time.
 * - A newly delivered urgent reminder becomes the active session.
 * - Earlier sessions stay queued and keep their own notifications.
 * - Stopping the active session promotes the newest remaining session.
 * - Stopping a queued session does not change the active session.
 */
class AlarmSessionQueue {
    private val sessions = LinkedHashMap<Long, AlarmSession>()

    val activeReminderId: Long?
        get() = sessions.keys.lastOrNull()

    val size: Int
        get() = sessions.size

    fun isEmpty(): Boolean = sessions.isEmpty()

    fun activeSession(): AlarmSession? = sessions.values.lastOrNull()

    fun sessions(): List<AlarmSession> = sessions.values.toList()

    /**
     * Adds or updates a session and makes it active.
     * Returns the previous active session when a different session was active.
     */
    fun add(session: AlarmSession): AlarmSession? {
        val previousActive = activeSession()
        sessions.remove(session.reminderId)
        sessions[session.reminderId] = session
        return previousActive?.takeIf { it.reminderId != session.reminderId }
    }

    fun remove(reminderId: Long): AlarmSessionRemoval {
        val wasActive = activeReminderId == reminderId
        val removed = sessions.remove(reminderId)
        return AlarmSessionRemoval(
            removed = removed,
            wasActive = wasActive && removed != null,
            newActive = activeSession(),
        )
    }

    fun clear() {
        sessions.clear()
    }
}
