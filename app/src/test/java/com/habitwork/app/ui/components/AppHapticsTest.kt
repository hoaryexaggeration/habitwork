package com.habitwork.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import com.habitwork.app.domain.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppHapticsTest {

    @Test
    fun hapticsNeedSettingsToggleAndSystemTouchSounds() {
        val on = AppSettings(hapticsEnabled = true)
        val off = AppSettings(hapticsEnabled = false)
        assertTrue(hapticsAllowed(on, systemTouchSoundsEnabled = true))
        assertFalse(hapticsAllowed(on, systemTouchSoundsEnabled = false))
        assertFalse(hapticsAllowed(off, systemTouchSoundsEnabled = true))
        assertFalse(hapticsAllowed(off, systemTouchSoundsEnabled = false))
    }

    @Test
    fun actionsMapToConstantsOnApi30AndNewer() {
        val sdk = Build.VERSION_CODES.R
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, hapticConstant(HapticAction.TAP, sdk))
        assertEquals(HapticFeedbackConstants.CONFIRM, hapticConstant(HapticAction.CONFIRM, sdk))
        assertEquals(HapticFeedbackConstants.REJECT, hapticConstant(HapticAction.REJECT, sdk))
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, hapticConstant(HapticAction.TICK, sdk))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, hapticConstant(HapticAction.LONG_PRESS, sdk))
        assertEquals(HapticFeedbackConstants.CONFIRM, hapticConstant(HapticAction.CELEBRATE, sdk))
    }

    @Test
    fun confirmAndRejectFallBackBelowApi30() {
        val sdk = Build.VERSION_CODES.Q
        assertEquals(HapticFeedbackConstants.LONG_PRESS, hapticConstant(HapticAction.CONFIRM, sdk))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, hapticConstant(HapticAction.REJECT, sdk))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, hapticConstant(HapticAction.CELEBRATE, sdk))
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, hapticConstant(HapticAction.TAP, sdk))
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, hapticConstant(HapticAction.TICK, sdk))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, hapticConstant(HapticAction.LONG_PRESS, sdk))
    }
}
