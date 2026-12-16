package com.habitwork.app.domain.alarm

import com.habitwork.app.data.db.HabitEntity

interface HabitAlarmScheduler {
    fun schedule(habit: HabitEntity)
    fun cancel(habitId: Long)
}
