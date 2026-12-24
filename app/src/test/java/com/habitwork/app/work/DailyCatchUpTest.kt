package com.habitwork.app.work

import org.junit.Assert.assertEquals
import org.junit.Test

class DailyCatchUpTest {

    @Test
    fun firstRunProcessesYesterdayOnly() {
        val days = DailyCatchUp.daysToProcess(null, "2026-12-24")
        assertEquals(listOf("2026-12-23"), days)
    }

    @Test
    fun walksAllMissedDays() {
        val days = DailyCatchUp.daysToProcess("2026-12-20", "2026-12-24")
        assertEquals(
            listOf("2026-12-21", "2026-12-22", "2026-12-23"),
            days
        )
    }

    @Test
    fun alreadyProcessedReturnsEmpty() {
        val days = DailyCatchUp.daysToProcess("2026-12-23", "2026-12-24")
        assertEquals(emptyList<String>(), days)
    }

    @Test
    fun capsBackfillAtThirtyDays() {
        val days = DailyCatchUp.daysToProcess("2026-01-01", "2026-12-24")
        assertEquals(DailyCatchUp.MAX_BACKFILL_DAYS, days.size)
        assertEquals("2026-11-24", days.first())
        assertEquals("2026-12-23", days.last())
    }
}