package com.habitwork.app.profile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.AccountabilityContactEntity
import com.habitwork.app.data.db.HabitCompletionEntity
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.StreakFreezeEntity
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.habit.StreakEngine
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.repository.BackupRepository
import com.habitwork.app.domain.repository.ContactRepository
import com.habitwork.app.domain.repository.FocusRepository
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

data class AllySummaryUi(
    val id: Long,
    val name: String,
    val phone: String,
    val sendDaily: Boolean,
)

data class ProfileState(
    val isLoading: Boolean = true,
    val memberSinceLabel: String? = null,
    val routineCount: Int = 0,
    val abstinenceCount: Int = 0,
    val bestStreakDays: Long = 0,
    val tasksDone: Int = 0,
    val tasksPending: Int = 0,
    val focusSessionsCompleted: Int = 0,
    val focusMinutesTotal: Long = 0,
    val allies: List<AllySummaryUi> = emptyList(),
    val accountUsername: String? = null,
    val accountDisplayName: String? = null,
    val cloudRestoreAvailable: Boolean = false,
    val cloudRestoreLabel: String? = null,
)

private data class ProfileBaseState(
    val memberSinceLabel: String?,
    val routineCount: Int,
    val abstinenceCount: Int,
    val bestStreakDays: Long,
    val tasksDone: Int,
    val tasksPending: Int,
)

class ProfileViewModel(
    private val habitRepository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val taskRepository: TaskRepository,
    private val contactRepository: ContactRepository,
    private val focusRepository: FocusRepository,
    private val timeProvider: TimeProvider,
    private val socialRepository: SocialRepository? = null,
    private val backupRepository: BackupRepository? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileState(isLoading = true))
    val state = _state

    init {
        loadProfile()
        observeAccount()
    }

    private fun observeAccount() {
        val social = socialRepository ?: return
        viewModelScope.launch {
            social.session.collect { session ->
                _state.update {
                    it.copy(
                        accountUsername = session?.username,
                        accountDisplayName = session?.displayName,
                    )
                }
                refreshCloudRestore()
            }
        }
    }

    /** Prompt to restore when this phone has no local data but the account has a cloud copy. */
    fun refreshCloudRestore() {
        val backup = backupRepository ?: return
        viewModelScope.launch {
            val session = backup.session.value
            if (session == null) {
                _state.update {
                    it.copy(cloudRestoreAvailable = false, cloudRestoreLabel = null)
                }
                return@launch
            }
            val localEmpty = runCatching { !backup.hasLocalData() }.getOrDefault(false)
            if (!localEmpty) {
                _state.update {
                    it.copy(cloudRestoreAvailable = false, cloudRestoreLabel = null)
                }
                return@launch
            }
            val metadata = runCatching { backup.getCloudMetadata() }.getOrNull()
            _state.update {
                it.copy(
                    cloudRestoreAvailable = metadata != null,
                    cloudRestoreLabel = metadata?.let { m ->
                        val device = m.deviceLabel?.takeIf { d -> d.isNotBlank() } ?: "another device"
                        "$device · ${m.updatedAt.take(10)}"
                    },
                )
            }
        }
    }

    private fun loadProfile() {
        val baseFlow: Flow<ProfileBaseState> = combine(
            habitRepository.allHabits,
            historyRepository.allSchedules,
            historyRepository.allCompletions,
            historyRepository.allFreezes,
            taskRepository.observeAllTasks(),
        ) { habits, schedules, completions, freezes, tasks ->
            buildBaseState(
                habits = habits,
                schedules = schedules,
                completions = completions,
                freezes = freezes,
                tasks = tasks,
            )
        }

        viewModelScope.launch {
            combine(
                baseFlow,
                contactRepository.allContacts,
                focusRepository.observeAllSessions(),
            ) { base, contacts, sessions ->
                ProfileState(
                    isLoading = false,
                    memberSinceLabel = base.memberSinceLabel,
                    routineCount = base.routineCount,
                    abstinenceCount = base.abstinenceCount,
                    bestStreakDays = base.bestStreakDays,
                    tasksDone = base.tasksDone,
                    tasksPending = base.tasksPending,
                    focusSessionsCompleted = sessions.count { it.status == FocusSessionStatus.COMPLETED },
                    focusMinutesTotal = sessions
                        .filter { it.status == FocusSessionStatus.COMPLETED }
                        .sumOf { it.focusElapsedMillis } / 60_000L,
                    allies = contacts
                        .sortedBy { it.name.lowercase() }
                        .map { it.toSummary() },
                )
            }.collect { profile ->
                _state.update { current ->
                    profile.copy(
                        accountUsername = current.accountUsername,
                        accountDisplayName = current.accountDisplayName,
                        cloudRestoreAvailable = current.cloudRestoreAvailable,
                        cloudRestoreLabel = current.cloudRestoreLabel,
                    )
                }
            }
        }
    }

    private fun buildBaseState(
        habits: List<HabitEntity>,
        schedules: List<HabitScheduleEntity>,
        completions: List<HabitCompletionEntity>,
        freezes: List<StreakFreezeEntity>,
        tasks: List<TaskEntity>,
    ): ProfileBaseState {
        val today = timeProvider.today()
        var bestStreak = 0L
        habits.forEach { habit ->
            val streak = if (habit.kind == HabitKind.ROUTINE) {
                val habitSchedules = schedules
                    .filter { it.habitId == habit.id }
                    .map { it.toHabitSchedule() }
                val completedDates = completions
                    .filter { it.habitId == habit.id }
                    .map { it.scheduledLocalDate }
                    .toSet()
                val frozenDates = freezes
                    .filter { it.habitId == habit.id }
                    .map { it.localDate }
                    .toSet()
                StreakEngine.calculateRoutine(
                    schedules = habitSchedules,
                    completedDates = completedDates,
                    frozenDates = frozenDates,
                    today = today,
                ).currentStreakDays.toLong()
            } else {
                HabitUtils.calculateCurrentStreak(habit, timeProvider)
            }
            if (streak > bestStreak) bestStreak = streak
        }
        val dates = habits.map { it.createdAt.toLocalDate() } + tasks.map { it.createdAt.toLocalDate() }
        val firstDate = dates.minOrNull()
        val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
        return ProfileBaseState(
            memberSinceLabel = firstDate?.format(formatter),
            routineCount = habits.count { it.kind == HabitKind.ROUTINE },
            abstinenceCount = habits.count { it.kind == HabitKind.ABSTINENCE },
            bestStreakDays = bestStreak,
            tasksDone = tasks.count { it.status == TaskStatus.DONE },
            tasksPending = tasks.count { !it.archived && it.status == TaskStatus.PENDING },
        )
    }

    private fun AccountabilityContactEntity.toSummary(): AllySummaryUi = AllySummaryUi(
        id = id,
        name = name,
        phone = phone,
        sendDaily = sendDaily,
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                val container = app.container
                ProfileViewModel(
                    container.habitRepository,
                    container.habitHistoryRepository,
                    container.taskRepository,
                    container.contactRepository,
                    container.focusRepository,
                    container.timeProvider,
                    container.socialRepository,
                    container.backupRepository,
                )
            }
        }
    }
}
