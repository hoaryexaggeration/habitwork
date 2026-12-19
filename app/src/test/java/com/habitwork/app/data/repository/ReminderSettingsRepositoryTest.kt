package com.habitwork.app.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.domain.reminder.QuietHoursSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class ReminderSettingsRepositoryTest {

    private lateinit var context: Context
    private lateinit var repository: SharedPreferencesReminderSettingsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("habitwork_reminder_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
        repository = SharedPreferencesReminderSettingsRepository(context)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences("habitwork_reminder_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun defaultsAreQuietHoursOffWithNightWindow() {
        val defaults = repository.get()
        assertFalse(defaults.enabled)
        assertEquals(22 * 60, defaults.startMinuteOfDay)
        assertEquals(7 * 60, defaults.endMinuteOfDay)
        assertFalse(defaults.silenceUrgent)
    }

    @Test
    fun settingsRoundTrip() {
        val settings = QuietHoursSettings(
            enabled = true,
            startMinuteOfDay = 13 * 60 + 30,
            endMinuteOfDay = 6 * 60 + 15,
            silenceUrgent = true,
        )
        repository.set(settings)
        assertEquals(settings, repository.get())
        assertEquals(settings, SharedPreferencesReminderSettingsRepository(context).get())
    }
}
