package com.habitwork.app.domain.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementCalculatorTest {

    @Test
    fun emptyFactsLeaveEveryAchievementLocked() {
        val achievements = AchievementCalculator.evaluate(AchievementFacts())
        assertEquals(AchievementCalculator.TOTAL_COUNT, achievements.size)
        assertTrue(achievements.none { it.achieved })
        assertTrue(achievements.all { it.current == 0 })
        assertTrue(achievements.all { it.progress == 0f })
        assertEquals(AchievementCalculator.TOTAL_COUNT, achievements.map { it.id }.toSet().size)
    }

    @Test
    fun achievementsUnlockFromRealCountsOnly() {
        val achievements = AchievementCalculator.evaluate(
            AchievementFacts(
                habitCheckIns = 1,
                bestStreakDays = 30,
                completedTasks = 25,
                completedFocusSessions = 1,
                focusMinutes = 300,
                completedReviews = 7,
                journalEntries = 10,
            )
        ).associateBy { it.id }

        val expectedUnlocked = setOf(
            "habit_first_checkin",
            "streak_7",
            "streak_30",
            "task_first",
            "task_25",
            "focus_first",
            "focus_5_hours",
            "review_first",
            "review_7",
            "journal_first",
            "journal_10",
        )
        assertEquals(expectedUnlocked, achievements.filterValues { it.achieved }.keys)
        assertFalse(achievements.getValue("streak_100").achieved)
        assertFalse(achievements.getValue("task_100").achieved)
        assertFalse(achievements.getValue("focus_10_hours").achieved)
    }

    @Test
    fun progressCapsAtOneAndUsesClampedLabel() {
        val achievement = AchievementCalculator.evaluate(
            AchievementFacts(bestStreakDays = 250)
        ).first { it.id == "streak_100" }
        assertTrue(achievement.achieved)
        assertEquals(1f, achievement.progress, 0f)
        assertEquals("100/100 days", achievement.progressLabel)
        assertEquals(250, achievement.current)
    }

    @Test
    fun evidenceShowsRealCountsWithoutDates() {
        val achievement = AchievementCalculator.evaluate(
            AchievementFacts(completedTasks = 3)
        ).first { it.id == "task_25" }
        assertFalse(achievement.achieved)
        assertEquals("Completed tasks on record: 3", achievement.evidence)
        assertEquals("3/25 tasks", achievement.progressLabel)
        assertFalse(achievement.evidence.contains("202"))
    }

    @Test
    fun negativeFactsAreClampedToZero() {
        val achievements = AchievementCalculator.evaluate(
            AchievementFacts(
                habitCheckIns = -2,
                bestStreakDays = -1,
                completedTasks = -5,
                focusMinutes = -100,
                completedReviews = -1,
                journalEntries = -1,
            )
        )
        assertTrue(achievements.all { !it.achieved })
        assertTrue(achievements.all { it.current == 0 })
    }

    @Test
    fun everyCategoryHasAtLeastTwoAchievements() {
        val achievements = AchievementCalculator.evaluate(AchievementFacts())
        AchievementCategory.values().forEach { category ->
            assertTrue(
                "Category $category has fewer than two achievements",
                achievements.count { it.category == category } >= 2
            )
        }
    }

    @Test
    fun labelsArePresentForEveryFormula() {
        val labels = listOf(
            AnalyticsLabels.MOOD_AVERAGE,
            AnalyticsLabels.HABIT_COMPLETION_RATE,
            AnalyticsLabels.STREAK_TREND,
            AnalyticsLabels.TASK_THROUGHPUT,
            AnalyticsLabels.FOCUS_TOTAL,
            AnalyticsLabels.ACHIEVEMENTS,
            AnalyticsLabels.EMPTY_HISTORY,
        )
        assertTrue(labels.all { it.isNotBlank() })
    }
}
