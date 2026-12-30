package com.habitwork.app.streaks.ui

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.habitwork.app.R
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Restore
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
import com.habitwork.app.ui.components.AnimatedStreakNumber
import com.habitwork.app.ui.components.BounceOnTrigger
import com.habitwork.app.ui.components.ConfettiOverlay
import com.habitwork.app.ui.components.HabitIconCatalog
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.components.RingBurst
import com.habitwork.app.ui.components.pressBounce
import com.habitwork.app.ui.components.rememberAppHaptics
import com.habitwork.app.ui.motion.rememberReduceMotion
import com.habitwork.app.util.DateUtils
import java.time.DayOfWeek
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StreaksScreen(
    onBack: (() -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
    viewModel: StreaksViewModel = viewModel(factory = StreaksViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberAppHaptics()
    val reduceMotion = rememberReduceMotion()
    val milestone = state.milestoneCelebration
    LaunchedEffect(milestone) {
        if (milestone != null) {
            haptics.celebrate()
            kotlinx.coroutines.delay(1600)
            viewModel.dismissMilestoneCelebration()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshQuietHours()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var showAddDialog by remember { mutableStateOf(false) }
    var historyHabitId by remember { mutableStateOf<Long?>(null) }
    var scheduleHabitId by remember { mutableStateOf<Long?>(null) }
    var statsHabitId by remember { mutableStateOf<Long?>(null) }
    var relapseHabitId by remember { mutableStateOf<Long?>(null) }
    var remindersHabitId by remember { mutableStateOf<Long?>(null) }
    var detailHabitId by remember { mutableStateOf<Long?>(null) }
    var editHabitId by remember { mutableStateOf<Long?>(null) }
    var archiveHabitId by remember { mutableStateOf<Long?>(null) }
    var permanentDeleteHabitId by remember { mutableStateOf<Long?>(null) }
    var pendingReminderSave by remember { mutableStateOf<HabitReminder?>(null) }
    val historyHabit = state.habits.firstOrNull { it.habit.id == historyHabitId }
    val scheduleHabit = state.habits.firstOrNull { it.habit.id == scheduleHabitId }
    val statsHabit = state.habits.firstOrNull { it.habit.id == statsHabitId }
    val relapseHabit = state.habits.firstOrNull { it.habit.id == relapseHabitId }
    val remindersHabit = state.habits.firstOrNull { it.habit.id == remindersHabitId }
    val detailHabit = state.habits.firstOrNull { it.habit.id == detailHabitId }
    val editHabit = state.habits.firstOrNull { it.habit.id == editHabitId }
    val archiveHabit = state.habits.firstOrNull { it.habit.id == archiveHabitId }
    val permanentDeleteHabit = state.archivedHabits.firstOrNull { it.habit.id == permanentDeleteHabitId }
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
                            contentDescription = stringResource(R.string.streaks_back),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.streaks_streaks),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.streaks_small_steps_strong_streaks),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DuolingoButton(
                    text = stringResource(R.string.streaks_new_habit),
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
            } else if (state.habits.isEmpty() && state.archivedHabits.isEmpty()) {
                EmptyStreaksState(onAddHabit = { showAddDialog = true })
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (state.habits.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.streaks_today),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                val routines = state.habits.filter { it.habit.kind == HabitKind.ROUTINE }
                                val done = routines.count { it.completedToday }
                                Text(
                                    text = if (routines.isEmpty()) {
                                        pluralStringResource(
                                            R.plurals.streaks_habits_count,
                                            state.habits.size,
                                            state.habits.size,
                                        )
                                    } else {
                                        stringResource(
                                            R.string.streaks_routines_done,
                                            done,
                                            routines.size,
                                        )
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
                                modifier = if (reduceMotion) Modifier else Modifier.animateItemPlacement(),
                            )
                        }
                    } else {
                        item {
                            Text(
                                text = stringResource(R.string.streaks_no_active_habits_add_a_new_one_or_restore_an),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                            )
                        }
                    }
                    if (state.archivedHabits.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, end = 4.dp, top = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.streaks_archived),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.streaks_archived_hidden,
                                        state.archivedHabits.size,
                                        state.archivedHabits.size,
                                    ),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(state.archivedHabits, key = { "archived-${it.habit.id}" }) { archived ->
                            ArchivedHabitRow(
                                habit = archived,
                                onRestore = { viewModel.restoreHabit(archived.habit.id) },
                                onDeleteForever = { permanentDeleteHabitId = archived.habit.id },
                                modifier = if (reduceMotion) Modifier else Modifier.animateItemPlacement(),
                            )
                        }
                    }
                }
            }
        }
        ConfettiOverlay(
            trigger = milestone?.let { "${it.habitId}-${it.days}" },
            colors = listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.secondary,
                MaterialTheme.colorScheme.tertiary,
                MaterialTheme.colorScheme.inversePrimary,
            ),
            modifier = Modifier.fillMaxSize(),
        )
        milestone?.let { celebration ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = stringResource(
                        R.string.streaks_milestone_celebration,
                        celebration.habitName,
                        celebration.days,
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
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
            onOpenSettings = onOpenSettings,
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
            onArchive = { archiveHabitId = detailHabit.habit.id; detailHabitId = null },
        )
    }

    if (archiveHabit != null) {
        ArchiveHabitConfirmDialog(
            habitName = archiveHabit.habit.name,
            onConfirm = {
                viewModel.archiveHabit(archiveHabit.habit.id)
                archiveHabitId = null
            },
            onDismiss = { archiveHabitId = null },
        )
    }

    if (permanentDeleteHabit != null) {
        DeleteHabitConfirmDialog(
            habitName = permanentDeleteHabit.habit.name,
            onConfirm = {
                viewModel.deleteHabit(permanentDeleteHabit.habit.id)
                permanentDeleteHabitId = null
            },
            onDismiss = { permanentDeleteHabitId = null },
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
            title = { Text(stringResource(R.string.streaks_record_a_relapse)) },
            text = {
                Text(stringResource(R.string.streaks_relapse_message))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.relapseHabit(relapseHabit.habit)
                        relapseHabitId = null
                    }
                ) {
                    Text(stringResource(R.string.streaks_record_relapse))
                }
            },
            dismissButton = {
                TextButton(onClick = { relapseHabitId = null }) { Text(stringResource(R.string.streaks_cancel)) }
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
            title = { Text(stringResource(R.string.streaks_allow_alarm_notifications)) },
            text = {
                Text(stringResource(R.string.streaks_notification_message))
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
                    Text(stringResource(R.string.streaks_allow))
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
                    Text(stringResource(R.string.streaks_not_now))
                }
            }
        )
    }
}

@Composable
fun ArchiveHabitConfirmDialog(
    habitName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.streaks_archive_habit)) },
        text = {
            Text(stringResource(R.string.streaks_archive_habit_message, habitName))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.streaks_archive))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_cancel)) }
        },
    )
}

@Composable
fun DeleteHabitConfirmDialog(
    habitName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.streaks_delete_permanently)) },
        text = {
            Text(stringResource(R.string.streaks_delete_habit_message, habitName))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.streaks_delete_forever), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_cancel)) }
        },
    )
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
                    contentDescription = stringResource(R.string.streaks_streak),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(46.dp)
                )
            }
            Text(
                text = stringResource(R.string.streaks_start_your_first_streak),
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.streaks_track_a_habit_check_in_each_day_and_watch_yo),
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            DuolingoButton(
                text = stringResource(R.string.streaks_add_habit),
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
    modifier: Modifier = Modifier,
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
        modifier = modifier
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
                            text = if (isAbstinence) {
                                stringResource(R.string.streaks_abstinence)
                            } else {
                                stringResource(R.string.streaks_routine)
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = streakColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (habit.completedToday && !isAbstinence) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = stringResource(R.string.streaks_done),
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
                AnimatedStreakNumber(
                    value = habit.currentStreakDays,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = streakColor,
                )
                Text(
                    text = if (isAbstinence) {
                        stringResource(R.string.streaks_clean)
                    } else {
                        stringResource(R.string.streaks_streak)
                    },
                    fontSize = 9.sp,
                    color = streakColor.copy(alpha = 0.85f),
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = stringResource(R.string.streaks_open),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ArchivedHabitRow(
    habit: HabitWithStreak,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val habitEntity = habit.habit
    val isAbstinence = habitEntity.kind == HabitKind.ABSTINENCE
    val accent = if (isAbstinence) MaterialTheme.colorScheme.secondary
    else MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = HabitIconCatalog.iconFor(habitEntity.iconName, isAbstinence),
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.7f),
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habitEntity.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.streaks_archived_history_kept),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = onRestore,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(stringResource(R.string.streaks_restore), modifier = Modifier.padding(start = 6.dp))
                }
                TextButton(
                    onClick = onDeleteForever,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        stringResource(R.string.streaks_delete),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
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
    onArchive: () -> Unit,
) {
    val habitEntity = habit.habit
    val isAbstinence = habitEntity.kind == HabitKind.ABSTINENCE
    val streakColor = if (isAbstinence) MaterialTheme.colorScheme.secondary
    else MaterialTheme.colorScheme.primary
    val icon = HabitIconCatalog.iconFor(habitEntity.iconName, isAbstinence)
    val haptics = rememberAppHaptics()
    var burstTrigger by remember(habitEntity.id) { mutableIntStateOf(0) }
    var wasCompleted by remember(habitEntity.id) { mutableStateOf(habit.completedToday) }
    LaunchedEffect(habit.completedToday) {
        if (habit.completedToday && !wasCompleted) burstTrigger += 1
        wasCompleted = habit.completedToday
    }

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
                        text = if (isAbstinence) {
                            stringResource(R.string.streaks_abstinence_habit)
                        } else {
                            stringResource(R.string.streaks_routine_habit)
                        },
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
                    HabitMiniStat(
                        label = stringResource(R.string.streaks_current),
                        value = "",
                        modifier = Modifier.weight(1f),
                        animatedDays = habit.currentStreakDays,
                        suffix = stringResource(R.string.streaks_days_suffix),
                    )
                    HabitMiniStat(
                        label = stringResource(R.string.streaks_longest),
                        value = habit.formattedLongestStreak,
                        modifier = Modifier.weight(1f),
                    )
                    HabitMiniStat(
                        label = stringResource(R.string.streaks_relapses),
                        value = habitEntity.relapseCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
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
                                    Box(
                                        modifier = Modifier.size(30.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        RingBurst(
                                            trigger = burstTrigger,
                                            color = streakColor,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        BounceOnTrigger(trigger = burstTrigger) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = streakColor,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.streaks_completed_today),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = streakColor,
                                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                                    )
                                    TextButton(onClick = { onUndo(habit.today) }) { Text(stringResource(R.string.home_undo)) }
                                }
                            }
                        }
                        habit.todayScheduled -> {
                            DuolingoButton(
                                text = stringResource(R.string.streaks_check_in_today),
                                onClick = {
                                    haptics.confirm()
                                    onCheckIn(habit.today)
                                },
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
                                    text = stringResource(R.string.streaks_rest_day_not_scheduled_today),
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
                            text = stringResource(R.string.streaks_restart_streak),
                            onClick = onRestart,
                            containerColor = streakColor,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        DuolingoButton(
                            text = stringResource(R.string.streaks_log_relapse),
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
                                Text(stringResource(R.string.streaks_reminders), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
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
                        HabitActionLink(
                            stringResource(R.string.streaks_history),
                            Icons.Default.History,
                            onShowHistory,
                            Modifier.weight(1f),
                        )
                        HabitActionLink(
                            stringResource(R.string.streaks_schedule),
                            Icons.Default.DateRange,
                            onShowSchedule,
                            Modifier.weight(1f),
                        )
                    }
                    HabitActionLink(
                        stringResource(R.string.streaks_reminders),
                        Icons.Default.Notifications,
                        onShowReminders,
                        Modifier.weight(1f),
                    )
                    HabitActionLink(
                        stringResource(R.string.streaks_stats),
                        Icons.Default.BarChart,
                        onShowStats,
                        Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DuolingoButton(
                        text = stringResource(R.string.streaks_edit),
                        onClick = onEdit,
                        leadingIcon = Icons.Default.Edit,
                        containerColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    DuolingoButton(
                        text = stringResource(R.string.streaks_archive),
                        onClick = onArchive,
                        leadingIcon = Icons.Default.Archive,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        lipColor = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_close)) }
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
        title = { Text(stringResource(R.string.streaks_edit_habit)) },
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
                    label = { Text(stringResource(R.string.streaks_habit_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.streaks_choose_an_icon), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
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
            ) { Text(stringResource(R.string.streaks_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_cancel)) }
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
private fun HabitMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    animatedDays: Long? = null,
    suffix: String = "",
) {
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
            if (animatedDays != null) {
                AnimatedStreakNumber(
                    value = animatedDays,
                    suffix = suffix,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                Text(
                    text = value,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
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

@Composable
private fun dayCountLabel(days: Int): String =
    pluralStringResource(R.plurals.streaks_days_count, days, days)

@Composable
private fun reminderSummary(reminders: List<HabitReminder>): String {
    if (reminders.isEmpty()) return ""
    val sorted = reminders.sortedWith(compareBy({ it.hour }, { it.minute }))
    val enabled = sorted.filter { it.enabled }
    val offCount = reminders.size - enabled.size
    if (enabled.isEmpty()) {
        val times = sorted.joinToString(", ") {
            DateUtils.formatTime(it.hour, it.minute)
        }
        return stringResource(R.string.streaks_all_off_times, times)
    }
    val times = enabled.joinToString(", ") {
        DateUtils.formatTime(it.hour, it.minute)
    }
    val countLabel = pluralStringResource(R.plurals.streaks_reminders_count, enabled.size, enabled.size)
    val offLabel = if (offCount > 0) stringResource(R.string.streaks_off_count, offCount) else ""
    return stringResource(R.string.streaks_reminder_summary, countLabel, times, offLabel)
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
    val haptics = rememberAppHaptics()
    val streakColor = if (habit.habit.kind == HabitKind.ABSTINENCE) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }
    var burstDate by remember { mutableStateOf<LocalDate?>(null) }
    var burstTrigger by remember { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.streaks_history_title, habit.habit.name)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.streaks_history_rule_note),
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(28.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (burstDate == record.date) {
                                            RingBurst(
                                                trigger = burstTrigger,
                                                color = streakColor,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        BounceOnTrigger(trigger = if (burstDate == record.date) burstTrigger else 0) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = streakColor,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    TextButton(onClick = { onUndo(record.date) }) {
                                        Text(stringResource(R.string.home_undo))
                                    }
                                }
                            }
                            CompletionDayStatus.MISSED,
                            CompletionDayStatus.DUE_TODAY -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (burstDate == record.date) {
                                        Box(modifier = Modifier.size(28.dp)) {
                                            RingBurst(
                                                trigger = burstTrigger,
                                                color = streakColor,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                    TextButton(onClick = {
                                        haptics.confirm()
                                        burstDate = record.date
                                        burstTrigger += 1
                                        onCheckIn(record.date)
                                    }) {
                                        Text(stringResource(R.string.streaks_check_in))
                                    }
                                    TextButton(onClick = { onFreeze(record.date) }) {
                                        Text(stringResource(R.string.streaks_freeze))
                                    }
                                }
                            }
                            CompletionDayStatus.FROZEN -> {
                                TextButton(onClick = { onUnfreeze(record.date) }) {
                                    Text(stringResource(R.string.streaks_unfreeze))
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
                Text(stringResource(R.string.streaks_close))
            }
        }
    )
}

@Composable
private fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.streaks_today)
    today.minusDays(1) -> stringResource(R.string.streaks_yesterday)
    else -> DateUtils.formatDayKey(date.toString())
}

@Composable
private fun completionStatusLabel(status: CompletionDayStatus): String = when (status) {
    CompletionDayStatus.COMPLETED -> stringResource(R.string.streaks_completed)
    CompletionDayStatus.FROZEN -> stringResource(R.string.streaks_frozen)
    CompletionDayStatus.MISSED -> stringResource(R.string.streaks_missed)
    CompletionDayStatus.DUE_TODAY -> stringResource(R.string.streaks_due_today)
    CompletionDayStatus.SCHEDULED -> stringResource(R.string.streaks_scheduled)
    CompletionDayStatus.NOT_SCHEDULED -> stringResource(R.string.streaks_not_scheduled)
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
        title = { Text(stringResource(R.string.streaks_schedule_for, habit.habit.name)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HabitKindChip(stringResource(R.string.streaks_daily), kind == ScheduleKind.DAILY) {
                        kind = ScheduleKind.DAILY
                    }
                    HabitKindChip(stringResource(R.string.streaks_weekdays), kind == ScheduleKind.WEEKDAYS) {
                        kind = ScheduleKind.WEEKDAYS
                    }
                }
                HabitKindChip(stringResource(R.string.streaks_every_n_days), kind == ScheduleKind.EVERY_N_DAYS) {
                    kind = ScheduleKind.EVERY_N_DAYS
                }

                if (kind == ScheduleKind.WEEKDAYS) {
                    Text(stringResource(R.string.streaks_active_weekdays), fontSize = 14.sp)
                    weekdayRow(
                        days = listOf(
                            DayOfWeek.MONDAY to stringResource(R.string.streaks_mon),
                            DayOfWeek.TUESDAY to stringResource(R.string.streaks_tue),
                            DayOfWeek.WEDNESDAY to stringResource(R.string.streaks_wed),
                            DayOfWeek.THURSDAY to stringResource(R.string.streaks_thu)
                        ),
                        selected = weekdays,
                        onToggle = { day ->
                            weekdays = if (day in weekdays) weekdays - day else weekdays + day
                        }
                    )
                    weekdayRow(
                        days = listOf(
                            DayOfWeek.FRIDAY to stringResource(R.string.streaks_fri),
                            DayOfWeek.SATURDAY to stringResource(R.string.streaks_sat),
                            DayOfWeek.SUNDAY to stringResource(R.string.streaks_sun)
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
                        label = { Text(stringResource(R.string.streaks_every_how_many_days)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = stringResource(R.string.streaks_changes_start_today_past_dates_keep_the_old),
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
                Text(stringResource(R.string.streaks_save_schedule))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.streaks_cancel))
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
        title = { Text(stringResource(R.string.streaks_statistics_title, habit.habit.name)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (stats == null) {
                    Text(stringResource(R.string.streaks_no_statistics_yet))
                } else {
                    val isRoutine = habit.habit.kind == HabitKind.ROUTINE
                    Text(stringResource(R.string.streaks_current_streak_stat, dayCountLabel(stats.currentStreakDays)))
                    Text(stringResource(R.string.streaks_longest_streak_stat, dayCountLabel(stats.longestStreakDays)))
                    if (isRoutine) {
                        Text(stringResource(R.string.streaks_completion_rate_stat, stats.completionRatePercent))
                        Text(
                            stringResource(
                                R.string.streaks_completed_stat,
                                stats.completedDays,
                                stats.scheduledDays,
                            )
                        )
                        Text(stringResource(R.string.streaks_missed_stat, stats.missedDays))
                        Text(stringResource(R.string.streaks_frozen_stat, stats.frozenDays))
                        Text(
                            stringResource(R.string.streaks_a_freeze_protects_the_streak_but_does_not_co),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val next = stats.nextMilestoneDays
                    Text(
                        text = if (next != null) {
                            stringResource(R.string.streaks_next_milestone, dayCountLabel(next))
                        } else {
                            stringResource(R.string.streaks_all_milestones_reached)
                        },
                        fontWeight = FontWeight.Bold
                    )
                    Text(stringResource(R.string.streaks_milestones), fontWeight = FontWeight.Medium)
                    stats.milestones.forEach { milestone ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (milestone.achieved) Icons.Default.CheckCircle
                                else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (milestone.achieved) {
                                    stringResource(R.string.streaks_reached)
                                } else {
                                    stringResource(R.string.streaks_not_yet)
                                },
                                tint = if (milestone.achieved) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (milestone.achieved) {
                                    dayCountLabel(milestone.days)
                                } else {
                                    stringResource(R.string.streaks_not_yet_days, dayCountLabel(milestone.days))
                                },
                                color = if (milestone.achieved) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.streaks_close))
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
        title = { Text(stringResource(R.string.streaks_add_habit_2)) },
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
                    label = { Text(stringResource(R.string.streaks_habit_name)) },
                    placeholder = { Text(stringResource(R.string.streaks_e_g_no_sugar_exercise_daily)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    HabitKindChip(stringResource(R.string.streaks_abstinence), kind == HabitKind.ABSTINENCE) {
                        kind = HabitKind.ABSTINENCE
                    }
                    HabitKindChip(stringResource(R.string.streaks_routine), kind == HabitKind.ROUTINE) {
                        kind = HabitKind.ROUTINE
                    }
                }

                Text(stringResource(R.string.streaks_choose_an_icon), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                IconPickerGrid(selected = iconName, onSelect = { iconName = it })

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.streaks_reminder), fontSize = 16.sp)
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
                                stringResource(R.string.streaks_set_time)
                            }
                        )
                    }
                }
                Text(
                    text = if (alarmHour != null) {
                        stringResource(R.string.streaks_daily_alarm_hint)
                    } else {
                        stringResource(R.string.streaks_optional_reminder_hint)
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
                Text(stringResource(R.string.streaks_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.streaks_cancel))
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
