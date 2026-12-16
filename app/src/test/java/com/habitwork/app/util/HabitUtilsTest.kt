package com.habitwork.app.util

import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class HabitUtilsTest {

    private val utc = ZoneId.of("UTC")
    private val now = Instant.parse("2026-05-10T09:00:00Z")
    private val time = FixedTimeProvider(now, utc)

    private fun habit(
        id: Long = 1,
        kind: HabitKind = HabitKind.ABSTINENCE,
        state: HabitState = HabitState.ACTIVE,
        startMillis: Long = Instant.parse("2026-05-07T12:00:00Z").toEpochMilli(),
        longestMillis: Long = 0,
        relapseCount: Int = 0,
        alarmHour: Int? = null,
        alarmMinute: Int? = null
    ) = HabitEntity(
        id = id,
        name = "Test",
        kind = kind,
        state = state,
        streakStartEpochMillis = startMillis,
        currentStreakMillis = startMillis,
        longestStreakMillis = longestMillis,
        relapseCount = relapseCount,
        alarmHour = alarmHour,
        alarmMinute = alarmMinute
    )

    @Test
    fun getNextAlarmTimeReturnsTodayWhenAlarmIsLater() {
        val result = HabitUtils.getNextAlarmTime(habit(alarmHour = 10, alarmMinute = 0), time)
        assertEquals(LocalDateTime.of(2026, 5, 10, 10, 0), result)
    }

    @Test
    fun getNextAlarmTimeReturnsTomorrowWhenAlarmIsEqualOrEarlier() {
        val equal = HabitUtils.getNextAlarmTime(habit(alarmHour = 9, alarmMinute = 0), time)
        assertEquals(LocalDateTime.of(2026, 5, 11, 9, 0), equal)

        val earlier = HabitUtils.getNextAlarmTime(habit(alarmHour = 8, alarmMinute = 30), time)
        assertEquals(LocalDateTime.of(2026, 5, 11, 8, 30), earlier)
    }

    @Test
    fun getNextAlarmTimeReturnsNullWithoutFullAlarmTime() {
        assertNull(HabitUtils.getNextAlarmTime(habit(alarmHour = null, alarmMinute = 0), time))
        assertNull(HabitUtils.getNextAlarmTime(habit(alarmHour = 9, alarmMinute = null), time))
    }

    @Test
    fun getNextAlarmTimeUsesProviderZone() {
        val tokyo = FixedTimeProvider(Instant.parse("2026-05-10T20:00:00Z"), ZoneId.of("Asia/Tokyo"))
        // 2026-05-10T20:00Z is 2026-05-11 05:00 in Tokyo.
        val result = HabitUtils.getNextAlarmTime(habit(alarmHour = 6, alarmMinute = 0), tokyo)
        assertEquals(LocalDateTime.of(2026, 5, 11, 6, 0), result)
    }

    @Test
    fun currentStreakIsInclusiveDayCountForActiveHabit() {
        // Started 2026-05-07; today is 2026-05-10: 4 calendar dates.
        assertEquals(4L, HabitUtils.calculateCurrentStreak(habit(), time))
        assertEquals("4d clean", HabitUtils.formatStreak(habit(), time))
        assertEquals(
            "4d streak",
            HabitUtils.formatStreak(habit(kind = HabitKind.ROUTINE), time)
        )
    }

    @Test
    fun currentStreakIsZeroForRelapsedOrUnstartedHabit() {
        assertEquals(0L, HabitUtils.calculateCurrentStreak(habit(state = HabitState.RELAPSED), time))
        assertEquals(0L, HabitUtils.calculateCurrentStreak(habit(startMillis = 0L), time))
    }

    @Test
    fun startNewStreakSetsActiveAndStartTime() {
        val relapsed = habit(state = HabitState.RELAPSED, startMillis = 0L, relapseCount = 2)
        val restarted = HabitUtils.startNewStreak(relapsed, time)

        assertEquals(HabitState.ACTIVE, restarted.state)
        assertEquals(now.toEpochMilli(), restarted.streakStartEpochMillis)
        assertEquals(now.toEpochMilli(), restarted.currentStreakMillis)
        assertEquals(2, restarted.relapseCount)
    }

    @Test
    fun relapseIncrementsCountUpdatesLongestAndStopsStreak() {
        val before = habit(kind = HabitKind.ABSTINENCE, longestMillis = 2L * 24 * 60 * 60 * 1000)
        val after = HabitUtils.relapse(before, time)

        assertEquals(HabitState.RELAPSED, after.state)
        assertEquals(1, after.relapseCount)
        assertEquals(0L, after.currentStreakMillis)
        assertEquals(4L * 24 * 60 * 60 * 1000, after.longestStreakMillis)
        assertEquals(0L, HabitUtils.calculateCurrentStreak(after, time))
    }

    @Test
    fun relapseKeepsLongerLegacyLongestStreak() {
        val before = habit(longestMillis = 10L * 24 * 60 * 60 * 1000)
        val after = HabitUtils.relapse(before, time)

        assertEquals(10L * 24 * 60 * 60 * 1000, after.longestStreakMillis)
    }

    @Test
    fun completeRoutineDayOnlyUpdatesLongest() {
        val before = habit(kind = HabitKind.ROUTINE)
        val after = HabitUtils.completeRoutineDay(before, time)

        assertEquals(HabitState.ACTIVE, after.state)
        assertEquals(4L * 24 * 60 * 60 * 1000, after.longestStreakMillis)
        assertEquals(before.streakStartEpochMillis, after.streakStartEpochMillis)
    }

    @Test
    fun shouldTriggerAlarmRequiresFullTimeAndActiveState() {
        assertTrue(HabitUtils.shouldTriggerAlarm(habit(alarmHour = 9, alarmMinute = 0)))
        assertFalse(HabitUtils.shouldTriggerAlarm(habit(alarmHour = null, alarmMinute = 0)))
        assertFalse(HabitUtils.shouldTriggerAlarm(habit(alarmHour = 9, alarmMinute = null)))
        assertFalse(
            HabitUtils.shouldTriggerAlarm(
                habit(state = HabitState.RELAPSED, alarmHour = 9, alarmMinute = 0)
            )
        )
    }

    @Test
    fun formatLongestStreakUsesLegacyMillisMath() {
        val dayMillis = 24L * 60 * 60 * 1000
        assertEquals(
            "3d longest clean",
            HabitUtils.formatLongestStreak(habit(longestMillis = 3 * dayMillis))
        )
        assertEquals(
            "3d longest streak",
            HabitUtils.formatLongestStreak(habit(kind = HabitKind.ROUTINE, longestMillis = 3 * dayMillis))
        )
    }
}
