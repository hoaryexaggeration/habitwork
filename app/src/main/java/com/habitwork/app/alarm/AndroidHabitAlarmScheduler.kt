package com.habitwork.app.alarm

import android.content.Context
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.domain.alarm.HabitAlarmScheduler
import com.habitwork.app.util.HabitUtils

class AndroidHabitAlarmScheduler(context: Context) : HabitAlarmScheduler {

    private val appContext = context.applicationContext

    override fun schedule(habit: HabitEntity) {
        if (HabitUtils.shouldTriggerAlarm(habit)) {
            AlarmManagerHelper.scheduleHabitAlarms(appContext, listOf(habit))
        } else {
            AlarmManagerHelper.cancelHabitAlarm(appContext, habit.id)
        }
    }

    override fun cancel(habitId: Long) {
        AlarmManagerHelper.cancelHabitAlarm(appContext, habitId)
        AlarmManagerHelper.cancelSnooze(appContext, habitId)
    }
}
