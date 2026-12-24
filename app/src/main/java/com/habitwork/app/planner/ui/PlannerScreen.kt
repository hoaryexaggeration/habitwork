package com.habitwork.app.planner.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskEventEntity
import com.habitwork.app.data.db.TaskListEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.data.db.TaskSubtaskEntity
import com.habitwork.app.domain.task.TaskEventType
import com.habitwork.app.domain.task.TaskPriority
import com.habitwork.app.domain.task.TaskRecurrenceKind
import com.habitwork.app.domain.habit.WeekdayCodec
import java.time.DayOfWeek
import com.habitwork.app.ui.TimePickerDialog
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.components.pressBounce
import com.habitwork.app.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(
    viewModel: PlannerViewModel = viewModel(factory = PlannerViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val historyEvents by viewModel.historyEvents.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showTaskEditor by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showListsDialog by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var subtaskTask by remember { mutableStateOf<TaskEntity?>(null) }
    var historyTask by remember { mutableStateOf<TaskEntity?>(null) }
    var deferTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    LaunchedEffect(state.lastDeletedTask) {
        if (state.lastDeletedTask != null) {
            val result = snackbarHostState.showSnackbar(
                message = "Task deleted",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoDelete()
            } else {
                viewModel.clearUndo()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1B2A4A),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Planner",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Capture, plan, finish",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { showListsDialog = true }) {
                        Text("Lists")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    Surface(
                        onClick = { showFilterMenu = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                    ) {
                        Text(
                            text = "Filter: ${filterButtonLabel(state)} \u25BE",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showFilterMenu,
                        onDismissRequest = { showFilterMenu = false }
                    ) {
                        FilterMenuHeader("Show")
                        FilterMenuItem("All", state.scope == PlannerScope.ALL) {
                            viewModel.setScope(PlannerScope.ALL)
                            showFilterMenu = false
                        }
                        FilterMenuItem(
                            "Today",
                            state.scope == PlannerScope.DAY && state.selectedDayKey == DateUtils.todayKey()
                        ) {
                            viewModel.selectDay(DateUtils.todayKey())
                            showFilterMenu = false
                        }
                        FilterMenuItem(
                            "Tomorrow",
                            state.scope == PlannerScope.DAY && state.selectedDayKey == DateUtils.tomorrowKey()
                        ) {
                            viewModel.selectDay(DateUtils.tomorrowKey())
                            showFilterMenu = false
                        }
                        val yesterday = DateUtils.parseDayKey(DateUtils.todayKey())
                            .minusDays(1)
                            .format(DateUtils.DAY_FORMATTER)
                        FilterMenuItem(
                            "Yesterday",
                            state.scope == PlannerScope.DAY && state.selectedDayKey == yesterday
                        ) {
                            viewModel.selectDay(yesterday)
                            showFilterMenu = false
                        }
                        FilterMenuItem("Overdue", state.scope == PlannerScope.OVERDUE) {
                            viewModel.setScope(PlannerScope.OVERDUE)
                            showFilterMenu = false
                        }
                        FilterMenuItem("Archived", state.scope == PlannerScope.ARCHIVED) {
                            viewModel.setScope(PlannerScope.ARCHIVED)
                            showFilterMenu = false
                        }
                        FilterMenuHeader("List")
                        FilterMenuItem(
                            "All lists",
                            !state.inboxOnly && state.selectedListId == null
                        ) {
                            viewModel.setListFilter()
                            showFilterMenu = false
                        }
                        FilterMenuItem("Inbox", state.inboxOnly) {
                            viewModel.setListFilter(inboxOnly = true)
                            showFilterMenu = false
                        }
                        state.lists.forEach { list ->
                            FilterMenuItem(list.name, state.selectedListId == list.id) {
                                viewModel.setListFilter(listId = list.id)
                                showFilterMenu = false
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text("Search tasks") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Box {
                    Surface(
                        onClick = { showSortMenu = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                    ) {
                        Text(
                            text = "Sort: ${state.sortOption.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }} \u25BE",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        TaskSortOption.values().forEach { option ->
                            FilterMenuItem(
                                label = option.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                                selected = state.sortOption == option,
                            ) {
                                viewModel.setSortOption(option)
                                showSortMenu = false
                            }
                        }
                    }
                }
            }

            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                state.tasks.isEmpty() -> {
                    EmptyPlannerState(
                        dayKey = state.selectedDayKey,
                        scope = state.scope,
                        onAddTask = {
                            editingTask = null
                            showTaskEditor = true
                        }
                    )
                }
                else -> {
                    val sections = remember(state.tasks, state.scope, state.selectedDayKey) {
                        buildPlannerSections(state)
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sections.forEach { section ->
                            section.title?.let { title ->
                                item(key = "section-$title") {
                                    TaskSectionHeader(title = title, count = section.tasks.size)
                                }
                            }
                            items(section.tasks, key = { it.id }) { task ->
                                TaskCard(
                                    task = task,
                                    listName = state.lists.firstOrNull { it.id == task.listId }?.name,
                                    subtasks = state.subtasksByTask[task.id].orEmpty(),
                                    showDate = state.scope == PlannerScope.ALL,
                                    onToggle = { viewModel.toggleTask(task) },
                                    onSkip = { viewModel.skipTask(task) },
                                    onEdit = {
                                        editingTask = task
                                        showTaskEditor = true
                                    },
                                    onSubtasks = { subtaskTask = task },
                                    onDefer = { deferTask = task },
                                    onArchive = { viewModel.archiveTask(task, !task.archived) },
                                    onHistory = { historyTask = task },
                                    onDuplicate = { viewModel.duplicateTask(task) },
                                    onDelete = { viewModel.deleteTask(task.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingTask = null
                showTaskEditor = true
            },
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add task"
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (showTaskEditor) {
        TaskEditorDialog(
            initialTask = editingTask,
            initialDayKey = if (state.scope == PlannerScope.DAY) state.selectedDayKey else DateUtils.todayKey(),
            lists = state.lists,
            onDismiss = { showTaskEditor = false },
            onSave = { task, newSubtasks ->
                viewModel.saveTask(task, newSubtasks)
                showTaskEditor = false
            }
        )
    }

    if (showListsDialog) {
        TaskListsDialog(
            lists = state.lists,
            onAdd = { viewModel.addList(it) },
            onDelete = { viewModel.deleteList(it) },
            onDismiss = { showListsDialog = false }
        )
    }

    subtaskTask?.let { task ->
        TaskSubtasksDialog(
            task = task,
            subtasks = state.subtasksByTask[task.id].orEmpty(),
            onAdd = { viewModel.addSubtask(task.id, it) },
            onToggle = { viewModel.toggleSubtask(it) },
            onDelete = { viewModel.deleteSubtask(it) },
            onDismiss = { subtaskTask = null }
        )
    }

    historyTask?.let { task ->
        TaskHistoryDialog(
            task = task,
            events = historyEvents,
            onLoad = { viewModel.loadHistory(task) },
            onDismiss = { historyTask = null }
        )
    }

    deferTask?.let { task ->
        DeferTaskDialog(
            task = task,
            onDefer = { dayKey ->
                viewModel.deferTask(task, dayKey)
                deferTask = null
            },
            onDismiss = { deferTask = null }
        )
    }
}

private data class PlannerTaskSection(
    val title: String?,
    val tasks: List<TaskEntity>,
)

private fun buildPlannerSections(state: PlannerState): List<PlannerTaskSection> {
    if (state.scope != PlannerScope.ALL) return listOf(PlannerTaskSection(null, state.tasks))
    val today = DateUtils.todayKey()
    val tomorrow = DateUtils.tomorrowKey()
    val overdue = state.tasks.filter { it.status == TaskStatus.PENDING && it.dayKey < today }
    val todayTasks = state.tasks.filter { it.dayKey == today }
    val tomorrowTasks = state.tasks.filter { it.dayKey == tomorrow }
    val later = state.tasks.filter { it.dayKey > tomorrow }
    val earlier = state.tasks.filter { it.dayKey < today && it.status != TaskStatus.PENDING }
    return listOf(
        "Overdue" to overdue,
        "Today" to todayTasks,
        "Tomorrow" to tomorrowTasks,
        "Later" to later,
        "Earlier" to earlier,
    ).filter { it.second.isNotEmpty() }.map { PlannerTaskSection(it.first, it.second) }
}

private fun filterButtonLabel(state: PlannerState): String {
    val scopeLabel = when (state.scope) {
        PlannerScope.ALL -> "All tasks"
        PlannerScope.OVERDUE -> "Overdue"
        PlannerScope.ARCHIVED -> "Archived"
        PlannerScope.DAY -> {
            val today = DateUtils.todayKey()
            val tomorrow = DateUtils.tomorrowKey()
            val yesterday = DateUtils.parseDayKey(today).minusDays(1).format(DateUtils.DAY_FORMATTER)
            when (state.selectedDayKey) {
                today -> "Today"
                tomorrow -> "Tomorrow"
                yesterday -> "Yesterday"
                else -> DateUtils.formatDayKey(state.selectedDayKey)
            }
        }
    }
    val listLabel = when {
        state.inboxOnly -> "Inbox"
        state.selectedListId != null -> state.lists.firstOrNull { it.id == state.selectedListId }?.name
        else -> null
    }
    return if (listLabel == null) scopeLabel else "$scopeLabel \u00B7 $listLabel"
}

private fun taskDateLabel(dayKey: String): String {
    val today = DateUtils.todayKey()
    val tomorrow = DateUtils.tomorrowKey()
    val yesterday = DateUtils.parseDayKey(today).minusDays(1).format(DateUtils.DAY_FORMATTER)
    return when (dayKey) {
        today -> "Today"
        tomorrow -> "Tomorrow"
        yesterday -> "Yesterday"
        else -> DateUtils.formatDayKey(dayKey)
    }
}

@Composable
fun TaskSectionHeader(title: String, count: Int) {
    Text(
        text = "$title ($count)",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
    )
}

@Composable
private fun FilterMenuHeader(title: String) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterMenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    modifier = Modifier.size(18.dp)
                )
            }
        } else null,
        onClick = onClick
    )
}

@Composable
fun DayChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    )
}

@Composable
fun EmptyPlannerState(dayKey: String, scope: PlannerScope, onAddTask: () -> Unit) {
    val dayLabel = if (dayKey == DateUtils.todayKey()) "today" else DateUtils.formatDayKey(dayKey)
    val title = when (scope) {
        PlannerScope.ALL -> "No tasks"
        PlannerScope.OVERDUE -> "No overdue tasks"
        PlannerScope.ARCHIVED -> "No archived tasks"
        PlannerScope.DAY -> "No tasks for $dayLabel"
    }
    val detail = when (scope) {
        PlannerScope.ALL -> "Tap Add Task to create your first task."
        PlannerScope.OVERDUE -> "Past pending tasks stay here until you finish, skip or defer them."
        PlannerScope.ARCHIVED -> "Archived tasks stay here until you restore them."
        PlannerScope.DAY -> "Add a task or pick another day."
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.EventNote,
                contentDescription = "Tasks",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = title,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = detail,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (scope != PlannerScope.ARCHIVED) {
                DuolingoButton(
                    text = "Add Task",
                    onClick = onAddTask,
                    leadingIcon = Icons.Default.Add,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
fun TaskCard(
    task: TaskEntity,
    listName: String?,
    subtasks: List<TaskSubtaskEntity>,
    showDate: Boolean = false,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
    onEdit: () -> Unit,
    onSubtasks: () -> Unit,
    onDefer: () -> Unit,
    onArchive: () -> Unit,
    onHistory: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val isDone = task.status == TaskStatus.DONE
    val isSkipped = task.status == TaskStatus.SKIPPED
    val isPending = task.status == TaskStatus.PENDING
    val isOverdue = isPending && !task.archived && DateUtils.isPast(task.dayKey)
    val completedSubtasks = subtasks.count { it.done }
    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isDone) MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
            else if (isSkipped) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f)
            else MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            val toggleInteractionSource = remember { MutableInteractionSource() }
            IconButton(
                onClick = onToggle,
                interactionSource = toggleInteractionSource,
                modifier = Modifier.pressBounce(toggleInteractionSource),
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDone) MaterialTheme.colorScheme.secondary
                            else if (isSkipped) MaterialTheme.colorScheme.onSurfaceVariant
                            else Color.Transparent
                        )
                        .border(
                            width = 2.dp,
                            color = if (isDone) MaterialTheme.colorScheme.secondary
                            else if (isSkipped) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isDone) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Done",
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (isSkipped) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Skipped",
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = task.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDone) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        else if (isSkipped) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (task.notes.isNotBlank()) {
                    Text(
                        text = task.notes,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.priority != TaskPriority.NONE) {
                        Text(
                            text = priorityLabel(task.priority),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = priorityColor(task.priority)
                        )
                    }
                    listName?.let {
                        Text(
                            text = it,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (showDate || isOverdue) {
                        Text(
                            text = if (isOverdue) {
                                "Overdue · ${taskDateLabel(task.dayKey)}"
                            } else {
                                taskDateLabel(task.dayKey)
                            },
                            fontSize = 11.sp,
                            fontWeight = if (isOverdue) FontWeight.Bold else FontWeight.Normal,
                            color = if (isOverdue) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val hour = task.hour
                    val minute = task.minute
                    if (hour != null && minute != null) {
                        Text(
                            text = DateUtils.formatTime(hour, minute),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (task.startDayKey != null || task.startHour != null) {
                    val startText = buildString {
                        append("Start: ")
                        append(task.startDayKey ?: task.dayKey)
                        if (task.startHour != null && task.startMinute != null) {
                            append(" ")
                            append(DateUtils.formatTime(task.startHour, task.startMinute))
                        }
                    }
                    Text(
                        text = startText,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isPending && task.reminderHour != null && task.reminderMinute != null) {
                    Text(
                        text = "Reminder ${DateUtils.formatTime(task.reminderHour, task.reminderMinute)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }

                recurrenceLabel(task)?.let { label ->
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                if (task.tags.isNotBlank()) {
                    Text(
                        text = task.tags.split(',').joinToString("  ") { "#$it" },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                task.linkedFocusSessionId?.let { sessionId ->
                    Text(
                        text = "Focus session #$sessionId",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                if (subtasks.isNotEmpty()) {
                    Text(
                        text = "Subtasks $completedSubtasks/${subtasks.size}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPending) {
                    IconButton(onClick = onSkip) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Skip",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More actions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            onClick = {
                                showMenu = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Subtasks") },
                            onClick = {
                                showMenu = false
                                onSubtasks()
                            }
                        )
                        if (isPending) {
                            DropdownMenuItem(
                                text = { Text("Defer") },
                                onClick = {
                                    showMenu = false
                                    onDefer()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (task.archived) "Restore" else "Archive") },
                            onClick = {
                                showMenu = false
                                onArchive()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("History") },
                            onClick = {
                                showMenu = false
                                onHistory()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate") },
                            onClick = {
                                showMenu = false
                                onDuplicate()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                showMenu = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TaskEditorDialog(
    initialTask: TaskEntity?,
    initialDayKey: String,
    lists: List<TaskListEntity>,
    onDismiss: () -> Unit,
    onSave: (TaskEntity, List<String>) -> Unit,
) {
    val today = DateUtils.todayKey()
    val tomorrow = DateUtils.tomorrowKey()
    val yesterday = DateUtils.parseDayKey(today).minusDays(1).format(DateUtils.DAY_FORMATTER)

    var title by remember(initialTask?.id) { mutableStateOf(initialTask?.title ?: "") }
    var notes by remember(initialTask?.id) { mutableStateOf(initialTask?.notes ?: "") }
    var dueDayKey by remember(initialTask?.id) { mutableStateOf(initialTask?.dayKey ?: initialDayKey) }
    var dueHour by remember(initialTask?.id) { mutableStateOf(initialTask?.hour) }
    var dueMinute by remember(initialTask?.id) { mutableStateOf(initialTask?.minute) }
    var startDayKey by remember(initialTask?.id) { mutableStateOf(initialTask?.startDayKey ?: "") }
    var startHour by remember(initialTask?.id) { mutableStateOf(initialTask?.startHour) }
    var startMinute by remember(initialTask?.id) { mutableStateOf(initialTask?.startMinute) }
    var priority by remember(initialTask?.id) { mutableStateOf(initialTask?.priority ?: TaskPriority.NONE) }
    var selectedListId by remember(initialTask?.id) { mutableStateOf(initialTask?.listId) }
    var tags by remember(initialTask?.id) { mutableStateOf(initialTask?.tags ?: "") }
    var reminderHour by remember(initialTask?.id) { mutableStateOf(initialTask?.reminderHour) }
    var reminderMinute by remember(initialTask?.id) { mutableStateOf(initialTask?.reminderMinute) }
    var recurrenceKind by remember(initialTask?.id) {
        mutableStateOf(initialTask?.recurrenceKind ?: TaskRecurrenceKind.NONE)
    }
    var intervalText by remember(initialTask?.id) {
        mutableStateOf((initialTask?.recurrenceIntervalDays ?: 1).toString())
    }
    var selectedWeekdays by remember(initialTask?.id) {
        mutableStateOf(WeekdayCodec.decode(initialTask?.recurrenceWeekdays ?: ""))
    }
    var subtasksText by remember { mutableStateOf("") }
    var timePickerFor by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTask == null) "Add Task" else "Edit Task") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = dueDayKey,
                    onValueChange = { dueDayKey = it },
                    label = { Text("Due date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayChip("Yesterday", dueDayKey == yesterday) { dueDayKey = yesterday }
                    DayChip("Today", dueDayKey == today) { dueDayKey = today }
                    DayChip("Tomorrow", dueDayKey == tomorrow) { dueDayKey = tomorrow }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(onClick = { timePickerFor = "due" }) {
                        Text(
                            if (dueHour != null) DateUtils.formatTime(dueHour ?: 0, dueMinute ?: 0)
                            else "Due time"
                        )
                    }
                    if (dueHour != null) {
                        TextButton(onClick = {
                            dueHour = null
                            dueMinute = null
                        }) { Text("Clear") }
                    }
                }

                Text("Priority", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskPriority.values().forEach { item ->
                        FilterChip(
                            selected = priority == item,
                            onClick = { priority = item },
                            label = { Text(priorityLabel(item)) }
                        )
                    }
                }

                Text("List", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedListId == null,
                        onClick = { selectedListId = null },
                        label = { Text("Inbox") }
                    )
                    lists.forEach { list ->
                        FilterChip(
                            selected = selectedListId == list.id,
                            onClick = { selectedListId = list.id },
                            label = { Text(list.name) }
                        )
                    }
                }

                TextField(
                    value = startDayKey,
                    onValueChange = { startDayKey = it },
                    label = { Text("Start date (optional, YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(onClick = { timePickerFor = "start" }) {
                        Text(
                            if (startHour != null) DateUtils.formatTime(startHour ?: 0, startMinute ?: 0)
                            else "Start time"
                        )
                    }
                    if (startHour != null) {
                        TextButton(onClick = {
                            startHour = null
                            startMinute = null
                        }) { Text("Clear") }
                    }
                }

                TextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Tags (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Repeat", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskRecurrenceKind.values().forEach { kind ->
                        FilterChip(
                            selected = recurrenceKind == kind,
                            onClick = { recurrenceKind = kind },
                            label = { Text(recurrenceLabel(kind)) }
                        )
                    }
                }
                if (recurrenceKind == TaskRecurrenceKind.EVERY_N_DAYS) {
                    TextField(
                        value = intervalText,
                        onValueChange = { intervalText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Days between occurrences") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (recurrenceKind == TaskRecurrenceKind.WEEKLY) {
                    Text("Weekdays", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DayOfWeek.values().forEach { day ->
                            FilterChip(
                                selected = day in selectedWeekdays,
                                onClick = {
                                    selectedWeekdays = if (day in selectedWeekdays) {
                                        selectedWeekdays - day
                                    } else {
                                        selectedWeekdays + day
                                    }
                                },
                                label = { Text(day.name.take(3)) }
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(onClick = { timePickerFor = "reminder" }) {
                        Text(
                            if (reminderHour != null) {
                                "Reminder ${DateUtils.formatTime(reminderHour ?: 0, reminderMinute ?: 0)}"
                            } else "Reminder time"
                        )
                    }
                    if (reminderHour != null) {
                        TextButton(onClick = {
                            reminderHour = null
                            reminderMinute = null
                        }) { Text("Clear") }
                    }
                }

                if (initialTask == null) {
                    TextField(
                        value = subtasksText,
                        onValueChange = { subtasksText = it },
                        label = { Text("Subtasks (one per line)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanDay = dueDayKey.trim()
                    val cleanStartDay = startDayKey.trim().takeIf { it.isNotBlank() }
                    val interval = intervalText.trim().toIntOrNull() ?: 1
                    val parsedDay = runCatching { DateUtils.parseDayKey(cleanDay) }.getOrNull()
                    val parsedStart = cleanStartDay?.let {
                        runCatching { DateUtils.parseDayKey(it) }.getOrNull()
                    }
                    val validationError = when {
                        title.isBlank() -> "Task title must not be blank"
                        parsedDay == null -> "Due date must be yyyy-MM-dd"
                        cleanStartDay != null && parsedStart == null -> "Start date must be yyyy-MM-dd"
                        recurrenceKind == TaskRecurrenceKind.EVERY_N_DAYS && interval !in 1..365 ->
                            "Interval must be 1 to 365 days"
                        recurrenceKind == TaskRecurrenceKind.WEEKLY && selectedWeekdays.isEmpty() ->
                            "Select at least one weekday"
                        else -> null
                    }
                    if (validationError != null) {
                        error = validationError
                    } else {
                        val base = initialTask ?: TaskEntity(
                            title = title.trim(),
                            dayKey = cleanDay,
                        )
                        val updated = base.copy(
                            title = title.trim(),
                            notes = notes.trim(),
                            dayKey = cleanDay,
                            hour = dueHour,
                            minute = dueMinute,
                            listId = selectedListId,
                            priority = priority,
                            startDayKey = cleanStartDay,
                            startHour = startHour,
                            startMinute = startMinute,
                            tags = tags.trim(),
                            reminderHour = reminderHour,
                            reminderMinute = reminderMinute,
                            recurrenceKind = recurrenceKind,
                            recurrenceIntervalDays = interval,
                            recurrenceWeekdays = if (recurrenceKind == TaskRecurrenceKind.WEEKLY) WeekdayCodec.encode(selectedWeekdays) else "",
                        )
                        val newSubtasks = if (initialTask == null) {
                            subtasksText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        } else emptyList()
                        onSave(updated, newSubtasks)
                    }
                },
                enabled = title.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (timePickerFor != null) {
        val target = timePickerFor
        val initialHour = when (target) {
            "start" -> startHour ?: 8
            "reminder" -> reminderHour ?: 8
            else -> dueHour ?: 8
        }
        val initialMinute = when (target) {
            "start" -> startMinute ?: 0
            "reminder" -> reminderMinute ?: 0
            else -> dueMinute ?: 0
        }
        TimePickerDialog(
            initialHour = initialHour,
            initialMinute = initialMinute,
            onDismiss = { timePickerFor = null },
            onConfirm = { h, m ->
                when (target) {
                    "start" -> {
                        startHour = h
                        startMinute = m
                    }
                    "reminder" -> {
                        reminderHour = h
                        reminderMinute = m
                    }
                    else -> {
                        dueHour = h
                        dueMinute = m
                    }
                }
                timePickerFor = null
            }
        )
    }
}

@Composable
fun TaskListsDialog(
    lists: List<TaskListEntity>,
    onAdd: (String) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Task lists") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("New list name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onAdd(newName)
                                newName = ""
                            }
                        },
                        enabled = newName.isNotBlank()
                    ) {
                        Text("Add")
                    }
                }
                Text(
                    text = "Deleting a list moves its tasks to Inbox.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (lists.isEmpty()) {
                    Text("No lists yet. Inbox is always available.", fontSize = 14.sp)
                }
                lists.forEach { list ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = list.name,
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Medium
                        )
                        TextButton(onClick = { onDelete(list.id) }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun TaskSubtasksDialog(
    task: TaskEntity,
    subtasks: List<TaskSubtaskEntity>,
    onAdd: (String) -> Unit,
    onToggle: (TaskSubtaskEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var newTitle by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Subtasks") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(task.title, fontWeight = FontWeight.SemiBold)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("New subtask") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newTitle.isNotBlank()) {
                                onAdd(newTitle)
                                newTitle = ""
                            }
                        },
                        enabled = newTitle.isNotBlank()
                    ) {
                        Text("Add")
                    }
                }
                if (subtasks.isEmpty()) {
                    Text("No subtasks yet.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                subtasks.forEach { subtask ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = subtask.done,
                            onCheckedChange = { onToggle(subtask) }
                        )
                        Text(
                            text = subtask.title,
                            modifier = Modifier.weight(1f),
                            fontSize = 14.sp
                        )
                        TextButton(onClick = { onDelete(subtask.id) }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun TaskHistoryDialog(
    task: TaskEntity,
    events: List<TaskEventEntity>,
    onLoad: (TaskEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(task.id) { onLoad(task) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Task history") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(task.title, fontWeight = FontWeight.SemiBold)
                if (events.isEmpty()) {
                    Text("No history yet.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                events.forEach { event ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(eventLabel(event.type), fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        val detail = historyDetail(event)
                        if (detail.isNotBlank()) {
                            Text(detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "Recorded ${DateUtils.epochMillisToDate(event.occurredAtEpochMillis)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun DeferTaskDialog(
    task: TaskEntity,
    onDefer: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val currentDay = runCatching { DateUtils.parseDayKey(task.dayKey) }.getOrNull()
    val today = DateUtils.parseDayKey(DateUtils.todayKey())
    val options = listOf(
        "Today" to today,
        "Tomorrow" to today.plusDays(1),
        "Next week" to today.plusDays(7),
    ).filter { (_, date) -> currentDay == null || date.isAfter(currentDay) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Defer task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(task.title, fontWeight = FontWeight.SemiBold)
                Text("Pick a new due date.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                options.forEach { (label, date) ->
                    TextButton(onClick = { onDefer(date.format(DateUtils.DAY_FORMATTER)) }) {
                        Text("$label (${date.format(DateUtils.DAY_FORMATTER)})")
                    }
                }
                if (options.isEmpty()) {
                    Text("The task is already in the future.", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun priorityLabel(priority: TaskPriority): String = when (priority) {
    TaskPriority.NONE -> "None"
    TaskPriority.LOW -> "Low"
    TaskPriority.MEDIUM -> "Medium"
    TaskPriority.HIGH -> "High"
}

@Composable
private fun priorityColor(priority: TaskPriority): Color = when (priority) {
    TaskPriority.HIGH -> MaterialTheme.colorScheme.error
    TaskPriority.MEDIUM -> MaterialTheme.colorScheme.tertiary
    TaskPriority.LOW -> MaterialTheme.colorScheme.secondary
    TaskPriority.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun recurrenceLabel(task: TaskEntity): String? = when (task.recurrenceKind) {
    TaskRecurrenceKind.NONE -> null
    TaskRecurrenceKind.DAILY -> "Repeats daily"
    TaskRecurrenceKind.WEEKDAYS -> "Repeats weekdays"
    TaskRecurrenceKind.EVERY_N_DAYS -> "Repeats every ${task.recurrenceIntervalDays} days"
    TaskRecurrenceKind.MONTHLY -> "Repeats monthly"
    TaskRecurrenceKind.WEEKLY -> {
        val days = WeekdayCodec.decode(task.recurrenceWeekdays)
        if (days.isEmpty()) "Repeats weekly" else "Repeats weekly on ${days.sortedBy { it.value }.joinToString(", ") { it.name.take(3) }}"
    }
}

private fun recurrenceLabel(kind: TaskRecurrenceKind): String = when (kind) {
    TaskRecurrenceKind.NONE -> "Off"
    TaskRecurrenceKind.DAILY -> "Daily"
    TaskRecurrenceKind.WEEKDAYS -> "Weekdays"
    TaskRecurrenceKind.EVERY_N_DAYS -> "Every N days"
    TaskRecurrenceKind.MONTHLY -> "Monthly"
    TaskRecurrenceKind.WEEKLY -> "Weekly"
}

private fun eventLabel(type: TaskEventType): String = when (type) {
    TaskEventType.COMPLETED -> "Completed"
    TaskEventType.SKIPPED -> "Skipped"
    TaskEventType.DEFERRED -> "Deferred"
    TaskEventType.REOPENED -> "Reopened"
    TaskEventType.ARCHIVED -> "Archived"
    TaskEventType.UNARCHIVED -> "Restored"
}

private fun historyDetail(event: TaskEventEntity): String = when (event.type) {
    TaskEventType.DEFERRED -> {
        val from = event.fromDayKey ?: "?"
        val to = event.toDayKey ?: "?"
        "Moved from $from to $to"
    }
    else -> event.fromDayKey?.let { "Due $it" } ?: ""
}
