package com.habitwork.app.streaks.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.habitwork.app.domain.reminder.HabitReminder
import com.habitwork.app.ui.TimePickerDialog
import com.habitwork.app.ui.components.HabitIconCatalog
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.components.pressBounce
import com.habitwork.app.util.DateUtils
import java.time.DayOfWeek
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreaksScreen(
    onBack: (() -> Unit)? = null,
    viewModel: StreaksViewModel = viewModel(factory = StreaksViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var historyHabitId by remember { mutableStateOf<Long?>(null) }
    var scheduleHabitId by remember { mutableStateOf<Long?>(null) }
    var statsHabitId by remember { mutableStateOf<Long?>(null) }
    var relapseHabitId by remember { mutableStateOf<Long?>(null) }
    var remindersHabitId by remember { mutableStateOf<Long?>(null) }
    var detailHabitId by remember { mutableStateOf<Long?>(null) }
    var editHabitId by remember { mutableStateOf<Long?>(null) }
    var pendingReminderSave by remember { mutableStateOf<HabitReminder?>(null) }
    val historyHabit = state.habits.firstOrNull { it.habit.id == historyHabitId }
    val scheduleHabit = state.habits.firstOrNull { it.habit.id == scheduleHabitId }
    val statsHabit = state.habits.firstOrNull { it.habit.id == statsHabitId }
    val relapseHabit = state.habits.firstOrNull { it.habit.id == relapseHabitId }
    val remindersHabit = state.habits.firstOrNull { it.habit.id == remindersHabitId }
    val detailHabit = state.habits.firstOrNull { it.habit.id == detailHabitId }
    val editHabit = state.habits.firstOrNull { it.habit.id == editHabitId }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = if (onBack != null) 8.dp else 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Streaks",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Small steps. Strong streaks.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DuolingoButton(
                    text = "New habit",
                    onClick = { showAddDialog = true },
                    leadingIcon = Icons.Default.Add,
                    containerColor = MaterialTheme.colorScheme.primary,
                    horizontalPadding = 12.dp,
                    verticalPadding = 8.dp,
                )
            }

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
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Today",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val routines = state.habits.filter { it.habit.kind == HabitKind.ROUTINE }
                            val done = routines.count { it.completedToday }
                            Text(
                                text = if (routines.isEmpty()) {
                                    "${state.habits.size} habits"
                                } else {
                                    "$done of ${routines.size} routines done"
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(state.habits, key = { it.habit.id }) { habitWithStreak ->
                        HabitRow(
                            habit = habitWithStreak,
                            onClick = { detailHabitId = habitWithStreak.habit.id },
                        )
                    }
                }
            }
        }

    }

    if (showAddDialog) {
        AddHabitDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, kind, hour, minute, iconName ->
                viewModel.addHabit(name, kind, hour, minute, iconName)
                val hasAlarm = hour != null && minute != null
                val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        "android.permission.POST_NOTIFICATIONS"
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

    if (remindersHabit != null) {
        RemindersDialog(
            habit = remindersHabit,
            quietHours = state.quietHours,
            onDismiss = { remindersHabitId = null },
            onSaveReminder = { reminder ->
                val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        "android.permission.POST_NOTIFICATIONS"
                    ) != PackageManager.PERMISSION_GRANTED &&
                    !context.getSharedPreferences(NOTIFICATION_PREFS, Context.MODE_PRIVATE)
                        .getBoolean(NOTIFICATION_ASKED_KEY, false)
                if (needsPermission) {
                    pendingReminderSave = reminder
                    showNotificationExplanation = true
                } else {
                    viewModel.saveReminder(reminder)
                }
            },
            onDeleteReminder = { id -> viewModel.deleteReminder(id) },
            onToggleReminder = { id, enabled -> viewModel.toggleReminder(id, enabled) },
            onSaveQuietHours = { settings -> viewModel.saveQuietHours(settings) }
        )
    }

    if (detailHabit != null) {
        HabitDetailDialog(
            habit = detailHabit,
            onDismiss = { detailHabitId = null },
            onCheckIn = { date -> viewModel.completeHabitDay(detailHabit.habit.id, date) },
            onUndo = { date -> viewModel.undoHabitCompletion(detailHabit.habit.id, date) },
            onRelapse = { relapseHabitId = detailHabit.habit.id },
            onRestart = { viewModel.restartStreak(detailHabit.habit) },
            onShowHistory = { historyHabitId = detailHabit.habit.id; detailHabitId = null },
            onShowSchedule = { scheduleHabitId = detailHabit.habit.id; detailHabitId = null },
            onShowStats = { statsHabitId = detailHabit.habit.id; detailHabitId = null },
            onShowReminders = { remindersHabitId = detailHabit.habit.id; detailHabitId = null },
            onEdit = { editHabitId = detailHabit.habit.id; detailHabitId = null },
            onDelete = { viewModel.deleteHabit(detailHabit.habit.id); detailHabitId = null },
        )
    }

    if (editHabit != null) {
        EditHabitDialog(
            habit = editHabit,
            onDismiss = { editHabitId = null },
            onSave = { name, iconName ->
                viewModel.updateHabit(editHabit.habit.copy(name = name, iconName = iconName))
                editHabitId = null
            },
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
                pendingReminderSave?.let { viewModel.saveReminder(it) }
                pendingReminderSave = null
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
                        pendingReminderSave?.let { viewModel.saveReminder(it) }
                        pendingReminderSave = null
                        showNotificationExplanation = false
                        notificationPermissionLauncher.launch("android.permission.POST_NOTIFICATIONS")
                    }
                ) {
                    Text("Allow")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        markNotificationAsked()
                        pendingReminderSave?.let { viewModel.saveReminder(it) }
                        pendingReminderSave = null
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
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.LocalFireDepartment,
                    contentDescription = "Streak",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(46.dp)
                )
            }
            Text(
                text = "Start your first streak",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Track a habit, check in each day, and watch your consistency grow.",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            DuolingoButton(
                text = "Add habit",
                onClick = onAddHabit,
                leadingIcon = Icons.Default.Add,
                containerColor = MaterialTheme.colorScheme.primary,
                horizontalPadding = 24.dp,
                verticalPadding = 14.dp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
fun HabitRow(
    habit: HabitWithStreak,
    onClick: () -> Unit,
) {
    val habitEntity = habit.habit
    val isAbstinence = habitEntity.kind == HabitKind.ABSTINENCE
    val streakColor = if (isAbstinence) MaterialTheme.colorScheme.secondary
    else MaterialTheme.colorScheme.primary
    val icon = HabitIconCatalog.iconFor(habitEntity.iconName, isAbstinence)
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(streakColor.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = streakColor,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = habitEntity.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = streakColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = if (isAbstinence) "Abstinence" else "Routine",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = streakColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (habit.completedToday && !isAbstinence) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Done",
                            tint = streakColor,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Text(
                    text = habit.currentStreakDays.toString(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = streakColor,
                )
                Text(
                    text = if (isAbstinence) "clean" else "streak",
                    fontSize = 9.sp,
                    color = streakColor.copy(alpha = 0.85f),
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun HabitDetailDialog(
    habit: HabitWithStreak,
    onDismiss: () -> Unit,
    onCheckIn: (LocalDate) -> Unit,
    onUndo: (LocalDate) -> Unit,
    onRelapse: () -> Unit,
    onRestart: () -> Unit,
    onShowHistory: () -> Unit,
    onShowSchedule: () -> Unit,
    onShowStats: () -> Unit,
    onShowReminders: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val habitEntity = habit.habit
    val isAbstinence = habitEntity.kind == HabitKind.ABSTINENCE
    val streakColor = if (isAbstinence) MaterialTheme.colorScheme.secondary
    else MaterialTheme.colorScheme.primary
    val icon = HabitIconCatalog.iconFor(habitEntity.iconName, isAbstinence)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(streakColor.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = streakColor, modifier = Modifier.size(22.dp))
                }
                Column {
                    Text(text = habitEntity.name, fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = if (isAbstinence) "Abstinence habit" else "Routine habit",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HabitMiniStat("Current", habit.currentStreakDays.toString() + if (isAbstinence) "d" else "d", Modifier.weight(1f))
                    HabitMiniStat("Longest", habit.formattedLongestStreak, Modifier.weight(1f))
                    HabitMiniStat("Relapses", habitEntity.relapseCount.toString(), Modifier.weight(1f))
                }
                if (!isAbstinence) {
                    when {
                        habit.completedToday -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = streakColor.copy(alpha = 0.10f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = streakColor, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = "Completed today",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = streakColor,
                                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                                    )
                                    TextButton(onClick = { onUndo(habit.today) }) { Text("Undo") }
                                }
                            }
                        }
                        habit.todayScheduled -> {
                            DuolingoButton(
                                text = "Check in today",
                                onClick = { onCheckIn(habit.today) },
                                containerColor = streakColor,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        else -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Rest day · not scheduled today",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                } else {
                    if (habitEntity.state == HabitState.RELAPSED) {
                        DuolingoButton(
                            text = "Restart streak",
                            onClick = onRestart,
                            containerColor = streakColor,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        DuolingoButton(
                            text = "Log relapse",
                            onClick = onRelapse,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            lipColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (habit.reminders.isNotEmpty()) {
                    Surface(
                        onClick = onShowReminders,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reminders", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                Text(reminderSummary(habit.reminders), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isAbstinence) {
                        HabitActionLink("History", Icons.Default.History, onShowHistory, Modifier.weight(1f))
                        HabitActionLink("Schedule", Icons.Default.DateRange, onShowSchedule, Modifier.weight(1f))
                    }
                    HabitActionLink("Reminders", Icons.Default.Notifications, onShowReminders, Modifier.weight(1f))
                    HabitActionLink("Stats", Icons.Default.BarChart, onShowStats, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DuolingoButton(
                        text = "Edit",
                        onClick = onEdit,
                        leadingIcon = Icons.Default.Edit,
                        containerColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    DuolingoButton(
                        text = "Delete",
                        onClick = onDelete,
                        leadingIcon = Icons.Default.Delete,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        lipColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun EditHabitDialog(
    habit: HabitWithStreak,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember(habit.habit.id) { mutableStateOf(habit.habit.name) }
    var selectedIcon by remember(habit.habit.id) { mutableStateOf(habit.habit.iconName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit habit") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Habit name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Choose an icon", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                IconPickerGrid(
                    selected = selectedIcon,
                    onSelect = { selectedIcon = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(name.trim(), selectedIcon)
                    }
                },
                enabled = name.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPickerGrid(selected: String, onSelect: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HabitIconCatalog.options.forEach { option ->
            val isSelected = option.name == selected
            Surface(
                onClick = { onSelect(option.name) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Icon(
                    imageVector = option.icon,
                    contentDescription = option.name,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp).size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun HabitMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun HabitActionLink(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

private fun dayCountLabel(days: Int): String =
    if (days == 1) "1 day" else "$days days"

private fun reminderSummary(reminders: List<HabitReminder>): String {
    if (reminders.isEmpty()) return ""
    val sorted = reminders.sortedWith(compareBy({ it.hour }, { it.minute }))
    val enabled = sorted.filter { it.enabled }
    val offCount = reminders.size - enabled.size
    if (enabled.isEmpty()) {
        val times = sorted.joinToString(", ") {
            DateUtils.formatTime(it.hour, it.minute)
        }
        return "All off · $times"
    }
    val times = enabled.joinToString(", ") {
        DateUtils.formatTime(it.hour, it.minute)
    }
    val countLabel = if (enabled.size == 1) "1 reminder" else "${enabled.size} reminders"
    val offLabel = if (offCount > 0) " · $offCount off" else ""
    return "$countLabel · $times$offLabel"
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
                    Text("Current streak: ${dayCountLabel(stats.currentStreakDays)}")
                    Text("Longest streak: ${dayCountLabel(stats.longestStreakDays)}")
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
                        text = if (next != null) "Next milestone: ${dayCountLabel(next)}"
                        else "All milestones reached",
                        fontWeight = FontWeight.Bold
                    )
                    Text("Milestones", fontWeight = FontWeight.Medium)
                    stats.milestones.forEach { milestone ->
                        Text(
                            text = (if (milestone.achieved) "Reached: " else "Not yet: ") +
                                dayCountLabel(milestone.days)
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
    onSave: (String, HabitKind, Int?, Int?, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(HabitKind.ABSTINENCE) }
    var alarmHour by remember { mutableStateOf<Int?>(null) }
    var alarmMinute by remember { mutableStateOf<Int?>(null) }
    var iconName by remember { mutableStateOf("") }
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

                Text("Choose an icon", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                IconPickerGrid(selected = iconName, onSelect = { iconName = it })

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
                Text(
                    text = if (alarmHour != null) {
                        "A daily urgent alarm will be created. You can add more reminders or change days later."
                    } else {
                        "Optional. You can add reminders later."
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(name.trim(), kind, alarmHour, alarmMinute, iconName)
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
