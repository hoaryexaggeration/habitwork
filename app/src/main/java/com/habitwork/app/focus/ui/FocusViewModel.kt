package com.habitwork.app.focus.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.AppContainer
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.domain.focus.FocusPreset
import com.habitwork.app.domain.focus.FocusPresets
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionConfig
import com.habitwork.app.domain.focus.FocusSessionKind
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.focus.FocusStatistics
import com.habitwork.app.domain.focus.FocusTimerEngine
import com.habitwork.app.domain.usecase.habit.CompleteDayOutcome
import com.habitwork.app.domain.usecase.habit.CompleteDayRejection
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class FocusTaskOption(
    val id: Long,
    val title: String,
    val done: Boolean,
)

data class FocusHabitOption(
    val id: Long,
    val name: String,
)

data class FocusUiState(
    val isLoading: Boolean = true,
    val presets: List<FocusPreset> = FocusPresets.all,
    val selectedPresetId: String = FocusPresets.all.first().id,
    val selectedKind: FocusSessionKind = FocusSessionKind.POMODORO,
    val focusText: String = "25",
    val breakText: String = "5",
    val roundsText: String = "4",
    val selectedTaskId: Long? = null,
    val selectedHabitId: Long? = null,
    val tasks: List<FocusTaskOption> = emptyList(),
    val habits: List<FocusHabitOption> = emptyList(),
    val activeSession: FocusSession? = null,
    val historySessions: List<FocusSession> = emptyList(),
    val statistics: FocusStatistics = FocusStatistics(),
    val nowElapsedMillis: Long = 0L,
    val nowBootCount: Int? = null,
    val promptSessionId: Long? = null,
    val promptLinkedTaskId: Long? = null,
    val promptLinkedHabitId: Long? = null,
    val error: String? = null,
)

class FocusViewModel(private val container: AppContainer) : ViewModel() {
    private val focusRepository = container.focusRepository
    private val focusPresetRepository = container.focusPresetRepository
    private val taskRepository = container.taskRepository
    private val habitRepository = container.habitRepository
    private val elapsedProvider = container.elapsedRealtimeProvider

    private val _state = MutableStateFlow(
        FocusUiState(
            nowElapsedMillis = elapsedProvider.elapsedRealtimeMillis(),
            nowBootCount = elapsedProvider.bootCount(),
        )
    )
    val state: StateFlow<FocusUiState> = _state

    init {
        observeSessions()
        observeActiveSession()
        observeTasks()
        observeHabits()
        observeSavedPresets()
        startTicker()
    }

    private fun observeSessions() {
        viewModelScope.launch {
            focusRepository.observeAllSessions().collect { all ->
                val history = all
                    .filter { it.status == FocusSessionStatus.COMPLETED || it.status == FocusSessionStatus.CANCELLED }
                    .sortedByDescending { it.endedAtEpochMillis ?: it.startedAtEpochMillis }
                val prompt = all
                    .filter {
                        it.status == FocusSessionStatus.COMPLETED &&
                            !it.promptResolved &&
                            (it.linkedTaskId != null || it.linkedHabitId != null)
                    }
                    .maxByOrNull { it.endedAtEpochMillis ?: it.id }
                val stats = runCatching { container.getFocusStatisticsUseCase() }
                    .getOrDefault(FocusStatistics())
                _state.update {
                    it.copy(
                        isLoading = false,
                        historySessions = history,
                        statistics = stats,
                        promptSessionId = prompt?.id,
                        promptLinkedTaskId = prompt?.linkedTaskId,
                        promptLinkedHabitId = prompt?.linkedHabitId,
                    )
                }
            }
        }
    }

    private fun observeActiveSession() {
        viewModelScope.launch {
            focusRepository.observeActiveSession().collect { active ->
                _state.update {
                    it.copy(
                        activeSession = active,
                        nowElapsedMillis = elapsedProvider.elapsedRealtimeMillis(),
                        nowBootCount = elapsedProvider.bootCount(),
                    )
                }
            }
        }
    }

    private fun observeTasks() {
        viewModelScope.launch {
            taskRepository.observeAllTasks().collect { tasks ->
                val options = tasks
                    .filter { !it.archived }
                    .sortedWith(
                        compareBy(
                            { it.status != TaskStatus.PENDING },
                            { it.dayKey },
                            { it.hour == null },
                            { it.hour ?: 0 },
                            { -it.id },
                        )
                    )
                    .map { FocusTaskOption(it.id, it.title, it.status == TaskStatus.DONE) }
                _state.update { current ->
                    current.copy(
                        tasks = options,
                        selectedTaskId = current.selectedTaskId?.takeIf { id -> options.any { it.id == id } },
                    )
                }
            }
        }
    }

    private fun observeHabits() {
        viewModelScope.launch {
            habitRepository.allHabits.collect { habits ->
                val options = habits
                    .filter { it.kind == HabitKind.ROUTINE }
                    .sortedBy { it.name.lowercase() }
                    .map { FocusHabitOption(it.id, it.name) }
                _state.update { current ->
                    current.copy(
                        habits = options,
                        selectedHabitId = current.selectedHabitId?.takeIf { id -> options.any { it.id == id } },
                    )
                }
            }
        }
    }

    private fun observeSavedPresets() {
        viewModelScope.launch {
            focusPresetRepository.observeAll().collect { saved ->
                _state.update { current ->
                    current.copy(presets = FocusPresets.all + saved)
                }
            }
        }
    }

    private fun startTicker() {
        viewModelScope.launch {
            var ticks = 0
            while (isActive) {
                delay(1_000L)
                ticks += 1
                val nowElapsed = elapsedProvider.elapsedRealtimeMillis()
                val bootCount = elapsedProvider.bootCount()
                val active = _state.value.activeSession
                if (active != null && active.status == FocusSessionStatus.RUNNING) {
                    if (FocusTimerEngine.isPhaseDue(active, nowElapsed, bootCount)) {
                        runCatching { container.recoverFocusSessionUseCase() }
                        ticks = 0
                    } else if (ticks >= 5) {
                        runCatching { container.checkpointFocusSessionUseCase() }
                        ticks = 0
                    }
                }
                _state.update {
                    it.copy(nowElapsedMillis = nowElapsed, nowBootCount = bootCount)
                }
            }
        }
    }

    fun onAppForeground() {
        viewModelScope.launch {
            runCatching { container.recoverFocusSessionUseCase() }
                .onFailure { setError(it) }
        }
    }

    /** Saves a monotonic checkpoint so a later reboot pauses at the latest time. */
    fun onAppBackground() {
        viewModelScope.launch {
            runCatching { container.recoverFocusSessionUseCase() }
        }
    }

    fun selectPreset(preset: FocusPreset) {
        val config = preset.config
        _state.update { current ->
            val focusText = when (config.kind) {
                FocusSessionKind.POMODORO -> (config.focusSeconds / 60).toString()
                FocusSessionKind.COUNTDOWN,
                FocusSessionKind.HABIT -> (config.focusSeconds / 60).toString()
                FocusSessionKind.INTERVAL -> config.focusSeconds.toString()
                FocusSessionKind.STOPWATCH -> "0"
            }
            val breakText = when (config.kind) {
                FocusSessionKind.POMODORO -> (config.breakSeconds / 60).toString()
                FocusSessionKind.INTERVAL -> config.breakSeconds.toString()
                else -> "0"
            }
            current.copy(
                selectedPresetId = preset.id,
                selectedKind = config.kind,
                focusText = focusText,
                breakText = breakText,
                roundsText = config.rounds.toString(),
                selectedHabitId = if (config.kind == FocusSessionKind.HABIT) current.selectedHabitId else null,
                error = null,
            )
        }
    }

    fun savePreset(name: String) {
        viewModelScope.launch {
            try {
                val current = _state.value
                val config = buildConfig(current)
                container.saveFocusPresetUseCase(name, config)
                _state.update { it.copy(error = null) }
            } catch (e: Exception) {
                setError(e)
            }
        }
    }

    fun deletePreset(preset: FocusPreset) {
        viewModelScope.launch {
            try {
                container.deleteFocusPresetUseCase(preset.id)
                _state.update { it.copy(error = null) }
            } catch (e: Exception) {
                setError(e)
            }
        }
    }

    fun setFocusText(value: String) = _state.update { it.copy(focusText = value, error = null) }

    fun setBreakText(value: String) = _state.update { it.copy(breakText = value, error = null) }

    fun setRoundsText(value: String) = _state.update { it.copy(roundsText = value, error = null) }

    fun setSelectedTask(taskId: Long?) = _state.update { it.copy(selectedTaskId = taskId, error = null) }

    fun setSelectedHabit(habitId: Long?) = _state.update { it.copy(selectedHabitId = habitId, error = null) }

    fun clearError() = _state.update { it.copy(error = null) }

    private fun buildConfig(state: FocusUiState): FocusSessionConfig {
        fun number(text: String, label: String): Int =
            text.trim().toIntOrNull() ?: throw IllegalArgumentException("$label must be a whole number")
        return when (state.selectedKind) {
            FocusSessionKind.STOPWATCH -> FocusSessionConfig(state.selectedKind, 0, 0, 1)
            FocusSessionKind.COUNTDOWN,
            FocusSessionKind.HABIT -> FocusSessionConfig(
                kind = state.selectedKind,
                focusSeconds = number(state.focusText, "Minutes") * 60,
                breakSeconds = 0,
                rounds = 1,
            )
            FocusSessionKind.POMODORO -> FocusSessionConfig(
                kind = state.selectedKind,
                focusSeconds = number(state.focusText, "Focus minutes") * 60,
                breakSeconds = number(state.breakText, "Break minutes") * 60,
                rounds = number(state.roundsText, "Rounds"),
            )
            FocusSessionKind.INTERVAL -> FocusSessionConfig(
                kind = state.selectedKind,
                focusSeconds = number(state.focusText, "Work seconds"),
                breakSeconds = number(state.breakText, "Rest seconds"),
                rounds = number(state.roundsText, "Rounds"),
            )
        }
    }

    fun startSession() {
        viewModelScope.launch {
            try {
                val current = _state.value
                check(current.activeSession == null) { "Finish the active focus session first" }
                val config = buildConfig(current)
                container.startFocusSessionUseCase(
                    config = config,
                    linkedTaskId = current.selectedTaskId,
                    linkedHabitId = if (current.selectedKind == FocusSessionKind.HABIT) current.selectedHabitId else null,
                )
                _state.update {
                    it.copy(
                        error = null,
                        nowElapsedMillis = elapsedProvider.elapsedRealtimeMillis(),
                        nowBootCount = elapsedProvider.bootCount(),
                    )
                }
            } catch (e: Exception) {
                setError(e)
            }
        }
    }

    fun pauseSession() = runFocusAction { container.pauseFocusSessionUseCase() }

    fun resumeSession() = runFocusAction { container.resumeFocusSessionUseCase() }

    fun skipSession() = runFocusAction { container.skipFocusSessionUseCase() }

    fun completeSession() = runFocusAction { container.completeFocusSessionUseCase() }

    fun cancelSession() = runFocusAction { container.cancelFocusSessionUseCase() }

    private fun runFocusAction(action: suspend () -> FocusSession) {
        viewModelScope.launch {
            try {
                action()
                _state.update {
                    it.copy(
                        error = null,
                        nowElapsedMillis = elapsedProvider.elapsedRealtimeMillis(),
                        nowBootCount = elapsedProvider.bootCount(),
                    )
                }
            } catch (e: Exception) {
                setError(e)
            }
        }
    }

    fun resolvePrompt(sessionId: Long) {
        viewModelScope.launch {
            runCatching { container.resolveFocusPromptUseCase(sessionId) }
                .onFailure { setError(it) }
        }
    }

    fun markLinkedTaskDone(sessionId: Long, taskId: Long) {
        viewModelScope.launch {
            try {
                val task = taskRepository.getTask(taskId)
                if (task != null && task.status == TaskStatus.PENDING) {
                    container.completeTaskUseCase(task)
                }
                container.resolveFocusPromptUseCase(sessionId)
                _state.update { it.copy(error = null) }
            } catch (e: Exception) {
                setError(e)
            }
        }
    }

    fun checkInLinkedHabit(sessionId: Long, habitId: Long) {
        viewModelScope.launch {
            try {
                when (val outcome = container.completeHabitDayUseCase(habitId)) {
                    is CompleteDayOutcome.Recorded -> {
                        container.refreshHabitStreakUseCase(habitId)
                        container.resolveFocusPromptUseCase(sessionId)
                        _state.update { it.copy(error = null) }
                    }
                    is CompleteDayOutcome.Rejected -> {
                        val message = when (outcome.reason) {
                            CompleteDayRejection.HABIT_NOT_FOUND -> "Linked habit no longer exists"
                            CompleteDayRejection.NOT_ROUTINE -> "Linked habit is not a routine habit"
                            CompleteDayRejection.NO_SCHEDULE -> "Linked habit has no schedule"
                            CompleteDayRejection.NOT_SCHEDULED -> "Linked habit is not scheduled today"
                            CompleteDayRejection.FUTURE_DATE -> "Habit date is in the future"
                        }
                        _state.update { it.copy(error = message) }
                    }
                }
            } catch (e: Exception) {
                setError(e)
            }
        }
    }

    private fun setError(error: Throwable) {
        _state.update { it.copy(error = error.message ?: "Focus action failed") }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                FocusViewModel(app.container)
            }
        }
    }
}
