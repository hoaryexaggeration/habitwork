package com.habitwork.app.settings.ui

import androidx.compose.ui.res.stringResource
import com.habitwork.app.R
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.domain.reminder.QuietHoursSettings
import com.habitwork.app.domain.reminder.summaryLabel
import com.habitwork.app.domain.settings.ReduceMotionMode
import com.habitwork.app.ui.TimePickerDialog
import com.habitwork.app.util.DateUtils
import com.habitwork.app.ui.theme.HabitAccents
import com.habitwork.app.ui.theme.HabitTints


@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var exactAlarmsAllowed by remember { mutableStateOf(canScheduleExactAlarms(context)) }
    var notificationsEnabled by remember { mutableStateOf(areNotificationsEnabled(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactAlarmsAllowed = canScheduleExactAlarms(context)
                notificationsEnabled = areNotificationsEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        HabitTints.Violet,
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
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.streaks_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = stringResource(R.string.profile_settings),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    SettingsSectionCard(
                        icon = Icons.Default.Schedule,
                        title = stringResource(R.string.reminders_quiet_hours),
                        accent = HabitAccents.Amber,
                    ) {
                        ToggleRow(
                            title = stringResource(R.string.settings_turn_on_quiet_hours),
                            subtitle = state.quietHours.summaryLabel(),
                            checked = state.quietHours.enabled,
                            onCheckedChange = { enabled ->
                                viewModel.saveQuietHours(state.quietHours.copy(enabled = enabled))
                            },
                        )
                        if (state.quietHours.enabled) {
                            QuietHoursRangeRow(
                                quietHours = state.quietHours,
                                onSave = viewModel::saveQuietHours,
                            )
                            ToggleRow(
                                title = stringResource(R.string.settings_silence_urgent_alarms_too),
                                subtitle = null,
                                checked = state.quietHours.silenceUrgent,
                                onCheckedChange = { silence ->
                                    viewModel.saveQuietHours(state.quietHours.copy(silenceUrgent = silence))
                                },
                            )
                            Text(
                                text = stringResource(R.string.settings_during_quiet_hours_normal_notifications_are) +
                                    stringResource(R.string.settings_quiet_hours_note),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item {
                    SettingsSectionCard(
                        icon = Icons.Default.Settings,
                        title = stringResource(R.string.settings_feel_and_motion),
                        accent = HabitAccents.Purple,
                    ) {
                        ToggleRow(
                            title = stringResource(R.string.settings_haptics),
                            subtitle = stringResource(R.string.settings_short_vibration_on_taps_check_ins_and_done_t),
                            checked = state.hapticsEnabled,
                            onCheckedChange = viewModel::setHapticsEnabled,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleRow(
                            title = stringResource(R.string.settings_always_reduce_motion),
                            subtitle = stringResource(R.string.settings_off_follows_your_phone_animation_setting_on),
                            checked = state.reduceMotion == ReduceMotionMode.ALWAYS_REDUCE,
                            onCheckedChange = { reduce ->
                                viewModel.setReduceMotion(
                                    if (reduce) ReduceMotionMode.ALWAYS_REDUCE else ReduceMotionMode.FOLLOW_SYSTEM
                                )
                            },
                        )
                    }
                }

                item {
                    SettingsSectionCard(
                        icon = Icons.Default.Lock,
                        title = stringResource(R.string.review_journal),
                        accent = HabitAccents.Pink,
                    ) {
                        ToggleRow(
                            title = stringResource(R.string.review_hide_journal_previews),
                            subtitle = stringResource(R.string.settings_journal_entries_stay_hidden_on_the_review_sc),
                            checked = state.journalPreviewsHidden,
                            onCheckedChange = viewModel::setJournalPreviewsHidden,
                        )
                    }
                }

                item {
                    SettingsSectionCard(
                        icon = Icons.Default.Notifications,
                        title = stringResource(R.string.settings_permissions),
                        accent = HabitAccents.Blue,
                    ) {
                        PermissionRow(
                            icon = Icons.Default.Schedule,
                            title = stringResource(R.string.reminders_exact_alarms),
                            allowed = exactAlarmsAllowed,
                            onLabel = stringResource(R.string.settings_allowed),
                            offLabel = stringResource(R.string.settings_off),
                            description = if (exactAlarmsAllowed) {
                                stringResource(R.string.settings_exact_alarms_on_note)
                            } else {
                                stringResource(R.string.settings_exact_alarms_off_note)
                            },
                            actionLabel = if (!exactAlarmsAllowed) {
                        stringResource(R.string.settings_open_alarm_settings)
                    } else {
                        null
                    },
                            onAction = { openExactAlarmSettings(context) },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        PermissionRow(
                            icon = Icons.Default.Notifications,
                            title = stringResource(R.string.settings_notifications),
                            allowed = notificationsEnabled,
                            onLabel = stringResource(R.string.settings_on),
                            offLabel = stringResource(R.string.settings_off),
                            description = if (notificationsEnabled) {
                                stringResource(R.string.settings_notifications_on_note)
                            } else {
                                stringResource(R.string.settings_notifications_off_note)
                            },
                            actionLabel = if (!notificationsEnabled) {
                        stringResource(R.string.settings_open_notification_settings)
                    } else {
                        null
                    },
                            onAction = { openNotificationSettings(context) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = RoundedCornerShape(12.dp), color = accent.copy(alpha = 0.18f)) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(7.dp)
                            .size(21.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    allowed: Boolean,
    onLabel: String,
    offLabel: String,
    description: String,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (allowed) HabitAccents.Green else HabitAccents.Amber,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = (if (allowed) HabitAccents.Green else HabitAccents.Pink).copy(alpha = 0.18f),
            ) {
                Text(
                    text = if (allowed) onLabel else offLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (allowed) HabitAccents.Green else HabitAccents.Pink,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
        }
        Text(
            text = description,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null) {
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(actionLabel)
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
            Text(stringResource(R.string.settings_from_time, minutesToTime(quietHours.startMinuteOfDay)))
        }
        OutlinedButton(
            onClick = { pickEnd = true },
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.settings_to_time, minutesToTime(quietHours.endMinuteOfDay)))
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

private fun minutesToTime(minutes: Int): String =
    DateUtils.formatTime(minutes / 60, minutes % 60)

private fun canScheduleExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    return manager.canScheduleExactAlarms()
}

private fun areNotificationsEnabled(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val intent = Intent(
        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
        Uri.parse("package:${context.packageName}"),
    )
    runCatching { context.startActivity(intent) }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    runCatching { context.startActivity(intent) }
}
