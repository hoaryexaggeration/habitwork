package com.habitwork.app.streaks.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.habitwork.app.domain.reminder.HabitReminder
import com.habitwork.app.domain.reminder.QuietHoursSettings
import com.habitwork.app.domain.reminder.ReminderType
import com.habitwork.app.domain.reminder.VibrationPreset
import com.habitwork.app.ui.TimePickerDialog
import com.habitwork.app.util.DateUtils
import java.time.DayOfWeek

@Composable
fun RemindersDialog(
    habit: HabitWithStreak,
    quietHours: QuietHoursSettings,
    onDismiss: () -> Unit,
    onSaveReminder: (HabitReminder) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onToggleReminder: (Long, Boolean) -> Unit,
    onSaveQuietHours: (QuietHoursSettings) -> Unit,
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<HabitReminder?>(null) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var exactAlarmsAllowed by remember { mutableStateOf(canScheduleExactAlarms(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactAlarmsAllowed = canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${habit.habit.name} reminders", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Each reminder has its own days and time. Reminders do not change the habit schedule.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Your reminders", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (habit.reminders.isEmpty()) {
                    Text(
                        text = "No reminders yet. Add one to get a nudge at the right time.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    habit.reminders.forEach { reminder ->
                        ReminderRow(
                            reminder = reminder,
                            onToggle = { enabled -> onToggleReminder(reminder.id, enabled) },
                            onEdit = {
                                editingReminder = reminder
                                showEditor = true
                            },
                            onDelete = { onDeleteReminder(reminder.id) },
                        )
                    }
                }

                Button(
                    onClick = {
                        editingReminder = null
                        showEditor = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Add reminder")
                }

                HorizontalDivider()

                Text("Quiet hours", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Turn on quiet hours", fontSize = 14.sp)
                    Switch(
                        checked = quietHours.enabled,
                        onCheckedChange = { onSaveQuietHours(quietHours.copy(enabled = it)) },
                    )
                }
                if (quietHours.enabled) {
                    QuietHoursRangeRow(
                        quietHours = quietHours,
                        onSave = onSaveQuietHours,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Silence urgent alarms too", fontSize = 14.sp)
                        Switch(
                            checked = quietHours.silenceUrgent,
                            onCheckedChange = { onSaveQuietHours(quietHours.copy(silenceUrgent = it)) },
                        )
                    }
                    Text(
                        text = "During quiet hours, normal notifications are silent. Urgent alarms still ring unless you turn on the switch above. Android Do Not Disturb rules still apply.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                Text("Exact alarms", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    text = if (exactAlarmsAllowed) {
                        "Exact alarms are allowed. Alarms should ring on time."
                    } else {
                        "Exact alarms are off. Alarms can ring late. Allow exact alarms in system settings."
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!exactAlarmsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:${context.packageName}"),
                            )
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Open alarm settings")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    if (showEditor) {
        ReminderEditorDialog(
            habitId = habit.habit.id,
            initial = editingReminder,
            onDismiss = { showEditor = false },
            onSave = { reminder ->
                onSaveReminder(reminder)
                showEditor = false
            }
        )
    }
}

@Composable
private fun ReminderRow(
    reminder: HabitReminder,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${DateUtils.formatTime(reminder.hour, reminder.minute)} · ${reminderTypeLabel(reminder.type)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = "${reminderDaysLabel(reminder)} · default snooze ${reminder.snoozeMinutes} min",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Sound: ${if (reminder.soundUri == null) "Default alarm" else "Custom audio"} · Vibration: ${vibrationLabel(reminder.vibration)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = reminder.enabled, onCheckedChange = onToggle)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

@Composable
private fun QuietHoursRangeRow(
    quietHours: QuietHoursSettings,
    onSave: (QuietHoursSettings) -> Unit,
) {
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = { pickStart = true },
            modifier = Modifier.weight(1f),
        ) {
            Text("From ${minutesToTime(quietHours.startMinuteOfDay)}")
        }
        OutlinedButton(
            onClick = { pickEnd = true },
            modifier = Modifier.weight(1f),
        ) {
            Text("To ${minutesToTime(quietHours.endMinuteOfDay)}")
        }
    }
    if (pickStart) {
        TimePickerDialog(
            initialHour = quietHours.startMinuteOfDay / 60,
            initialMinute = quietHours.startMinuteOfDay % 60,
            onDismiss = { pickStart = false },
            onConfirm = { hour, minute ->
                onSave(quietHours.copy(startMinuteOfDay = hour * 60 + minute))
                pickStart = false
            }
        )
    }
    if (pickEnd) {
        TimePickerDialog(
            initialHour = quietHours.endMinuteOfDay / 60,
            initialMinute = quietHours.endMinuteOfDay % 60,
            onDismiss = { pickEnd = false },
            onConfirm = { hour, minute ->
                onSave(quietHours.copy(endMinuteOfDay = hour * 60 + minute))
                pickEnd = false
            }
        )
    }
}

@Composable
private fun ReminderEditorDialog(
    habitId: Long,
    initial: HabitReminder?,
    onDismiss: () -> Unit,
    onSave: (HabitReminder) -> Unit,
) {
    val context = LocalContext.current
    val base = initial ?: HabitReminder(
        habitId = habitId,
        hour = 8,
        minute = 0,
        createdAtEpochMillis = 0,
    )
    var hour by remember(initial) { mutableStateOf(base.hour) }
    var minute by remember(initial) { mutableStateOf(base.minute) }
    var weekdays by remember(initial) { mutableStateOf(base.weekdays) }
    var type by remember(initial) { mutableStateOf(base.type) }
    var snoozeMinutes by remember(initial) { mutableStateOf(base.snoozeMinutes) }
    var soundUri by remember(initial) { mutableStateOf(base.soundUri) }
    var vibration by remember(initial) { mutableStateOf(base.vibration) }
    var showTimePicker by remember { mutableStateOf(false) }

    val soundPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            soundUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add reminder" else "Edit reminder") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Time: ", fontSize = 14.sp)
                    Button(
                        onClick = { showTimePicker = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(DateUtils.formatTime(hour, minute))
                    }
                }

                Text("Repeat", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                ReminderChip("Every day", weekdays.isEmpty()) { weekdays = emptySet() }
                WeekdayChips(
                    weekdays = weekdays,
                    onToggle = { day ->
                        weekdays = if (day in weekdays) weekdays - day else weekdays + day
                    }
                )

                Text("Type", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReminderChip("Urgent alarm", type == ReminderType.URGENT) {
                        type = ReminderType.URGENT
                    }
                    ReminderChip("Notification", type == ReminderType.INFORMATIONAL) {
                        type = ReminderType.INFORMATIONAL
                    }
                }

                Text("Default snooze", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15).forEach { option ->
                        ReminderChip("$option min", snoozeMinutes == option) {
                            snoozeMinutes = option
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 60).forEach { option ->
                        ReminderChip("$option min", snoozeMinutes == option) {
                            snoozeMinutes = option
                        }
                    }
                }

                Text("Sound", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Text(
                    text = if (soundUri == null) "Default alarm" else "Custom audio selected",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { soundPicker.launch(arrayOf("audio/*")) }) {
                        Text("Choose sound")
                    }
                    TextButton(
                        onClick = { soundUri = null },
                        enabled = soundUri != null,
                    ) {
                        Text("Use default")
                    }
                }

                Text("Vibration", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VibrationPreset.values().take(2).forEach { preset ->
                        ReminderChip(vibrationLabel(preset), vibration == preset) {
                            vibration = preset
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VibrationPreset.values().drop(2).forEach { preset ->
                        ReminderChip(vibrationLabel(preset), vibration == preset) {
                            vibration = preset
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        base.copy(
                            hour = hour,
                            minute = minute,
                            weekdays = weekdays,
                            type = type,
                            snoozeMinutes = snoozeMinutes,
                            soundUri = soundUri,
                            vibration = vibration,
                        )
                    )
                }
            ) {
                Text("Save reminder")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showTimePicker) {
        TimePickerDialog(
            initialHour = hour,
            initialMinute = minute,
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                hour = h
                minute = m
                showTimePicker = false
            }
        )
    }
}

@Composable
private fun ReminderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) },
    )
}

@Composable
private fun WeekdayChips(
    weekdays: Set<DayOfWeek>,
    onToggle: (DayOfWeek) -> Unit,
) {
    val rows = listOf(
        listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY),
        listOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
    )
    rows.forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { day ->
                ReminderChip(dayShortLabel(day), day in weekdays) { onToggle(day) }
            }
        }
    }
}

fun reminderTypeLabel(type: ReminderType): String = when (type) {
    ReminderType.URGENT -> "Urgent alarm"
    ReminderType.INFORMATIONAL -> "Notification"
}

fun vibrationLabel(preset: VibrationPreset): String = when (preset) {
    VibrationPreset.OFF -> "Off"
    VibrationPreset.SHORT -> "Short"
    VibrationPreset.LONG -> "Long"
    VibrationPreset.STRONG -> "Strong"
}

fun reminderDaysLabel(reminder: HabitReminder): String =
    if (reminder.isDaily) {
        "Every day"
    } else {
        reminder.weekdays.sortedBy { it.value }.joinToString(", ") { dayShortLabel(it) }
    }

fun dayShortLabel(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "Mon"
    DayOfWeek.TUESDAY -> "Tue"
    DayOfWeek.WEDNESDAY -> "Wed"
    DayOfWeek.THURSDAY -> "Thu"
    DayOfWeek.FRIDAY -> "Fri"
    DayOfWeek.SATURDAY -> "Sat"
    DayOfWeek.SUNDAY -> "Sun"
}

private fun minutesToTime(minutes: Int): String =
    DateUtils.formatTime(minutes / 60, minutes % 60)

private fun canScheduleExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    return manager.canScheduleExactAlarms()
}
