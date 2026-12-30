package com.habitwork.app.streaks.ui

import androidx.compose.ui.res.stringResource
import com.habitwork.app.R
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
import com.habitwork.app.domain.reminder.summaryLabel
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
    onOpenSettings: () -> Unit = {},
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
        title = { Text(stringResource(R.string.reminders_title, habit.habit.name), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.reminders_each_reminder_has_its_own_days_and_time_remi),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(stringResource(R.string.reminders_your_reminders), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (habit.reminders.isEmpty()) {
                    Text(
                        text = stringResource(R.string.reminders_no_reminders_yet_add_one_to_get_a_nudge_at_t),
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
                    Text(stringResource(R.string.reminders_add_reminder))
                }

                HorizontalDivider()

                Text(stringResource(R.string.reminders_quiet_hours), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    text = quietHours.summaryLabel(),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.reminders_quiet_hours_note),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.reminders_open_settings))
                }

                HorizontalDivider()

                Text(stringResource(R.string.reminders_exact_alarms), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    text = if (exactAlarmsAllowed) {
                        stringResource(R.string.reminders_exact_allowed)
                    } else {
                        stringResource(R.string.reminders_exact_off)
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
                        Text(stringResource(R.string.reminders_open_alarm_settings))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_close)) }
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
                        text = stringResource(
                            R.string.reminders_time_type,
                            DateUtils.formatTime(reminder.hour, reminder.minute),
                            reminderTypeLabel(reminder.type),
                        ),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = stringResource(
                            R.string.reminders_days_snooze,
                            reminderDaysLabel(reminder),
                            reminder.snoozeMinutes,
                        ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            R.string.reminders_sound_vibration,
                            if (reminder.soundUri == null) {
                                stringResource(R.string.reminders_default_alarm)
                            } else {
                                stringResource(R.string.reminders_custom_audio)
                            },
                            vibrationLabel(reminder.vibration),
                        ),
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
                TextButton(onClick = onEdit) { Text(stringResource(R.string.streaks_edit)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.streaks_delete)) }
            }
        }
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
        title = {
            Text(
                if (initial == null) {
                    stringResource(R.string.reminders_add_reminder)
                } else {
                    stringResource(R.string.reminders_edit_reminder)
                }
            )
        },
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
                    Text(stringResource(R.string.reminders_time), fontSize = 14.sp)
                    Button(
                        onClick = { showTimePicker = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(DateUtils.formatTime(hour, minute))
                    }
                }

                Text(stringResource(R.string.reminders_repeat), fontWeight = FontWeight.Medium, fontSize = 14.sp)
                ReminderChip(stringResource(R.string.reminders_every_day), weekdays.isEmpty()) { weekdays = emptySet() }
                WeekdayChips(
                    weekdays = weekdays,
                    onToggle = { day ->
                        weekdays = if (day in weekdays) weekdays - day else weekdays + day
                    }
                )

                Text(stringResource(R.string.reminders_type), fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReminderChip(stringResource(R.string.reminders_urgent_alarm), type == ReminderType.URGENT) {
                        type = ReminderType.URGENT
                    }
                    ReminderChip(stringResource(R.string.reminders_notification), type == ReminderType.INFORMATIONAL) {
                        type = ReminderType.INFORMATIONAL
                    }
                }

                Text(stringResource(R.string.reminders_default_snooze), fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15).forEach { option ->
                        ReminderChip(stringResource(R.string.reminders_minutes, option), snoozeMinutes == option) {
                            snoozeMinutes = option
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 60).forEach { option ->
                        ReminderChip(stringResource(R.string.reminders_minutes, option), snoozeMinutes == option) {
                            snoozeMinutes = option
                        }
                    }
                }

                Text(stringResource(R.string.reminders_sound), fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Text(
                    text = if (soundUri == null) {
                        stringResource(R.string.reminders_default_alarm)
                    } else {
                        stringResource(R.string.reminders_custom_audio_selected)
                    },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { soundPicker.launch(arrayOf("audio/*")) }) {
                        Text(stringResource(R.string.reminders_choose_sound))
                    }
                    TextButton(
                        onClick = { soundUri = null },
                        enabled = soundUri != null,
                    ) {
                        Text(stringResource(R.string.reminders_use_default))
                    }
                }

                Text(stringResource(R.string.reminders_vibration), fontWeight = FontWeight.Medium, fontSize = 14.sp)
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
                Text(stringResource(R.string.reminders_save_reminder))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_cancel)) }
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

@Composable
fun reminderTypeLabel(type: ReminderType): String = when (type) {
    ReminderType.URGENT -> stringResource(R.string.reminders_urgent_alarm)
    ReminderType.INFORMATIONAL -> stringResource(R.string.reminders_notification)
}

@Composable
fun vibrationLabel(preset: VibrationPreset): String = when (preset) {
    VibrationPreset.OFF -> stringResource(R.string.reminders_vibration_off)
    VibrationPreset.SHORT -> stringResource(R.string.reminders_vibration_short)
    VibrationPreset.LONG -> stringResource(R.string.reminders_vibration_long)
    VibrationPreset.STRONG -> stringResource(R.string.reminders_vibration_strong)
}

@Composable
fun reminderDaysLabel(reminder: HabitReminder): String {
    if (reminder.isDaily) return stringResource(R.string.reminders_every_day)
    val labels = mutableListOf<String>()
    reminder.weekdays.sortedBy { it.value }.forEach { day ->
        labels.add(dayShortLabel(day))
    }
    return labels.joinToString(", ")
}

@Composable
fun dayShortLabel(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> stringResource(R.string.reminders_day_mon)
    DayOfWeek.TUESDAY -> stringResource(R.string.reminders_day_tue)
    DayOfWeek.WEDNESDAY -> stringResource(R.string.reminders_day_wed)
    DayOfWeek.THURSDAY -> stringResource(R.string.reminders_day_thu)
    DayOfWeek.FRIDAY -> stringResource(R.string.reminders_day_fri)
    DayOfWeek.SATURDAY -> stringResource(R.string.reminders_day_sat)
    DayOfWeek.SUNDAY -> stringResource(R.string.reminders_day_sun)
}

private fun canScheduleExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    return manager.canScheduleExactAlarms()
}
