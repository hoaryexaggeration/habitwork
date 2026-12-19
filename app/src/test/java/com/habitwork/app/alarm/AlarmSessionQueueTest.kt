package com.habitwork.app.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmSessionQueueTest {

    private fun session(id: Long, name: String = "Habit $id") =
        AlarmSession(reminderId = id, habitName = name, soundUri = null, vibrationName = "SHORT")

    @Test
    fun newestUrgentReminderBecomesActiveAndEarlierSessionStaysQueued() {
        val queue = AlarmSessionQueue()
        queue.add(session(1))
        queue.add(session(2))

        assertEquals(2L, queue.activeReminderId)
        assertEquals(2, queue.size)
        assertEquals(listOf(1L, 2L), queue.sessions().map { it.reminderId })
    }

    @Test
    fun stoppingQueuedReminderDoesNotChangeActiveSession() {
        val queue = AlarmSessionQueue()
        queue.add(session(1))
        queue.add(session(2))

        val result = queue.remove(1)

        assertTrue(result.removed != null)
        assertFalse(result.wasActive)
        assertEquals(2L, result.newActive?.reminderId)
        assertEquals(2L, queue.activeReminderId)
    }

    @Test
    fun stoppingActiveReminderPromotesNewestRemainingSession() {
        val queue = AlarmSessionQueue()
        queue.add(session(1))
        queue.add(session(2))
        queue.add(session(3))

        val result = queue.remove(3)

        assertTrue(result.wasActive)
        assertEquals(2L, result.newActive?.reminderId)
        assertEquals(2L, queue.activeReminderId)
        assertEquals(listOf(1L, 2L), queue.sessions().map { it.reminderId })
    }

    @Test
    fun stoppingLastReminderLeavesQueueEmpty() {
        val queue = AlarmSessionQueue()
        queue.add(session(1))

        val result = queue.remove(1)

        assertTrue(result.wasActive)
        assertNull(result.newActive)
        assertTrue(queue.isEmpty())
        assertNull(queue.activeReminderId)
    }

    @Test
    fun repeatedDeliveryForSameReminderUpdatesSessionWithoutDuplicate() {
        val queue = AlarmSessionQueue()
        queue.add(session(1, name = "First"))
        val previous = queue.add(session(1, name = "Updated"))

        assertNull(previous)
        assertEquals(1, queue.size)
        assertEquals("Updated", queue.activeSession()?.habitName)
    }

    @Test
    fun stoppingUnknownReminderLeavesActiveSessionUnchanged() {
        val queue = AlarmSessionQueue()
        queue.add(session(1))

        val result = queue.remove(99)

        assertNull(result.removed)
        assertFalse(result.wasActive)
        assertEquals(1L, queue.activeReminderId)
        assertEquals(1, queue.size)
    }
}
