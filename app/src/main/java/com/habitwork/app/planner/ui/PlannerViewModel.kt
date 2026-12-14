package com.habitwork.app.planner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.data.repository.TaskRepository
import com.habitwork.app.util.DateUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class PlannerState(
    val tasks: List<TaskEntity> = emptyList(),
    val selectedDayKey: String = DateUtils.todayKey(),
    val isLoading: Boolean = false,
    val error: String? = null
)

class PlannerViewModel(private val repository: TaskRepository) : ViewModel() {

    private val _state = MutableStateFlow(PlannerState(isLoading = true))
    val state = _state
    private var observeJob: Job? = null

    init {
        observeTasks(_state.value.selectedDayKey)
    }

    private fun observeTasks(dayKey: String) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, selectedDayKey = dayKey) }
            repository.observeTasksForDay(dayKey).collect { tasks ->
                _state.update {
                    it.copy(tasks = tasks, selectedDayKey = dayKey, isLoading = false)
                }
            }
        }
    }

    fun selectDay(dayKey: String) {
        observeTasks(dayKey)
    }

    fun addTask(title: String, notes: String, dayKey: String, hour: Int?, minute: Int?) {
        viewModelScope.launch {
            val task = TaskEntity(
                title = title,
                notes = notes,
                dayKey = dayKey,
                hour = hour,
                minute = minute,
                status = TaskStatus.PENDING,
                createdAt = LocalDateTime.now()
            )
            repository.insertTask(task)
        }
    }

    fun toggleTask(task: TaskEntity) {
        viewModelScope.launch {
            val newStatus = when (task.status) {
                TaskStatus.PENDING -> TaskStatus.DONE
                TaskStatus.DONE -> TaskStatus.PENDING
                TaskStatus.SKIPPED -> TaskStatus.PENDING
            }
            repository.updateTask(task.copy(status = newStatus))
        }
    }

    fun skipTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.updateTask(task.copy(status = TaskStatus.SKIPPED))
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
        }
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.updateTask(task)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                PlannerViewModel(TaskRepository(app.getDatabase()))
            }
        }
    }
}
