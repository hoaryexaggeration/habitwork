package com.habitwork.app.streaks.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.domain.habit.CompletionDayStatus
import com.habitwork.app.domain.habit.HabitSchedule
import com.habitwork.app.domain.habit.HabitStatistics
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.ui.TimePickerDialog
import com.habitwork.app.util.DateUtils
import java.time.DayOfWeek
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreaksScreen(
    viewModel: StreaksViewModel = viewModel(factory = StreaksViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var historyHabitId by remember { mutableStateOf<Long?>(null) }
    var scheduleHabitId by remember { mutableStateOf<Long?>(null) }
    var statsHabitId by remember { mutableStateOf<Long?>(null) }
    var relapseHabitId by remember { mutableStateOf<Long?>(null) }
    val historyHabit = state.habits.firstOrNull { it.habit.id == historyHabitId }
    val scheduleHabit = state.habits.firstOrNull { it.habit.id == scheduleHabitId }
    val statsHabit = state.habits.firstOrNull { it.habit.id == statsHabitId }
    val relapseHabit = state.habits.firstOrNull { it.habit.id == relapseHabitId }
    val context = LocalContext.current
    var showNotificationExplanation by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Tracking works with or without notification permission */ }

    fun markNotificationAsked() {
        context.getSharedPreferences(NOTIFICATION_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(NOTIFICATION_ASKED_KEY, true)
            .apply()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Top
        ) {
            TopAppBar(
                title = { Text("Streaks", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )

            if (state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (state.habits.isEmpty()) {
                EmptyStreaksState(onAddHabit = { showAddDialog = true })
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.habits) { habitWithStreak ->
                        HabitCard(
                            habit = habitWithStreak,
                            onCheckIn = { date -> viewModel.completeHabitDay(habitWithStreak.habit.id, date) },
                            onUndo = { date -> viewModel.undoHabitCompletion(habitWithStreak.habit.id, date) },
                            onShowHistory = { historyHabitId = habitWithStreak.habit.id },
                            onShowSchedule = { scheduleHabitId = habitWithStreak.habit.id },
                            onShowStats = { statsHabitId = habitWithStreak.habit.id },
                            onRelapse = { relapseHabitId = habitWithStreak.habit.id },
                            onRestart = { viewModel.restartStreak(habitWithStreak.habit) },
                            onDelete = { viewModel.deleteHabit(habitWithStreak.habit.id) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add habit"
            )
        }
    }

    if (showAddDialog) {
        AddHabitDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, kind, hour, minute ->
                viewModel.addHabit(name, kind, hour, minute)
                val hasAlarm = hour != null && minute != null
                val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED &&
                    !context.getSharedPreferences(NOTIFICATION_PREFS, Context.MODE_PRIVATE)
                        .getBoolean(NOTIFICATION_ASKED_KEY, false)
                if (hasAlarm && needsPermission) {
                    showNotificationExplanation = true
                }
            }
        )
    }

    if (historyHabit != null) {
        HabitHistoryDialog(
            habit = historyHabit,
            onDismiss = { historyHabitId = null },
            onCheckIn = { date -> viewModel.completeHabitDay(historyHabit.habit.id, date) },
            onUndo = { date -> viewModel.undoHabitCompletion(historyHabit.habit.id, date) },
            onFreeze = { date -> viewModel.freezeHabitDay(historyHabit.habit.id, date) },
            onUnfreeze = { date -> viewModel.undoHabitFreeze(historyHabit.habit.id, date) }
        )
    }

    if (scheduleHabit != null) {
        ScheduleEditorDialog(
            habit = scheduleHabit,
            onDismiss = { scheduleHabitId = null },
            onSave = { kind, intervalDays, weekdays ->
                viewModel.updateHabitSchedule(scheduleHabit.habit.id, kind, intervalDays, weekdays)
                scheduleHabitId = null
            }
        )
    }

    if (statsHabit != null) {
        HabitStatsDialog(
            habit = statsHabit,
            onDismiss = { statsHabitId = null }
        )
    }

    if (relapseHabit != null) {
        AlertDialog(
            onDismissRequest = { relapseHabitId = null },
            title = { Text("Record a relapse?") },
            text = {
                Text(
                    "This resets the clean time to zero, adds one relapse, and saves a relapse record. " +
                        "You can start a new streak at any time."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.relapseHabit(relapseHabit.habit)
                        relapseHabitId = null
                    }
                ) {
                    Text("Record relapse")
                }
            },
            dismissButton = {
                TextButton(onClick = { relapseHabitId = null }) { Text("Cancel") }
            }
        )
    }

    if (showNotificationExplanation) {
        AlertDialog(
            onDismissRequest = {
                markNotificationAsked()
                showNotificationExplanation = false
            },
            title = { Text("Allow alarm notifications?") },
            text = {
                Text(
                    "HabitWork needs notification permission to show habit alarms and full-screen reminders. " +
                        "You can still track habits without it."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        markNotificationAsked()
                        showNotificationExplanation = false
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                ) {
                    Text("Allow")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        markNotificationAsked()
                        showNotificationExplanation = false
                    }
                ) {
                    Text("Not now")
                }
            }
        )
    }
}

private const val NOTIFICATION_PREFS = "habitwork_settings"
private const val NOTIFICATION_ASKED_KEY = "notification_permission_asked"

@Composable
fun EmptyStreaksState(onAddHabit: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocalFireDepartment,
                contentDescription = "Streak",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = "No habits yet",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Add your first habit to start building streaks",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onAddHabit,
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Text("Add Habit")
            }
        }
    }
}

@Composable
fun HabitCard(
    habit: HabitWithStreak,
    onCheckIn: (LocalDate) -> Unit,
    onUndo: (LocalDate) -> Unit,
    onShowHistory: () -> Unit,
    onShowSchedule: () -> Unit,
    onShowStats: () -> Unit,
    onRelapse: () -> Unit,
    onRestart: () -> Unit,
    onDelete: () -> Unit
) {
    val habitEntity = habit.habit
    val isAbstinence = habitEntity.kind == HabitKind.ABSTINENCE
    val streakColor = if (isAbstinence) MaterialTheme.colorScheme.secondary
    else MaterialTheme.colorScheme.primary

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habitEntity.name,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isAbstinence) "Abstinence" else "Routine",
                        fontSize = 12.sp,
                        color = streakColor
                    )
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(streakColor.copy(alpha = 0.2f), CircleShape)
                        .padding(8.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = habit.currentStreakDays.toString(),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = streakColor
                        )
                        Text(
                            text = if (isAbstinence) "days clean" else "day streak",
                            fontSize = 10.sp,
                            color = streakColor.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                StatItem("Longest", habit.formattedLongestStreak)
                StatItem("Relapses", habitEntity.relapseCount.toString())
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAbstinence) {
                    if (habitEntity.state == HabitState.RELAPSED) {
                        Button(
                            onClick = onRestart,
                            colors = ButtonDefaults.buttonColors(containerColor = streakColor),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Restart Streak")
                        }
                    } else {
                        Button(
                            onClick = onRelapse,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Relapse")
                        }
                    }
                } else {
                    when {
                        habit.completedToday -> {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Completed today",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = streakColor
                                )
                                TextButton(onClick = { onUndo(habit.today) }) {
                                    Text("Undo")
                                }
                            }
                        }
                        habit.todayScheduled -> {
                            Button(
                                onClick = { onCheckIn(habit.today) },
                                colors = ButtonDefaults.buttonColors(containerColor = streakColor),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Check in today")
                            }
                        }
                        else -> {
                            Text(
                                text = "Not scheduled today",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isAbstinence) {
                    TextButton(onClick = onShowHistory) {
                        Text("History")
                    }
                    TextButton(onClick = onShowSchedule) {
                        Text("Schedule")
                    }
                }
                TextButton(onClick = onShowStats) {
                    Text("Stats")
                }
            }
        }
    }
}

@Composable
fun HabitHistoryDialog(
    habit: HabitWithStreak,
    onDismiss: () -> Unit,
    onCheckIn: (LocalDate) -> Unit,
    onUndo: (LocalDate) -> Unit,
    onFreeze: (LocalDate) -> Unit,
    onUnfreeze: (LocalDate) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${habit.habit.name} history") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Streak counts completed scheduled days. A freeze keeps the streak " +
                        "but does not add a day or count as completed.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                habit.recentDays.reversed().forEach { record ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dayLabel(record.date, habit.today),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = completionStatusLabel(record.status),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        when (record.status) {
                            CompletionDayStatus.COMPLETED -> {
                                TextButton(onClick = { onUndo(record.date) }) {
                                    Text("Undo")
                                }
                            }
                            CompletionDayStatus.MISSED,
                            CompletionDayStatus.DUE_TODAY -> {
                                Row {
                                    TextButton(onClick = { onCheckIn(record.date) }) {
                                        Text("Check in")
                                    }
                                    TextButton(onClick = { onFreeze(record.date) }) {
                                        Text("Freeze")
                                    }
                                }
                            }
                            CompletionDayStatus.FROZEN -> {
                                TextButton(onClick = { onUnfreeze(record.date) }) {
                                    Text("Unfreeze")
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

private fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> DateUtils.formatDayKey(date.toString())
}

private fun completionStatusLabel(status: CompletionDayStatus): String = when (status) {
    CompletionDayStatus.COMPLETED -> "Completed"
    CompletionDayStatus.FROZEN -> "Frozen"
    CompletionDayStatus.MISSED -> "Missed"
    CompletionDayStatus.DUE_TODAY -> "Due today"
    CompletionDayStatus.SCHEDULED -> "Scheduled"
    CompletionDayStatus.NOT_SCHEDULED -> "Not scheduled"
}

@Composable
fun ScheduleEditorDialog(
    habit: HabitWithStreak,
    onDismiss: () -> Unit,
    onSave: (ScheduleKind, Int, Set<DayOfWeek>) -> Unit
) {
    val initialRule = habit.currentSchedule?.rule
    var kind by remember(habit.habit.id) {
        mutableStateOf(initialRule?.kind ?: ScheduleKind.DAILY)
    }
    var intervalText by remember(habit.habit.id) {
        mutableStateOf((initialRule?.intervalDays ?: 1).toString())
    }
    var weekdays by remember(habit.habit.id) {
        mutableStateOf(
            initialRule?.weekdays?.takeIf { it.isNotEmpty() }
                ?: setOf(
                    DayOfWeek.MONDAY,
                    DayOfWeek.TUESDAY,
                    DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY
                )
        )
    }
    val intervalDays = intervalText.toIntOrNull()
    val valid = when (kind) {
        ScheduleKind.DAILY -> true
        ScheduleKind.WEEKDAYS -> weekdays.isNotEmpty()
        ScheduleKind.EVERY_N_DAYS -> intervalDays != null && intervalDays >= 1
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule for ${habit.habit.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HabitKindChip("Daily", kind == ScheduleKind.DAILY) {
                        kind = ScheduleKind.DAILY
                    }
                    HabitKindChip("Weekdays", kind == ScheduleKind.WEEKDAYS) {
                        kind = ScheduleKind.WEEKDAYS
                    }
                }
                HabitKindChip("Every N days", kind == ScheduleKind.EVERY_N_DAYS) {
                    kind = ScheduleKind.EVERY_N_DAYS
                }

                if (kind == ScheduleKind.WEEKDAYS) {
                    Text("Active weekdays", fontSize = 14.sp)
                    weekdayRow(
                        days = listOf(
                            DayOfWeek.MONDAY to "Mon",
                            DayOfWeek.TUESDAY to "Tue",
                            DayOfWeek.WEDNESDAY to "Wed",
                            DayOfWeek.THURSDAY to "Thu"
                        ),
                        selected = weekdays,
                        onToggle = { day ->
                            weekdays = if (day in weekdays) weekdays - day else weekdays + day
                        }
                    )
                    weekdayRow(
                        days = listOf(
                            DayOfWeek.FRIDAY to "Fri",
                            DayOfWeek.SATURDAY to "Sat",
                            DayOfWeek.SUNDAY to "Sun"
                        ),
                        selected = weekdays,
                        onToggle = { day ->
                            weekdays = if (day in weekdays) weekdays - day else weekdays + day
                        }
                    )
                }

                if (kind == ScheduleKind.EVERY_N_DAYS) {
                    TextField(
                        value = intervalText,
                        onValueChange = { value ->
                            intervalText = value.filter { it.isDigit() }.take(3)
                        },
                        label = { Text("Every how many days?") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "Changes start today. Past dates keep the old schedule.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(kind, intervalDays ?: 1, weekdays)
                },
                enabled = valid
            ) {
                Text("Save schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun weekdayRow(
    days: List<Pair<DayOfWeek, String>>,
    selected: Set<DayOfWeek>,
    onToggle: (DayOfWeek) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        days.forEach { (day, label) ->
            FilterChip(
                selected = day in selected,
                onClick = { onToggle(day) },
                label = { Text(label, fontSize = 12.sp) }
            )
        }
    }
}

@Composable
fun HabitStatsDialog(
    habit: HabitWithStreak,
    onDismiss: () -> Unit
) {
    val stats: HabitStatistics? = habit.statistics
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${habit.habit.name} statistics") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (stats == null) {
                    Text("No statistics yet.")
                } else {
                    val isRoutine = habit.habit.kind == HabitKind.ROUTINE
                    Text("Current streak: ${stats.currentStreakDays} days")
                    Text("Longest streak: ${stats.longestStreakDays} days")
                    if (isRoutine) {
                        Text("Completion rate: ${stats.completionRatePercent}%")
                        Text("Completed: ${stats.completedDays} of ${stats.scheduledDays} scheduled days")
                        Text("Missed: ${stats.missedDays}")
                        Text("Frozen: ${stats.frozenDays}")
                        Text(
                            "A freeze protects the streak but does not count as completed or raise the rate.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val next = stats.nextMilestoneDays
                    Text(
                        text = if (next != null) "Next milestone: $next days"
                        else "All milestones reached",
                        fontWeight = FontWeight.Bold
                    )
                    Text("Milestones", fontWeight = FontWeight.Medium)
                    stats.milestones.forEach { milestone ->
                        Text(
                            text = (if (milestone.achieved) "Reached: " else "Not yet: ") +
                                "${milestone.days} days"
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun StatItem(label: String, value: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Text(text = label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AddHabitDialog(
    onDismiss: () -> Unit,
    onSave: (String, HabitKind, Int?, Int?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(HabitKind.ABSTINENCE) }
    var alarmHour by remember { mutableStateOf<Int?>(null) }
    var alarmMinute by remember { mutableStateOf<Int?>(null) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Habit") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Habit name") },
                    placeholder = { Text("e.g. No sugar, Exercise daily") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    HabitKindChip("Abstinence", kind == HabitKind.ABSTINENCE) {
                        kind = HabitKind.ABSTINENCE
                    }
                    HabitKindChip("Routine", kind == HabitKind.ROUTINE) {
                        kind = HabitKind.ROUTINE
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Reminder: ", fontSize = 16.sp)
                    Button(
                        onClick = { showTimePicker = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (alarmHour != null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Text(
                            if (alarmHour != null) {
                                DateUtils.formatTime(alarmHour ?: 0, alarmMinute ?: 0)
                            } else {
                                "Set time"
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(name.trim(), kind, alarmHour, alarmMinute)
                        onDismiss()
                    }
                },
                enabled = name.isNotBlank()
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

    if (showTimePicker) {
        TimePickerDialog(
            initialHour = alarmHour ?: 8,
            initialMinute = alarmMinute ?: 0,
            onDismiss = { showTimePicker = false },
            onConfirm = { hour, minute ->
                alarmHour = hour
                alarmMinute = minute
                showTimePicker = false
            }
        )
    }
}

@Composable
fun HabitKindChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else null
    )
}
