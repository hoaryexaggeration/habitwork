package com.habitwork.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.repository.HabitRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.TIME_SET",
            "android.intent.action.TIMEZONE_CHANGED" -> {
                rescheduleAlarms(context)
            }
        }
    }

    private fun rescheduleAlarms(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getInstance(context)
            val repository = HabitRepository(db)
            val habits = repository.getAllHabitsSnapshot()
            
            AlarmManagerHelper.scheduleHabitAlarms(context, habits)
        }
    }
}