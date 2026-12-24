package com.habitwork.app.focus.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.domain.focus.FocusPhase
import com.habitwork.app.domain.focus.FocusPreset
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionKind
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.focus.FocusStatistics
import com.habitwork.app.domain.focus.FocusTimerEngine
import com.habitwork.app.ui.components.DuolingoButton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(
    viewModel: FocusViewModel = viewModel(factory = FocusViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showCancelConfirm by remember { mutableStateOf(false) }
    var showNotificationExplanation by remember { mutableStateOf(false) }
    var startAfterPermission by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var savePresetName by remember { mutableStateOf("") }
    var exactAlarmsAllowed by remember { mutableStateOf(canScheduleExactAlarmsFocus(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForeground()
                Lifecycle.Event.ON_RESUME -> exactAlarmsAllowed = canScheduleExactAlarmsFocus(context)
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { viewModel.onAppForeground() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        if (startAfterPermission) {
            startAfterPermission = false
            viewModel.startSession()
        }
    }

    fun markNotificationAsked() {
        context.getSharedPreferences(FOCUS_NOTIFICATION_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(FOCUS_NOTIFICATION_ASKED_KEY, true)
            .apply()
    }

    fun requestStart() {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                "android.permission.POST_NOTIFICATIONS",
            ) != PackageManager.PERMISSION_GRANTED &&
            !context.getSharedPreferences(FOCUS_NOTIFICATION_PREFS, Context.MODE_PRIVATE)
                .getBoolean(FOCUS_NOTIFICATION_ASKED_KEY, false)
        if (needsPermission) {
            showNotificationExplanation = true
        } else {
            viewModel.startSession()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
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
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Focus",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Use your time on purpose.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (state.error != null) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = state.error ?: "",
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = viewModel::clearError) {
                                        Text("Close")
                                    }
                                }
                            }
                        }
                    }

                    if (!exactAlarmsAllowed) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Exact alarms are off. Focus phase alerts can ring late.",
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        fontSize = 13.sp,
                                    )
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        TextButton(
                                            onClick = {
                                                val intent = Intent(
                                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                    Uri.parse("package:${context.packageName}"),
                                                )
                                                runCatching { context.startActivity(intent) }
                                            },
                                        ) {
                                            Text("Open alarm settings")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.promptSessionId != null) {
                        item {
                            CompletionPromptCard(
                                state = state,
                                onMarkTaskDone = { sessionId, taskId ->
                                    viewModel.markLinkedTaskDone(sessionId, taskId)
                                },
                                onCheckInHabit = { sessionId, habitId ->
                                    viewModel.checkInLinkedHabit(sessionId, habitId)
                                },
                                onDismissPrompt = { sessionId -> viewModel.resolvePrompt(sessionId) },
                            )
                        }
                    }

                    state.activeSession?.let { active ->
                        item {
                            ActiveSessionCard(
                                session = active,
                                state = state,
                                onPause = viewModel::pauseSession,
                                onResume = viewModel::resumeSession,
                                onSkip = viewModel::skipSession,
                                onComplete = viewModel::completeSession,
                                onCancel = { showCancelConfirm = true },
                            )
                        }
                    }

                    if (state.activeSession == null) {
                        item {
                            NewSessionCard(
                                state = state,
                                onSelectPreset = viewModel::selectPreset,
                                onFocusText = viewModel::setFocusText,
                                onBreakText = viewModel::setBreakText,
                                onRoundsText = viewModel::setRoundsText,
                                onSelectTask = viewModel::setSelectedTask,
                                onSelectHabit = viewModel::setSelectedHabit,
                                onSavePreset = { showSavePresetDialog = true },
                                onDeletePreset = viewModel::deletePreset,
                                onStart = { requestStart() },
                            )
                        }
                    }

                    item { StatisticsCard(state.statistics) }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "History",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }

                    if (state.historySessions.isEmpty()) {
                        item {
                            Text(
                                text = "No focus sessions yet.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(state.historySessions, key = { it.id }) { session ->
                            HistoryCard(session)
                        }
                    }
                }
            }
        }
    }

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("Cancel focus session?") },
            text = { Text("The session will be saved as cancelled. Focus time so far stays in history.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelConfirm = false
                        viewModel.cancelSession()
                    }
                ) {
                    Text("Cancel session")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) { Text("Keep going") }
            },
        )
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save preset") },
            text = {
                OutlinedTextField(
                    value = savePresetName,
                    onValueChange = { savePresetName = it },
                    label = { Text("Preset name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.savePreset(savePresetName)
                        savePresetName = ""
                        showSavePresetDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showNotificationExplanation) {
        AlertDialog(
            onDismissRequest = {
                markNotificationAsked()
                showNotificationExplanation = false
                viewModel.startSession()
            },
            title = { Text("Allow focus notifications?") },
            text = {
                Text(
                    "HabitWork shows the active timer and the completion alert in a notification. " +
                        "Timers still work without this permission."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        markNotificationAsked()
                        showNotificationExplanation = false
                        startAfterPermission = true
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
                        showNotificationExplanation = false
                        viewModel.startSession()
                    }
                ) {
                    Text("Not now")
                }
            },
        )
    }
}

private const val FOCUS_NOTIFICATION_PREFS = "habitwork_settings"
private const val FOCUS_NOTIFICATION_ASKED_KEY = "notification_permission_asked"

@Composable
private fun ActiveSessionCard(
    session: FocusSession,
    state: FocusUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
) {
    val remaining = FocusTimerEngine.remainingMillis(session, state.nowElapsedMillis, state.nowBootCount)
    val focusElapsed = FocusTimerEngine.totalFocusElapsedMillis(
        session,
        state.nowElapsedMillis,
        state.nowBootCount,
    )
    val timeText = if (remaining != null) {
        formatClock(remaining, roundUp = true)
    } else {
        formatClock(focusElapsed, roundUp = false)
    }
    val phase = phaseLabel(session)
    val roundText = if (session.rounds > 1) "Round ${session.currentRound} of ${session.rounds}" else ""
    val running = session.status == FocusSessionStatus.RUNNING
    val linkedTask = state.tasks.firstOrNull { it.id == session.linkedTaskId }
    val linkedHabit = state.habits.firstOrNull { it.id == session.linkedHabitId }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = session.kind.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = timeText,
                fontSize = 54.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = listOfNotNull(phase, roundText).filter { it.isNotBlank() }.joinToString(" · "),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (session.pausedAfterReboot) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Paused after phone reboot. Reboot time was not counted. Resume, skip or cancel this session.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else if (!running) {
                Text(
                    text = "Paused. Resume to continue.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            if (session.interruptionCount > 0) {
                Text(
                    text = if (session.interruptionCount == 1) "1 pause" else "${session.interruptionCount} pauses",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (linkedTask != null || linkedHabit != null) {
                Text(
                    text = listOfNotNull(
                        linkedTask?.let { "Task: ${it.title}" },
                        linkedHabit?.let { "Habit: ${it.name}" },
                    ).joinToString(" · "),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DuolingoButton(
                    text = if (running) "Pause" else "Resume",
                    onClick = if (running) onPause else onResume,
                    leadingIcon = if (running) Icons.Default.Pause else Icons.Default.PlayArrow,
                    containerColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(14.dp),
                    verticalPadding = 10.dp,
                    modifier = Modifier.weight(1f),
                )
                if (session.kind == FocusSessionKind.STOPWATCH) {
                    DuolingoButton(
                        text = "Complete",
                        onClick = onComplete,
                        leadingIcon = Icons.Default.PlayArrow,
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        shape = RoundedCornerShape(14.dp),
                        verticalPadding = 10.dp,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    DuolingoButton(
                        text = "Skip",
                        onClick = onSkip,
                        leadingIcon = Icons.Default.SkipNext,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        lipColor = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(14.dp),
                        verticalPadding = 10.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (session.kind != FocusSessionKind.STOPWATCH) {
                    DuolingoButton(
                        text = "Complete now",
                        onClick = onComplete,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        lipColor = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(14.dp),
                        verticalPadding = 10.dp,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1.0f))
                }
                DuolingoButton(
                    text = "Cancel",
                    onClick = onCancel,
                    leadingIcon = Icons.Default.Delete,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(14.dp),
                    verticalPadding = 10.dp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CompletionPromptCard(
    state: FocusUiState,
    onMarkTaskDone: (Long, Long) -> Unit,
    onCheckInHabit: (Long, Long) -> Unit,
    onDismissPrompt: (Long) -> Unit,
) {
    val sessionId = state.promptSessionId ?: return
    val taskId = state.promptLinkedTaskId
    val habitId = state.promptLinkedHabitId
    val task = state.tasks.firstOrNull { it.id == taskId }
    val habit = state.habits.firstOrNull { it.id == habitId }
    val session = state.historySessions.firstOrNull { it.id == sessionId }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Session complete",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = "${session?.kind?.title ?: "Focus"} finished. What do you want to do with the linked item?",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (taskId != null) {
                val done = task?.done == true
                Button(
                    onClick = { onMarkTaskDone(sessionId, taskId) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(if (done) "Task already done · Close" else "Mark task done: ${task?.title ?: "#$taskId"}")
                }
            }
            if (habitId != null) {
                Button(
                    onClick = { onCheckInHabit(sessionId, habitId) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Check in habit: ${habit?.name ?: "#$habitId"}")
                }
            }
            TextButton(
                onClick = { onDismissPrompt(sessionId) },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Not now", color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewSessionCard(
    state: FocusUiState,
    onSelectPreset: (FocusPreset) -> Unit,
    onFocusText: (String) -> Unit,
    onBreakText: (String) -> Unit,
    onRoundsText: (String) -> Unit,
    onSelectTask: (Long?) -> Unit,
    onSelectHabit: (Long?) -> Unit,
    onSavePreset: () -> Unit,
    onDeletePreset: (FocusPreset) -> Unit,
    onStart: () -> Unit,
) {
    val selectedPreset = state.presets.firstOrNull { it.id == state.selectedPresetId }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "New session",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Choose a preset",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.presets, key = { it.id }) { preset ->
                    val isSaved = preset.id.startsWith("saved_")
                    FilterChip(
                        selected = state.selectedPresetId == preset.id,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.title) },
                        trailingIcon = if (isSaved) {
                            {
                                androidx.compose.material3.IconButton(
                                    onClick = { onDeletePreset(preset) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete preset",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        } else null,
                    )
                }
            }
            OutlinedButton(
                onClick = onSavePreset,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save current settings as preset")
            }
            if (selectedPreset != null) {
                Text(
                    text = selectedPreset.subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            when (state.selectedKind) {
                FocusSessionKind.POMODORO -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusNumberField(
                            value = state.focusText,
                            onValueChange = onFocusText,
                            label = "Focus (min)",
                            modifier = Modifier.weight(1f),
                        )
                        FocusNumberField(
                            value = state.breakText,
                            onValueChange = onBreakText,
                            label = "Break (min)",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    FocusNumberField(
                        value = state.roundsText,
                        onValueChange = onRoundsText,
                        label = "Rounds",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                FocusSessionKind.COUNTDOWN,
                FocusSessionKind.HABIT -> {
                    FocusNumberField(
                        value = state.focusText,
                        onValueChange = onFocusText,
                        label = "Minutes",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                FocusSessionKind.INTERVAL -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusNumberField(
                            value = state.focusText,
                            onValueChange = onFocusText,
                            label = "Work (sec)",
                            modifier = Modifier.weight(1f),
                        )
                        FocusNumberField(
                            value = state.breakText,
                            onValueChange = onBreakText,
                            label = "Rest (sec)",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    FocusNumberField(
                        value = state.roundsText,
                        onValueChange = onRoundsText,
                        label = "Rounds",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                FocusSessionKind.STOPWATCH -> {
                    Text(
                        text = "Stopwatch has no fixed time. Tap Complete to save the session.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FocusLinkDropdown(
                label = "Linked task (optional)",
                selectedId = state.selectedTaskId,
                options = listOf<Pair<Long, String>>().plus(state.tasks.map { it.id to it.title }),
                onSelect = onSelectTask,
            )

            if (state.selectedKind == FocusSessionKind.HABIT) {
                FocusLinkDropdown(
                    label = "Linked habit (optional)",
                    selectedId = state.selectedHabitId,
                    options = state.habits.map { it.id to it.name },
                    onSelect = onSelectHabit,
                )
                if (state.habits.isEmpty()) {
                    Text(
                        text = "Add a routine habit first to link one.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            DuolingoButton(
                text = "Start focus",
                onClick = onStart,
                leadingIcon = Icons.Default.PlayArrow,
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
                horizontalPadding = 16.dp,
                verticalPadding = 14.dp,
            )
        }
    }
}

@Composable
private fun FocusNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusLinkDropdown(
    label: String,
    selectedId: Long?,
    options: List<Pair<Long, String>>,
    onSelect: (Long?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedTitle = options.firstOrNull { it.first == selectedId }?.second ?: "None"
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            value = selectedTitle,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text("None") },
                onClick = {
                    onSelect(null)
                    expanded = false
                },
            )
            options.forEach { (id, title) ->
                DropdownMenuItem(
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = {
                        onSelect(id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun StatisticsCard(statistics: FocusStatistics) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Statistics",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Today", formatDuration(statistics.todayFocusMillis), Modifier.weight(1f))
                StatTile("This week", formatDuration(statistics.weekFocusMillis), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Sessions", statistics.completedSessions.toString(), Modifier.weight(1f))
                StatTile("Average", formatDuration(statistics.averageFocusMillis), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Total focus", formatDuration(statistics.totalFocusMillis), Modifier.weight(1f))
                StatTile("Interruptions", statistics.totalInterruptions.toString(), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun HistoryCard(session: FocusSession) {
    val completed = session.status == FocusSessionStatus.COMPLETED
    val statusText = if (completed) "Completed" else "Cancelled"
    val statusColor = if (completed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
    val ended = session.endedAtEpochMillis ?: session.startedAtEpochMillis
    val timeText = runCatching {
        Instant.ofEpochMilli(ended)
            .atZone(ZoneId.of(session.timezoneId))
            .format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))
    }.getOrDefault("")
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.kind.title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$statusText · ${formatDuration(session.focusElapsedMillis)} · $timeText",
                    fontSize = 12.sp,
                    color = statusColor,
                )
                if (session.interruptionCount > 0) {
                    Text(
                        text = if (session.interruptionCount == 1) "1 interruption" else "${session.interruptionCount} interruptions",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = statusColor.copy(alpha = 0.14f),
            ) {
                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

private fun phaseLabel(session: FocusSession): String = when (session.kind) {
    FocusSessionKind.POMODORO -> if (session.currentPhase == FocusPhase.FOCUS) "Focus" else "Break"
    FocusSessionKind.INTERVAL -> if (session.currentPhase == FocusPhase.FOCUS) "Work" else "Rest"
    FocusSessionKind.COUNTDOWN -> "Countdown"
    FocusSessionKind.STOPWATCH -> "Counting up"
    FocusSessionKind.HABIT -> "Habit timer"
}

private fun formatClock(millis: Long, roundUp: Boolean): String {
    val totalSeconds = if (roundUp) {
        (millis.coerceAtLeast(0L) + 999L) / 1000L
    } else {
        millis.coerceAtLeast(0L) / 1000L
    }
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

private fun canScheduleExactAlarmsFocus(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    return manager.canScheduleExactAlarms()
}

private fun formatDuration(millis: Long): String {
    val totalMinutes = millis.coerceAtLeast(0L) / 60_000L
    if (totalMinutes < 1L) {
        val seconds = millis.coerceAtLeast(0L) / 1000L
        return if (seconds == 0L) "0 min" else "${seconds}s"
    }
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        if (minutes == 0L) "${hours}h" else "${hours}h ${minutes}m"
    } else {
        if (totalMinutes == 1L) "1 min" else "$totalMinutes min"
    }
}
