package com.habitwork.app.domain.reminder

object VibrationPatterns {
    /** Returns a repeating waveform for the preset, or null when vibration is off. */
    fun pattern(preset: VibrationPreset): LongArray? = when (preset) {
        VibrationPreset.OFF -> null
        VibrationPreset.SHORT -> longArrayOf(0, 500, 500, 500)
        VibrationPreset.LONG -> longArrayOf(0, 1200, 1000)
        VibrationPreset.STRONG -> longArrayOf(0, 800, 200, 800, 200, 800, 800)
    }
}
