package com.habitwork.app.util

import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

object HabitUtils {

    fun calculateCurrentStreak(habit: HabitEntity): Long {
        return when (habit.kind) {
            HabitKind.ABSTINENCE -> calculateAbstinenceStreak(habit)
            HabitKind.ROUTINE -> calculateRoutineStreak(habit)
        }
    }

    private fun calculateAbstinenceStreak(habit: HabitEntity): Long {
        if (habit.state == HabitState.RELAPSED) return 0
        if (habit.streakStartEpochMillis == 0L) return 0
        
        val startDate = LocalDateTime.ofEpochSecond(habit.streakStartEpochMillis / 1000, 0, ZoneOffset.UTC).toLocalDate()
        val today = LocalDate.now()
        return java.time.temporal.ChronoUnit.DAYS.between(startDate, today)
    }

    private fun calculateRoutineStreak(habit: HabitEntity): Long {
        if (habit.state == HabitState.RELAPSED) return 0
        if (habit.streakStartEpochMillis == 0L) return 0
        
        val startDate = LocalDateTime.ofEpochSecond(habit.streakStartEpochMillis / 1000, 0, ZoneOffset.UTC).toLocalDate()
        val today = LocalDate.now()
        return java.time.temporal.ChronoUnit.DAYS.between(startDate, today) + 1
    }

    fun formatStreak(habit: HabitEntity): String {
        val days = calculateCurrentStreak(habit)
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

    fun startNewStreak(habit: HabitEntity): HabitEntity {
        val now = System.currentTimeMillis()
        return habit.copy(
            state = HabitState.ACTIVE,
            streakStartEpochMillis = now,
            currentStreakMillis = now
        )
    }

    fun relapse(habit: HabitEntity): HabitEntity {
        val currentStreak = calculateCurrentStreak(habit)
        val longestStreak = maxOf(habit.longestStreakMillis, currentStreak * 24 * 60 * 60 * 1000)
        return habit.copy(
            state = HabitState.RELAPSED,
            relapseCount = habit.relapseCount + 1,
            longestStreakMillis = longestStreak,
            currentStreakMillis = 0
        )
    }

    fun completeRoutineDay(habit: HabitEntity): HabitEntity {
        val currentStreak = calculateCurrentStreak(habit)
        val longestStreak = maxOf(habit.longestStreakMillis, currentStreak * 24 * 60 * 60 * 1000)
        return habit.copy(
            longestStreakMillis = longestStreak
        )
    }

    fun shouldTriggerAlarm(habit: HabitEntity): Boolean {
        return habit.alarmHour != null && habit.alarmMinute != null && habit.state == HabitState.ACTIVE
    }

    fun getNextAlarmTime(habit: HabitEntity): LocalDateTime? {
        habit.alarmHour?.let { hour ->
            habit.alarmMinute?.let { minute ->
                val now = LocalDateTime.now()
                var alarmTime = LocalDateTime.of(now.year, now.month, now.dayOfMonth, hour, minute)
                if (alarmTime.isBefore(now) || alarmTime.isEqual(now)) {
                    alarmTime = alarmTime.plusDays(1)
                }
                return alarmTime
            }
        }
        return null
    }
}