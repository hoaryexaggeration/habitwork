package com.habitwork.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackAnimationsTest {

    @Test
    fun confettiParticlesAreDeterministic() {
        val first = confettiParticles(count = 12, seed = 7L)
        val second = confettiParticles(count = 12, seed = 7L)
        assertEquals(first, second)
        assertEquals(12, first.size)
        assertTrue(confettiParticles(count = 0).isEmpty())
    }

    @Test
    fun confettiAlphaIsZeroAtStartAndEnd() {
        assertEquals(0f, confettiAlpha(0f), 0.0001f)
        assertEquals(0f, confettiAlpha(1f), 0.0001f)
        assertTrue(confettiAlpha(0.5f) > 0f)
        assertEquals(0f, confettiAlpha(2f), 0.0001f)
    }

    @Test
    fun confettiOffsetStartsAtOriginAndGrows() {
        val particle = confettiParticles(count = 1, seed = 1L).single()
        val start = confettiOffset(particle, 0f)
        assertEquals(0f, start.first, 0.0001f)
        assertEquals(0f, start.second, 0.0001f)
        val middle = confettiOffset(particle, 0.5f)
        val end = confettiOffset(particle, 1f)
        assertTrue(kotlin.math.abs(end.first) + kotlin.math.abs(end.second) >
            kotlin.math.abs(middle.first) + kotlin.math.abs(middle.second))
    }

    @Test
    fun successMessagesAreRecognized() {
        assertTrue(isSuccessFeedbackMessage("Journal entry saved"))
        assertTrue(isSuccessFeedbackMessage("Journal entry updated"))
        assertTrue(isSuccessFeedbackMessage("Journal exported"))
        assertTrue(isSuccessFeedbackMessage("Backup file exported."))
        assertTrue(isSuccessFeedbackMessage("Backup file restored. 12 records restored."))
        assertTrue(isSuccessFeedbackMessage("Cloud copy deleted."))
        assertFalse(isSuccessFeedbackMessage(null))
        assertFalse(isSuccessFeedbackMessage("Something went wrong"))
        assertFalse(isSuccessFeedbackMessage("Could not save the export file"))
        assertFalse(isSuccessFeedbackMessage("Session ended. Sign in again."))
    }
}
