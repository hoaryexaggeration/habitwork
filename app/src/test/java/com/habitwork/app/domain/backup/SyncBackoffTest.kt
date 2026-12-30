package com.habitwork.app.domain.backup

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncBackoffTest {
    @Test
    fun delayDoublesAndCapsAtFiveMinutes() {
        assertEquals(15_000L, SyncBackoff.delayMillis(1))
        assertEquals(30_000L, SyncBackoff.delayMillis(2))
        assertEquals(60_000L, SyncBackoff.delayMillis(3))
        assertEquals(120_000L, SyncBackoff.delayMillis(4))
        assertEquals(240_000L, SyncBackoff.delayMillis(5))
        assertEquals(300_000L, SyncBackoff.delayMillis(6))
        assertEquals(300_000L, SyncBackoff.delayMillis(20))
        assertEquals(15_000L, SyncBackoff.delayMillis(0))
    }
}
