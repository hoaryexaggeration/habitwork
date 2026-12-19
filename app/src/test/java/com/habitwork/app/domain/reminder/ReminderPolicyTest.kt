package com.habitwork.app.domain.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class ReminderPolicyTest {

    private val dayWindow = QuietHoursSettings(
        enabled = true,
        startMinuteOfDay = 12 * 60,
        endMinuteOfDay = 14 * 60,
    )
    private val nightWindow = QuietHoursSettings(
        enabled = true,
        startMinuteOfDay = 22 * 60,
        endMinuteOfDay = 7 * 60,
    )

    @Test
    fun disabledQuietHoursNeverQuiet() {
        val off = QuietHoursSettings(enabled = false)
        assertFalse(QuietHoursPolicy.isQuiet(LocalTime.of(23, 0), off))
        assertFalse(QuietHoursPolicy.isQuiet(LocalTime.of(3, 0), off))
    }

    @Test
    fun dayWindowBoundaries() {
        assertFalse(QuietHoursPolicy.isQuiet(LocalTime.of(11, 59), dayWindow))
        assertTrue(QuietHoursPolicy.isQuiet(LocalTime.of(12, 0), dayWindow))
        assertTrue(QuietHoursPolicy.isQuiet(LocalTime.of(13, 59), dayWindow))
        assertFalse(QuietHoursPolicy.isQuiet(LocalTime.of(14, 0), dayWindow))
    }

    @Test
    fun overnightWindowBoundaries() {
        assertFalse(QuietHoursPolicy.isQuiet(LocalTime.of(21, 59), nightWindow))
        assertTrue(QuietHoursPolicy.isQuiet(LocalTime.of(22, 0), nightWindow))
        assertTrue(QuietHoursPolicy.isQuiet(LocalTime.of(0, 0), nightWindow))
        assertTrue(QuietHoursPolicy.isQuiet(LocalTime.of(6, 59), nightWindow))
        assertFalse(QuietHoursPolicy.isQuiet(LocalTime.of(7, 0), nightWindow))
    }

    @Test
    fun equalStartAndEndIsNotQuiet() {
        val same = QuietHoursSettings(enabled = true, startMinuteOfDay = 600, endMinuteOfDay = 600)
        assertFalse(QuietHoursPolicy.isQuiet(LocalTime.of(10, 0), same))
    }

    private fun reminder(type: ReminderType) = HabitReminder(
        habitId = 1L,
        hour = 8,
        minute = 0,
        type = type,
    )

    @Test
    fun deliveryModeDecisionTable() {
        val quietTime = LocalTime.of(23, 0)
        val dayTime = LocalTime.of(9, 0)
        val urgent = reminder(ReminderType.URGENT)
        val info = reminder(ReminderType.INFORMATIONAL)

        assertEquals(
            ReminderDeliveryMode.URGENT_RING,
            ReminderDeliveryPolicy.mode(urgent, nightWindow, dayTime),
        )
        assertEquals(
            ReminderDeliveryMode.URGENT_RING,
            ReminderDeliveryPolicy.mode(urgent, nightWindow, quietTime),
        )
        assertEquals(
            ReminderDeliveryMode.URGENT_SILENT,
            ReminderDeliveryPolicy.mode(
                urgent,
                nightWindow.copy(silenceUrgent = true),
                quietTime,
            ),
        )
        assertEquals(
            ReminderDeliveryMode.INFORMATIONAL_NORMAL,
            ReminderDeliveryPolicy.mode(info, nightWindow, dayTime),
        )
        assertEquals(
            ReminderDeliveryMode.INFORMATIONAL_SILENT,
            ReminderDeliveryPolicy.mode(info, nightWindow, quietTime),
        )
    }

    @Test
    fun vibrationPresetPatterns() {
        assertNull(VibrationPatterns.pattern(VibrationPreset.OFF))
        VibrationPreset.values().filter { it != VibrationPreset.OFF }.forEach { preset ->
            val pattern = VibrationPatterns.pattern(preset)
            assertTrue(pattern != null && pattern.isNotEmpty())
            assertTrue(pattern!!.all { it >= 0L })
            assertTrue(pattern.any { it > 0L })
        }
        assertEquals(listOf(0L, 1200L, 1000L), VibrationPatterns.pattern(VibrationPreset.LONG)!!.toList())
    }

    @Test
    fun reminderModelValidationAndDefaults() {
        val default = HabitReminder(habitId = 1L, hour = 8, minute = 0)
        assertEquals(10, default.snoozeMinutes)
        assertEquals(ReminderType.URGENT, default.type)
        assertEquals(VibrationPreset.SHORT, default.vibration)
        assertTrue(default.isDaily)
        assertNull(default.soundUri)

        assertThrows(IllegalArgumentException::class.java) {
            HabitReminder(habitId = 1L, hour = 24, minute = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            HabitReminder(habitId = 1L, hour = 8, minute = 60)
        }
        assertThrows(IllegalArgumentException::class.java) {
            HabitReminder(habitId = 1L, hour = 8, minute = 0, snoozeMinutes = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            HabitReminder(habitId = 1L, hour = 8, minute = 0, snoozeMinutes = 241)
        }
        assertThrows(IllegalArgumentException::class.java) {
            HabitReminder(habitId = 1L, hour = 8, minute = 0, soundUri = "  ")
        }
    }
}
