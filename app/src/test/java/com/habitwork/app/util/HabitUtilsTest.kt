package com.habitwork.app.util

import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitState
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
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
    ) = HabitEntity(
        id = id,
        name = "Test",
        kind = kind,
        state = state,
        streakStartEpochMillis = startMillis,
        currentStreakMillis = startMillis,
        longestStreakMillis = longestMillis,
        relapseCount = relapseCount,
    )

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
