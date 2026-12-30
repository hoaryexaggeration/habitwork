package com.habitwork.app.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.habitwork.app.domain.settings.AppSettings
import com.habitwork.app.ui.motion.LocalAppSettings

/** Actions that use haptic feedback. */
enum class HapticAction { TAP, CONFIRM, REJECT, TICK, LONG_PRESS, CELEBRATE }

/**
 * Decision helper. Haptics run only when the Settings haptics toggle is on
 * and the phone touch-sound setting is on.
 */
fun hapticsAllowed(settings: AppSettings, systemTouchSoundsEnabled: Boolean): Boolean =
    settings.hapticsEnabled && systemTouchSoundsEnabled

/** Maps an action to an Android haptic constant, with fallbacks for older APIs. */
@SuppressLint("InlinedApi")
fun hapticConstant(action: HapticAction, sdkInt: Int): Int = when (action) {
    HapticAction.TAP -> HapticFeedbackConstants.VIRTUAL_KEY
    HapticAction.CONFIRM ->
        if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.LONG_PRESS
    HapticAction.REJECT ->
        if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT
        else HapticFeedbackConstants.LONG_PRESS
    HapticAction.TICK -> HapticFeedbackConstants.CLOCK_TICK
    HapticAction.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
    HapticAction.CELEBRATE ->
        if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.LONG_PRESS
}

/** Reads the Android touch-sound setting. Default is on. */
fun systemTouchSoundsEnabled(context: Context): Boolean =
    Settings.System.getInt(
        context.contentResolver,
        Settings.System.SOUND_EFFECTS_ENABLED,
        1,
    ) != 0

/**
 * Shared haptic helper. All actions use [View.performHapticFeedback], which
 * needs no extra permission. Only [celebrate] adds a short vibration burst.
 */
class AppHaptics(
    private val view: View?,
    val enabled: Boolean,
    private val vibrator: Vibrator? = null,
) {
    fun tap() = perform(HapticAction.TAP)

    fun confirm() = perform(HapticAction.CONFIRM)

    fun reject() = perform(HapticAction.REJECT)

    fun tick() = perform(HapticAction.TICK)

    fun longPress() = perform(HapticAction.LONG_PRESS)

    fun celebrate() {
        perform(HapticAction.CELEBRATE)
        vibrateCelebration()
    }

    private fun perform(action: HapticAction) {
        if (!enabled) return
        view?.performHapticFeedback(hapticConstant(action, Build.VERSION.SDK_INT))
    }

    private fun vibrateCelebration() {
        if (!enabled) return
        val device = vibrator ?: return
        if (!device.hasVibrator()) return
        device.vibrate(
            VibrationEffect.createOneShot(
                CELEBRATION_BURST_MS,
                VibrationEffect.DEFAULT_AMPLITUDE,
            )
        )
    }

    companion object {
        const val CELEBRATION_BURST_MS = 60L
    }
}

/** Builds an [AppHaptics] from the current view, settings and phone touch sounds. */
@Composable
fun rememberAppHaptics(): AppHaptics {
    val view = LocalView.current
    val context = LocalContext.current
    val settings = LocalAppSettings.current
    val touchSounds = systemTouchSoundsEnabled(context)
    return remember(view, settings, touchSounds) {
        AppHaptics(
            view = view,
            enabled = hapticsAllowed(settings, touchSounds),
            vibrator = vibratorFor(context),
        )
    }
}

private fun vibratorFor(context: Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }
