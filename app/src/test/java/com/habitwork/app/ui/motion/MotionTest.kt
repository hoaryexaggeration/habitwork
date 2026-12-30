package com.habitwork.app.ui.motion

import com.habitwork.app.domain.settings.ReduceMotionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {

    @Test
    fun followSystemUsesAnimatorScale() {
        assertFalse(shouldReduceMotion(ReduceMotionMode.FOLLOW_SYSTEM, 1f))
        assertFalse(shouldReduceMotion(ReduceMotionMode.FOLLOW_SYSTEM, 0.5f))
        assertTrue(shouldReduceMotion(ReduceMotionMode.FOLLOW_SYSTEM, 0f))
    }

    @Test
    fun alwaysReduceIgnoresSystemScale() {
        assertTrue(shouldReduceMotion(ReduceMotionMode.ALWAYS_REDUCE, 1f))
        assertTrue(shouldReduceMotion(ReduceMotionMode.ALWAYS_REDUCE, 0f))
    }

    @Test
    fun negativeScaleCountsAsReduced() {
        assertTrue(shouldReduceMotion(ReduceMotionMode.FOLLOW_SYSTEM, -1f))
    }

    @Test
    fun tokensExposeSharedTimingsAndSpecs() {
        assertEquals(120, Motion.FastMillis)
        assertEquals(220, Motion.NormalMillis)
        assertEquals(360, Motion.SlowMillis)
        assertEquals(900, Motion.CelebrationMillis)
        assertEquals(Motion.NormalMillis, Motion.enterTween<Float>().durationMillis)
        assertEquals(Motion.FastMillis, Motion.exitTween<Float>().durationMillis)
        assertEquals(Motion.CelebrationMillis, Motion.celebrationTween<Float>().durationMillis)
        assertEquals(0.7f, Motion.snappySpring<Float>().dampingRatio)
        assertEquals(0.35f, Motion.bouncySpring<Float>().dampingRatio)
        assertEquals(1f, Motion.gentleSpring<Float>().dampingRatio)
    }
}
