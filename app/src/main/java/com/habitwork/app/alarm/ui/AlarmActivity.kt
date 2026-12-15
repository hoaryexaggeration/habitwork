package com.habitwork.app.alarm.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.alarm.AlarmManagerHelper
import com.habitwork.app.alarm.AlarmRingService
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.repository.HabitRepository
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmActivity : ComponentActivity() {

    private val viewModel: AlarmViewModel by lazy {
        AlarmViewModel(
            applicationContext,
            HabitRepository((application as HabitWorkApp).getDatabase())
        )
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
            val habitId = intent.getLongExtra("habit_id", -1)
            val habitName = intent.getStringExtra("habit_name") ?: "Habit"

            AlarmScreen(
                habitId = habitId,
                habitName = habitName,
                viewModel = viewModel,
                onDismiss = { finish() },
                onMissing = {
                    stopService(Intent(this@AlarmActivity, AlarmRingService::class.java))
                    finish()
                }
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            stopService(Intent(this, AlarmRingService::class.java))
        }
    }
}

@Composable
fun AlarmScreen(
    habitId: Long,
    habitName: String,
    viewModel: AlarmViewModel,
    onDismiss: () -> Unit,
    onMissing: () -> Unit
) {
    var showSnoozeOptions by remember { mutableStateOf(false) }
    var habitKind by remember { mutableStateOf<HabitKind?>(null) }

    LaunchedEffect(habitId) {
        val habit = viewModel.loadHabit(habitId)
        if (habit == null || !HabitUtils.shouldTriggerAlarm(habit)) {
            onMissing()
        } else {
            habitKind = habit.kind
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "⏰ Habit Alarm",
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = habitName,
                    fontSize = 32.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Time to check in on your habit!",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (!showSnoozeOptions) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (habitKind == HabitKind.ABSTINENCE) {
                            Button(
                                onClick = {
                                    viewModel.handleRelapse(habitId)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("I Relapsed", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Button(
                            onClick = { showSnoozeOptions = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Snooze", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                viewModel.handleDismiss(habitId)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Dismiss", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Snooze for:", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SnoozeOptionButton("5 minutes") {
                            viewModel.handleSnooze(habitId, habitName, 5)
                            onDismiss()
                        }
                        SnoozeOptionButton("15 minutes") {
                            viewModel.handleSnooze(habitId, habitName, 15)
                            onDismiss()
                        }
                        SnoozeOptionButton("30 minutes") {
                            viewModel.handleSnooze(habitId, habitName, 30)
                            onDismiss()
                        }
                        SnoozeOptionButton("1 hour") {
                            viewModel.handleSnooze(habitId, habitName, 60)
                            onDismiss()
                        }
                        Button(
                            onClick = { showSnoozeOptions = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                        ) {
                            Text("Back", fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SnoozeOptionButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Text(label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

class AlarmViewModel(
    context: Context,
    private val repository: HabitRepository
) : ViewModel() {
    private val appContext = context.applicationContext

    suspend fun loadHabit(habitId: Long) = repository.getHabit(habitId)

    fun handleRelapse(habitId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val habit = repository.getHabit(habitId) ?: return@launch
            if (habit.kind != HabitKind.ABSTINENCE) return@launch
            val updated = HabitUtils.relapse(habit)
            repository.updateHabit(updated)
            AlarmManagerHelper.cancelHabitAlarm(appContext, habitId)
            AlarmManagerHelper.cancelSnooze(appContext, habitId)
        }
    }

    fun handleDismiss(habitId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            AlarmManagerHelper.cancelSnooze(appContext, habitId)
            val habit = repository.getHabit(habitId) ?: return@launch
            AlarmManagerHelper.scheduleHabitAlarms(appContext, listOf(habit))
        }
    }

    fun handleSnooze(habitId: Long, habitName: String, minutes: Int) {
        AlarmManagerHelper.cancelSnooze(appContext, habitId)
        AlarmManagerHelper.scheduleSnooze(appContext, habitId, habitName, minutes)
    }
}
