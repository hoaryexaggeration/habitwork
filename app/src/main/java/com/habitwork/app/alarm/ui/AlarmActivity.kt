package com.habitwork.app.alarm.ui

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.R
import com.habitwork.app.alarm.AlarmReceiver
import com.habitwork.app.alarm.AlarmRingService
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.domain.reminder.HabitReminder
import com.habitwork.app.domain.reminder.toHabitReminder
import com.habitwork.app.domain.usecase.habit.CompleteDayOutcome
import com.habitwork.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AlarmActivity : ComponentActivity() {

    private val viewModel: AlarmViewModel by lazy {
        AlarmViewModel(application as HabitWorkApp)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        )

        setContent {
            val reminderId = intent.getLongExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1)
            val habitName = intent.getStringExtra(AlarmReceiver.EXTRA_HABIT_NAME)
                ?: stringResource(R.string.alarm_habit_fallback)

            AlarmScreen(
                reminderId = reminderId,
                habitName = habitName,
                viewModel = viewModel,
                onDismiss = { finish() },
                onMissing = {
                    // Stop only this reminder's session. Other urgent alarms keep running.
                    AlarmRingService.stopReminder(this@AlarmActivity, reminderId)
                    finish()
                }
            )
        }
    }
}

data class AlarmUiData(
    val habit: HabitEntity,
    val reminder: HabitReminder,
)

@Composable
fun AlarmScreen(
    reminderId: Long,
    habitName: String,
    viewModel: AlarmViewModel,
    onDismiss: () -> Unit,
    onMissing: () -> Unit
) {
    var showSnoozeOptions by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf<AlarmUiData?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val notScheduledMessage = stringResource(R.string.alarm_not_scheduled_day)

    LaunchedEffect(reminderId) {
        val loaded = viewModel.load(reminderId)
        if (loaded == null) {
            onMissing()
        } else {
            data = loaded
        }
    }

    val ui = data
    if (ui == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val displayName = ui.habit.name.ifBlank { habitName }
    val isAbstinence = ui.habit.kind == HabitKind.ABSTINENCE
    val isRoutine = ui.habit.kind == HabitKind.ROUTINE
    val snoozeOptions = (listOf(ui.reminder.snoozeMinutes) + listOf(5, 15, 30, 60))
        .filter { it in 1..240 }
        .distinct()
        .sorted()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        MaterialTheme.colorScheme.background,
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }

            Text(
                text = DateUtils.formatTime(ui.reminder.hour, ui.reminder.minute),
                fontSize = 56.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = displayName,
                fontSize = 28.sp,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.alarm_time_to_check_in),
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!showSnoozeOptions) {
                        message?.let { text ->
                            Text(
                                text = text,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (isRoutine) {
                            Button(
                                onClick = {
                                    viewModel.handleCheckIn(ui.reminder, ui.habit) { outcome ->
                                        if (outcome is CompleteDayOutcome.Recorded) {
                                            onDismiss()
                                        } else {
                                            message = notScheduledMessage
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                            ) {
                                Text(stringResource(R.string.alarm_check_in), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (isAbstinence) {
                            Button(
                                onClick = {
                                    viewModel.handleRelapse(ui.reminder, ui.habit) { onDismiss() }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                            ) {
                                Text(stringResource(R.string.alarm_relapsed), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Button(
                            onClick = { showSnoozeOptions = true },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Text(stringResource(R.string.alarm_snooze), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        }

                        TextButton(
                            onClick = {
                                viewModel.handleDismiss(ui.reminder, displayName) { onDismiss() }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.alarm_dismiss), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.alarm_snooze_for),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        snoozeOptions.forEach { minutes ->
                            SnoozeOptionButton(snoozeLabel(minutes, ui.reminder.snoozeMinutes)) {
                                viewModel.handleSnooze(ui.reminder, displayName, minutes) { onDismiss() }
                            }
                        }
                        TextButton(
                            onClick = { showSnoozeOptions = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Text(stringResource(R.string.alarm_back), fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun snoozeLabel(minutes: Int, defaultMinutes: Int): String {
    val base = if (minutes == 60) {
        stringResource(R.string.alarm_snooze_one_hour)
    } else {
        pluralStringResource(R.plurals.alarm_snooze_minutes, minutes, minutes)
    }
    return if (minutes == defaultMinutes) stringResource(R.string.alarm_snooze_default, base) else base
}

@Composable
fun SnoozeOptionButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

class AlarmViewModel(
    app: HabitWorkApp,
) : ViewModel() {
    private val container = app.container
    @Suppress("StaticFieldLeak")
    private val appContext = app.applicationContext

    suspend fun load(reminderId: Long): AlarmUiData? {
        if (reminderId <= 0) return null
        val reminderEntity = container.reminderRepository.getReminder(reminderId) ?: return null
        val reminder = reminderEntity.toHabitReminder()
        if (!reminder.enabled) return null
        val habit = container.habitRepository.getHabit(reminder.habitId) ?: return null
        if (habit.state != HabitState.ACTIVE) return null
        return AlarmUiData(habit = habit, reminder = reminder)
    }

    fun handleRelapse(reminder: HabitReminder, habit: HabitEntity, onDone: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { container.relapseHabitUseCase(habit) }
            withContext(Dispatchers.Main) {
                AlarmRingService.stopReminder(appContext, reminder.id)
                onDone()
            }
        }
    }

    fun handleDismiss(reminder: HabitReminder, habitName: String, onDone: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching { container.reminderScheduler.dismiss(reminder, habitName) }
            withContext(Dispatchers.Main) {
                if (result.isSuccess) AlarmRingService.stopReminder(appContext, reminder.id)
                onDone()
            }
        }
    }

    fun handleSnooze(reminder: HabitReminder, habitName: String, minutes: Int, onDone: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching { container.reminderScheduler.snooze(reminder, habitName, minutes) }
            withContext(Dispatchers.Main) {
                if (result.isSuccess) AlarmRingService.stopReminder(appContext, reminder.id)
                onDone()
            }
        }
    }

    fun handleCheckIn(reminder: HabitReminder, habit: HabitEntity, onDone: (CompleteDayOutcome) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = container.completeHabitDayUseCase(habit.id)
            if (outcome is CompleteDayOutcome.Recorded) {
                runCatching { container.reminderScheduler.dismiss(reminder, habit.name) }
            }
            withContext(Dispatchers.Main) {
                if (outcome is CompleteDayOutcome.Recorded) {
                    AlarmRingService.stopReminder(appContext, reminder.id)
                }
                onDone(outcome)
            }
        }
    }
}
