package com.habitwork.app.planner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.AppContainer
import com.habitwork.app.HabitWorkApp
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
)

class PlannerViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.taskRepository

    private val selectedDay = MutableStateFlow(DateUtils.todayKey())
    private val scope = MutableStateFlow(PlannerScope.ALL)
    private val listFilter = MutableStateFlow(TaskListFilter())

    private val filters = combine(selectedDay, scope, listFilter) { dayKey, currentScope, filter ->
        Triple(dayKey, currentScope, filter)
    }

    val state: StateFlow<PlannerState> = combine(
        repository.observeAllTasks(),
        repository.observeLists(),
        repository.observeAllSubtasks(),
        filters,
    ) { tasks, lists, subtasks, selection ->
        val (dayKey, currentScope, filter) = selection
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
                inScope && inList
            }
            .sortedWith(
                when (currentScope) {
                    PlannerScope.ARCHIVED ->
                        compareByDescending<TaskEntity> { it.dayKey }.thenByDescending { it.id }
                    else -> compareBy<TaskEntity>(
                        { if (currentScope == PlannerScope.ALL || currentScope == PlannerScope.OVERDUE) it.dayKey else "" },
                        { it.hour == null },
                        { it.hour ?: 0 },
                        { it.minute ?: 0 },
                        { -it.id },
                    )
                }
            )
        PlannerState(
            tasks = visible,
            lists = lists,
            subtasksByTask = subtasks.groupBy { it.taskId },
            selectedDayKey = dayKey,
            scope = currentScope,
            inboxOnly = filter.inboxOnly,
            selectedListId = filter.listId,
            isLoading = false,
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

    fun saveTask(task: TaskEntity, newSubtasks: List<String> = emptyList()) {
        viewModelScope.launch {
            if (task.id == 0L) {
                container.createTaskUseCase(task, newSubtasks)
            } else {
                container.updateTaskUseCase(task)
            }
        }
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
        viewModelScope.launch { container.deleteTaskUseCase(taskId) }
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

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                PlannerViewModel(app.container)
            }
        }
    }
}
