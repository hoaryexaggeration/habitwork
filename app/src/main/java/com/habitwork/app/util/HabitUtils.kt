package com.habitwork.app.util

import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitState
import java.time.LocalDateTime

object HabitUtils {

    fun calculateCurrentStreak(habit: HabitEntity, time: TimeProvider = AppClock.provider): Long {
        if (habit.state == HabitState.RELAPSED) return 0
        if (habit.streakStartEpochMillis == 0L) return 0
        return DateUtils.streakDays(habit.streakStartEpochMillis, time.nowMillis(), time)
    }

    fun formatStreak(habit: HabitEntity, time: TimeProvider = AppClock.provider): String {
        val days = calculateCurrentStreak(habit, time)
        return when (habit.kind) {
            HabitKind.ABSTINENCE -> "${days}d clean"
            HabitKind.ROUTINE -> "${days}d streak"
        }
    }

    fun formatLongestStreak(habit: HabitEntity): String {
        val days = habit.longestStreakMillis / (1000 * 60 * 60 * 24)
        return when (habit.kind) {
            HabitKind.ABSTINENCE -> "${days}d longest clean"
            HabitKind.ROUTINE -> "${days}d longest streak"
        }
    }

    fun startNewStreak(habit: HabitEntity, time: TimeProvider = AppClock.provider): HabitEntity {
        val now = time.nowMillis()
        return habit.copy(
            state = HabitState.ACTIVE,
            streakStartEpochMillis = now,
            currentStreakMillis = now
        )
    }

    fun relapse(habit: HabitEntity, time: TimeProvider = AppClock.provider): HabitEntity {
        val currentStreak = calculateCurrentStreak(habit, time)
        val longestStreak = maxOf(habit.longestStreakMillis, currentStreak * 24 * 60 * 60 * 1000)
        return habit.copy(
            state = HabitState.RELAPSED,
            relapseCount = habit.relapseCount + 1,
            longestStreakMillis = longestStreak,
            currentStreakMillis = 0
        )
    }

    fun completeRoutineDay(habit: HabitEntity, time: TimeProvider = AppClock.provider): HabitEntity {
        val currentStreak = calculateCurrentStreak(habit, time)
        val longestStreak = maxOf(habit.longestStreakMillis, currentStreak * 24 * 60 * 60 * 1000)
        return habit.copy(
            longestStreakMillis = longestStreak
        )
    }

    fun shouldTriggerAlarm(habit: HabitEntity): Boolean {
        return habit.alarmHour != null && habit.alarmMinute != null && habit.state == HabitState.ACTIVE
    }

    fun getNextAlarmTime(habit: HabitEntity, time: TimeProvider = AppClock.provider): LocalDateTime? {
        habit.alarmHour?.let { hour ->
            habit.alarmMinute?.let { minute ->
                val now = time.nowLocalDateTime()
                var alarmTime = LocalDateTime.of(now.year, now.monthValue, now.dayOfMonth, hour, minute)
                if (alarmTime.isBefore(now) || alarmTime.isEqual(now)) {
                    alarmTime = alarmTime.plusDays(1)
                }
                return alarmTime
            }
        }
        return null
    }
}
