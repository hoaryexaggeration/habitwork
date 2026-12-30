package com.habitwork.app.domain.habit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MilestoneCelebrationTest {

    @Test
    fun noCelebrationWhenStreakDoesNotGrowOrIsLower() {
        assertNull(MilestoneCelebrationDetector.newlyReached(previousBestDays = 5, newBestDays = 5))
        assertNull(MilestoneCelebrationDetector.newlyReached(previousBestDays = 8, newBestDays = 7))
    }

    @Test
    fun noCelebrationWhenNoMilestoneIsCrossed() {
        assertNull(MilestoneCelebrationDetector.newlyReached(previousBestDays = 1, newBestDays = 6))
        assertNull(MilestoneCelebrationDetector.newlyReached(previousBestDays = 8, newBestDays = 20))
    }

    @Test
    fun crossingAMilestoneReturnsIt() {
        assertEquals(7, MilestoneCelebrationDetector.newlyReached(6, 7))
        assertEquals(21, MilestoneCelebrationDetector.newlyReached(20, 22))
        assertEquals(30, MilestoneCelebrationDetector.newlyReached(21, 30))
    }

    @Test
    fun crossingSeveralMilestonesReturnsTheHighestOne() {
        assertEquals(100, MilestoneCelebrationDetector.newlyReached(6, 120))
        assertEquals(365, MilestoneCelebrationDetector.newlyReached(0, 400))
    }
}
