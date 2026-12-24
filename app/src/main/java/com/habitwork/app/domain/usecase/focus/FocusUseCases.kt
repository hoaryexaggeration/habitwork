package com.habitwork.app.domain.usecase.focus

import com.habitwork.app.core.time.ElapsedRealtimeProvider
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.domain.focus.FocusPresets
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionConfig
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.focus.FocusStatistics
import com.habitwork.app.domain.focus.FocusStatisticsCalculator
import com.habitwork.app.domain.focus.FocusTimerEngine
import com.habitwork.app.domain.focus.FocusTimerScheduler
import com.habitwork.app.domain.repository.FocusRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.TaskRepository

private suspend fun validateLinks(
    taskId: Long?,
    habitId: Long?,
    kind: com.habitwork.app.domain.focus.FocusSessionKind,
    taskRepository: TaskRepository,
    habitRepository: HabitRepository,
) {
    if (taskId != null) {
        val task = taskRepository.getTask(taskId)
            ?: throw IllegalArgumentException("Linked task does not exist")
        require(!task.archived) { "Linked task is archived" }
    }
    if (habitId != null) {
        require(kind == com.habitwork.app.domain.focus.FocusSessionKind.HABIT) {
            "A habit link is available only for a habit timer"
        }
        val habit = habitRepository.getHabit(habitId)
            ?: throw IllegalArgumentException("Linked habit does not exist")
        require(habit.kind == HabitKind.ROUTINE) {
            "Only routine habits can link to a focus session"
        }
    }
}

private suspend fun requireActive(repository: FocusRepository): FocusSession =
    repository.getActiveSessionSnapshot()
        ?: throw IllegalStateException("No active focus session")

class StartFocusSessionUseCase(
    private val repository: FocusRepository,
    private val taskRepository: TaskRepository,
    private val habitRepository: HabitRepository,
    private val timeProvider: TimeProvider,
    private val elapsedProvider: ElapsedRealtimeProvider,
    private val scheduler: FocusTimerScheduler? = null,
) {
    suspend operator fun invoke(
        config: FocusSessionConfig,
        linkedTaskId: Long? = null,
        linkedHabitId: Long? = null,
    ): FocusSession {
        check(repository.getActiveSessionSnapshot() == null) {
            "Finish the active focus session first"
        }
        validateLinks(linkedTaskId, linkedHabitId, config.kind, taskRepository, habitRepository)
        val session = FocusTimerEngine.start(
            config = config,
            nowWallMillis = timeProvider.nowMillis(),
            nowElapsedMillis = elapsedProvider.elapsedRealtimeMillis(),
            bootCount = elapsedProvider.bootCount(),
            timezoneId = timeProvider.zoneId().id,
            linkedTaskId = linkedTaskId,
            linkedHabitId = linkedHabitId,
        )
        val id = repository.insertSession(session)
        val saved = session.copy(id = id)
        scheduler?.sync(saved)
        return saved
    }
}

class PauseFocusSessionUseCase(
    private val repository: FocusRepository,
    private val timeProvider: TimeProvider,
    private val elapsedProvider: ElapsedRealtimeProvider,
    private val scheduler: FocusTimerScheduler? = null,
) {
    suspend operator fun invoke(): FocusSession {
        val active = requireActive(repository)
        val paused = FocusTimerEngine.pause(
            active,
            timeProvider.nowMillis(),
            elapsedProvider.elapsedRealtimeMillis(),
            elapsedProvider.bootCount(),
        )
        repository.updateSession(paused)
        scheduler?.sync(paused)
        return paused
    }
}

class ResumeFocusSessionUseCase(
    private val repository: FocusRepository,
    private val timeProvider: TimeProvider,
    private val elapsedProvider: ElapsedRealtimeProvider,
    private val scheduler: FocusTimerScheduler? = null,
) {
    suspend operator fun invoke(): FocusSession {
        val active = requireActive(repository)
        val resumed = FocusTimerEngine.resume(
            active,
            timeProvider.nowMillis(),
            elapsedProvider.elapsedRealtimeMillis(),
            elapsedProvider.bootCount(),
        )
        repository.updateSession(resumed)
        scheduler?.sync(resumed)
        return resumed
    }
}

class SkipFocusSessionUseCase(
    private val repository: FocusRepository,
    private val timeProvider: TimeProvider,
    private val elapsedProvider: ElapsedRealtimeProvider,
    private val scheduler: FocusTimerScheduler? = null,
) {
    suspend operator fun invoke(): FocusSession {
        val active = requireActive(repository)
        val skipped = FocusTimerEngine.skip(
            active,
            timeProvider.nowMillis(),
            elapsedProvider.elapsedRealtimeMillis(),
            elapsedProvider.bootCount(),
        )
        repository.updateSession(skipped)
        scheduler?.sync(skipped)
        return skipped
    }
}

class CompleteFocusSessionUseCase(
    private val repository: FocusRepository,
    private val timeProvider: TimeProvider,
    private val elapsedProvider: ElapsedRealtimeProvider,
    private val scheduler: FocusTimerScheduler? = null,
    private val taskRepository: TaskRepository? = null,
) {
    suspend operator fun invoke(): FocusSession {
        val active = requireActive(repository)
        val completed = FocusTimerEngine.complete(
            active,
            timeProvider.nowMillis(),
            elapsedProvider.elapsedRealtimeMillis(),
            elapsedProvider.bootCount(),
        )
        repository.updateSession(completed)
        scheduler?.sync(completed)
        val linkedTaskId = completed.linkedTaskId
        if (taskRepository != null && linkedTaskId != null) {
            val task = taskRepository.getTask(linkedTaskId)
            if (task != null) {
                taskRepository.updateTask(task.copy(linkedFocusSessionId = completed.id))
            }
        }
        return completed
    }
}

class CancelFocusSessionUseCase(
    private val repository: FocusRepository,
    private val timeProvider: TimeProvider,
    private val elapsedProvider: ElapsedRealtimeProvider,
    private val scheduler: FocusTimerScheduler? = null,
) {
    suspend operator fun invoke(): FocusSession {
        val active = requireActive(repository)
        val cancelled = FocusTimerEngine.cancel(
            active,
            timeProvider.nowMillis(),
            elapsedProvider.elapsedRealtimeMillis(),
            elapsedProvider.bootCount(),
        )
        repository.updateSession(cancelled)
        scheduler?.sync(cancelled)
        return cancelled
    }
}

/**
 * Reconciles the active session with the monotonic clock. Same-boot process
 * death keeps the session running with correct elapsed time. A changed boot
 * count or backwards monotonic clock pauses the session and marks
 * [FocusSession.pausedAfterReboot].
 */
/**
 * Saves a running session checkpoint without changing alarms or notifications.
 * Used by the foreground ticker so a reboot loses at most a few seconds.
 */
class CheckpointFocusSessionUseCase(
    private val repository: FocusRepository,
    private val timeProvider: TimeProvider,
    private val elapsedProvider: ElapsedRealtimeProvider,
) {
    suspend operator fun invoke(): FocusSession? {
        val active = repository.getActiveSessionSnapshot() ?: return null
        if (active.status != FocusSessionStatus.RUNNING) return active
        val reconciled = FocusTimerEngine.reconcile(
            active,
            timeProvider.nowMillis(),
            elapsedProvider.elapsedRealtimeMillis(),
            elapsedProvider.bootCount(),
        )
        if (reconciled != active) repository.updateSession(reconciled)
        return reconciled
    }
}

class RecoverFocusSessionUseCase(
    private val repository: FocusRepository,
    private val timeProvider: TimeProvider,
    private val elapsedProvider: ElapsedRealtimeProvider,
    private val scheduler: FocusTimerScheduler? = null,
) {
    suspend operator fun invoke(): FocusSession? {
        val active = repository.getActiveSessionSnapshot()
        if (active == null) {
            scheduler?.sync(null)
            return null
        }
        val reconciled = FocusTimerEngine.reconcile(
            active,
            timeProvider.nowMillis(),
            elapsedProvider.elapsedRealtimeMillis(),
            elapsedProvider.bootCount(),
        )
        if (reconciled != active) repository.updateSession(reconciled)
        scheduler?.sync(reconciled)
        return reconciled
    }
}

class UpdateFocusSessionLinkUseCase(
    private val repository: FocusRepository,
    private val taskRepository: TaskRepository,
    private val habitRepository: HabitRepository,
    private val scheduler: FocusTimerScheduler? = null,
) {
    suspend operator fun invoke(linkedTaskId: Long?, linkedHabitId: Long?): FocusSession {
        val active = requireActive(repository)
        validateLinks(linkedTaskId, linkedHabitId, active.kind, taskRepository, habitRepository)
        val updated = active.copy(linkedTaskId = linkedTaskId, linkedHabitId = linkedHabitId)
        repository.updateSession(updated)
        scheduler?.sync(updated)
        return updated
    }
}

class GetFocusStatisticsUseCase(
    private val repository: FocusRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(): FocusStatistics {
        val sessions = repository.getAllSessionsSnapshot()
        return FocusStatisticsCalculator.calculate(
            sessions = sessions,
            today = timeProvider.today(),
        )
    }
}

class ResolveFocusPromptUseCase(
    private val repository: FocusRepository,
) {
    suspend operator fun invoke(sessionId: Long) {
        val session = repository.getSession(sessionId) ?: return
        if (!session.promptResolved) {
            repository.updateSession(session.copy(promptResolved = true))
        }
    }
}

/** Built-in presets are exposed through a use case so UI does not own timer data. */
class GetFocusPresetsUseCase {
    operator fun invoke() = FocusPresets.all
}

/** Convenience list of active session statuses for UI checks. */
val FocusSession.isRunning: Boolean
    get() = status == FocusSessionStatus.RUNNING
