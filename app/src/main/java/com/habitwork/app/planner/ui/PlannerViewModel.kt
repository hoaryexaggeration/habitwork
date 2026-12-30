package com.habitwork.app.planner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.AppContainer
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskEventEntity
import com.habitwork.app.data.db.TaskListEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.data.db.TaskSubtaskEntity
import com.habitwork.app.domain.task.TaskRecurrenceCalculator
import com.habitwork.app.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PlannerScope { ALL, DAY, OVERDUE, ARCHIVED }

enum class TaskSortOption { DUE_DATE, PRIORITY, TITLE, CREATED }

data class HabitOptionUi(
    val id: Long,
    val name: String,
)

private data class TaskListFilter(
    val inboxOnly: Boolean = false,
    val listId: Long? = null,
)

data class PlannerState(
    val tasks: List<TaskEntity> = emptyList(),
    val lists: List<TaskListEntity> = emptyList(),
    val subtasksByTask: Map<Long, List<TaskSubtaskEntity>> = emptyMap(),
    val selectedDayKey: String = DateUtils.todayKey(),
    val scope: PlannerScope = PlannerScope.ALL,
    val inboxOnly: Boolean = false,
    val selectedListId: Long? = null,
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val sortOption: TaskSortOption = TaskSortOption.DUE_DATE,
    val lastDeletedTask: TaskEntity? = null,
    val lastDeletedSubtasks: List<TaskSubtaskEntity> = emptyList(),
    val habits: List<HabitOptionUi> = emptyList(),
    val habitNames: Map<Long, String> = emptyMap(),
    val saveError: String? = null,
)

class PlannerViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.taskRepository
    private val habitRepository = container.habitRepository

    private val selectedDay = MutableStateFlow(DateUtils.todayKey())
    private val scope = MutableStateFlow(PlannerScope.ALL)
    private val listFilter = MutableStateFlow(TaskListFilter())
    private val searchQuery = MutableStateFlow("")
    private val sortOption = MutableStateFlow(TaskSortOption.DUE_DATE)
    private data class DeletedTask(val task: TaskEntity, val subtasks: List<TaskSubtaskEntity>)
    private val lastDeleted = MutableStateFlow<DeletedTask?>(null)
    private val saveError = MutableStateFlow<String?>(null)

    private val filters = combine(selectedDay, scope, listFilter, searchQuery, sortOption) { dayKey, currentScope, filter, query, sort ->
        PlannerFilter(dayKey, currentScope, filter, query, sort)
    }

    private data class PlannerFilter(
        val dayKey: String,
        val scope: PlannerScope,
        val filter: TaskListFilter,
        val searchQuery: String,
        val sortOption: TaskSortOption,
    )

    private data class PlannerContent(
        val tasks: List<TaskEntity>,
        val lists: List<TaskListEntity>,
        val subtasks: List<TaskSubtaskEntity>,
    )

    private data class PlannerExtras(
        val deleted: DeletedTask?,
        val activeHabits: List<HabitEntity>,
        val archivedHabits: List<HabitEntity>,
    )

    val state: StateFlow<PlannerState> = combine(
        combine(
            repository.observeAllTasks(),
            repository.observeLists(),
            repository.observeAllSubtasks(),
        ) { tasks, lists, subtasks ->
            PlannerContent(tasks, lists, subtasks)
        },
        filters,
        combine(
            lastDeleted,
            combine(
                habitRepository.allHabits,
                habitRepository.archivedHabits,
            ) { active, archived -> Pair(active, archived) },
        ) { deleted, (active, archived) ->
            PlannerExtras(deleted = deleted, activeHabits = active, archivedHabits = archived)
        },
        saveError,
    ) { content, selection, extras, error ->
        val tasks = content.tasks
        val lists = content.lists
        val subtasks = content.subtasks
        val deleted = extras.deleted
        val (dayKey, currentScope, filter, query, sort) = selection
        val today = DateUtils.todayKey()
        val todayDate = DateUtils.parseDayKey(today)
        val visible = tasks
            .filter { task ->
                val inScope = when (currentScope) {
                    PlannerScope.ALL -> !task.archived
                    PlannerScope.DAY -> !task.archived && task.dayKey == dayKey
                    PlannerScope.OVERDUE -> TaskRecurrenceCalculator.isOverdue(
                        dayKey = task.dayKey,
                        status = task.status,
                        archived = task.archived,
                        today = todayDate,
                    )
                    PlannerScope.ARCHIVED -> task.archived
                }
                val inList = when {
                    filter.inboxOnly -> task.listId == null
                    filter.listId != null -> task.listId == filter.listId
                    else -> true
                }
                val inSearch = if (query.isBlank()) true else {
                    val haystack = (task.title + " " + task.notes + " " + task.tags).lowercase()
                    haystack.contains(query.trim().lowercase())
                }
                inScope && inList && inSearch
            }
            .sortedWith(taskComparator(currentScope, sort, today))
        PlannerState(
            tasks = visible,
            lists = lists,
            subtasksByTask = subtasks.groupBy { it.taskId },
            selectedDayKey = dayKey,
            scope = currentScope,
            inboxOnly = filter.inboxOnly,
            selectedListId = filter.listId,
            isLoading = false,
            searchQuery = query,
            sortOption = sort,
            lastDeletedTask = deleted?.task,
            lastDeletedSubtasks = deleted?.subtasks ?: emptyList(),
            habits = extras.activeHabits
                .map { HabitOptionUi(id = it.id, name = it.name) }
                .sortedBy { it.name.lowercase() },
            habitNames = (extras.activeHabits + extras.archivedHabits).associate { it.id to it.name },
            saveError = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlannerState(),
    )

    private val _historyEvents = MutableStateFlow<List<TaskEventEntity>>(emptyList())
    val historyEvents: StateFlow<List<TaskEventEntity>> = _historyEvents

    fun selectDay(dayKey: String) {
        selectedDay.value = dayKey
        scope.value = PlannerScope.DAY
    }

    fun setScope(newScope: PlannerScope) {
        scope.value = newScope
    }

    fun setListFilter(inboxOnly: Boolean = false, listId: Long? = null) {
        listFilter.value = TaskListFilter(inboxOnly = inboxOnly, listId = listId)
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSortOption(option: TaskSortOption) {
        sortOption.value = option
    }

    fun saveTask(task: TaskEntity, newSubtasks: List<String> = emptyList()) {
        viewModelScope.launch {
            val linkedHabitId = task.linkedHabitId
            if (linkedHabitId != null && habitRepository.getHabit(linkedHabitId) == null) {
                saveError.value = "Linked habit not found"
                return@launch
            }
            runCatching {
                if (task.id == 0L) {
                    container.createTaskUseCase(task, newSubtasks)
                } else {
                    container.updateTaskUseCase(task)
                }
            }.onSuccess {
                saveError.value = null
            }.onFailure { error ->
                saveError.value = error.message?.takeIf { it.isNotBlank() } ?: "Could not save task"
            }
        }
    }

    fun clearSaveError() {
        saveError.value = null
    }

    fun toggleTask(task: TaskEntity) {
        viewModelScope.launch {
            when (task.status) {
                TaskStatus.DONE, TaskStatus.SKIPPED -> container.reopenTaskUseCase(task)
                TaskStatus.PENDING -> container.completeTaskUseCase(task)
            }
        }
    }

    fun skipTask(task: TaskEntity) {
        viewModelScope.launch { container.skipTaskUseCase(task) }
    }

    fun deferTask(task: TaskEntity, targetDayKey: String) {
        viewModelScope.launch { container.deferTaskUseCase(task, targetDayKey) }
    }

    fun archiveTask(task: TaskEntity, archived: Boolean) {
        viewModelScope.launch { container.archiveTaskUseCase(task, archived) }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            val task = repository.getTask(taskId) ?: return@launch
            val subs = repository.getSubtasksForTask(taskId)
            lastDeleted.value = DeletedTask(task, subs)
            container.deleteTaskUseCase(taskId)
        }
    }

    fun undoDelete() {
        viewModelScope.launch {
            val deleted = lastDeleted.value ?: return@launch
            val task = deleted.task
            val subs = deleted.subtasks
            container.createTaskUseCase(
                task.copy(id = 0, status = TaskStatus.PENDING, archived = false),
                subs.map { it.title },
            )
            lastDeleted.value = null
        }
    }

    fun clearUndo() {
        lastDeleted.value = null
    }

    fun duplicateTask(task: TaskEntity) {
        viewModelScope.launch {
            val copy = task.copy(id = 0, status = TaskStatus.PENDING, archived = false)
            container.createTaskUseCase(copy)
        }
    }

    fun addSubtask(taskId: Long, title: String) {
        viewModelScope.launch { container.addSubtaskUseCase(taskId, title) }
    }

    fun toggleSubtask(subtask: TaskSubtaskEntity) {
        viewModelScope.launch { container.toggleSubtaskUseCase(subtask) }
    }

    fun deleteSubtask(subtaskId: Long) {
        viewModelScope.launch { container.deleteSubtaskUseCase(subtaskId) }
    }

    fun addList(name: String) {
        viewModelScope.launch { container.createTaskListUseCase(name) }
    }

    fun deleteList(listId: Long) {
        viewModelScope.launch { container.deleteTaskListUseCase(listId) }
    }

    fun loadHistory(task: TaskEntity) {
        viewModelScope.launch {
            _historyEvents.value = repository.getEventsForTask(task.id)
        }
    }

    private fun taskComparator(scope: PlannerScope, sort: TaskSortOption, today: String): Comparator<TaskEntity> {
        val base = when (sort) {
            TaskSortOption.PRIORITY -> compareByDescending<TaskEntity> { priorityRank(it.priority) }
            TaskSortOption.TITLE -> compareBy<TaskEntity> { it.title.lowercase() }
            TaskSortOption.CREATED -> compareByDescending<TaskEntity> { it.createdAt }
            TaskSortOption.DUE_DATE -> compareBy<TaskEntity> { it.dayKey }
        }
        return if (sort == TaskSortOption.DUE_DATE) {
            compareBy<TaskEntity>(
                { it.dayKey },
                { it.hour == null },
                { it.hour ?: 0 },
                { it.minute ?: 0 },
                { -it.id },
            )
        } else {
            base.thenBy { it.dayKey }.thenBy { it.hour ?: 0 }.thenBy { it.minute ?: 0 }
        }
    }

    private fun priorityRank(priority: com.habitwork.app.domain.task.TaskPriority): Int = when (priority) {
        com.habitwork.app.domain.task.TaskPriority.HIGH -> 3
        com.habitwork.app.domain.task.TaskPriority.MEDIUM -> 2
        com.habitwork.app.domain.task.TaskPriority.LOW -> 1
        com.habitwork.app.domain.task.TaskPriority.NONE -> 0
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                PlannerViewModel(app.container)
            }
        }
    }
}
