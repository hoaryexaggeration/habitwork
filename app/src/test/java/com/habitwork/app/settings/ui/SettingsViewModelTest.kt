package com.habitwork.app.settings.ui

import com.habitwork.app.domain.journal.FakeJournalSettingsRepository
import com.habitwork.app.domain.reminder.QuietHoursSettings
import com.habitwork.app.domain.reminder.ReminderSettingsRepository
import com.habitwork.app.domain.reminder.summaryLabel
import com.habitwork.app.domain.repository.AppSettingsRepository
import com.habitwork.app.domain.settings.AppSettings
import com.habitwork.app.domain.settings.ReduceMotionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModelTest {

    private class FakeAppSettingsRepository(
        var settings: AppSettings = AppSettings(),
    ) : AppSettingsRepository {
        override fun get(): AppSettings = settings
        override fun set(settings: AppSettings) {
            this.settings = settings
        }
    }

    private class FakeReminderSettingsRepository(
        var settings: QuietHoursSettings = QuietHoursSettings(),
    ) : ReminderSettingsRepository {
        override fun get(): QuietHoursSettings = settings
        override fun set(settings: QuietHoursSettings) {
            this.settings = settings
        }
    }

    @Test
    fun loadsSavedSettings() {
        val appSettings = FakeAppSettingsRepository(
            AppSettings(
                hapticsEnabled = false,
                reduceMotion = ReduceMotionMode.ALWAYS_REDUCE,
            )
        )
        val journalSettings = FakeJournalSettingsRepository(previewsHiddenValue = false)
        val quiet = QuietHoursSettings(
            enabled = true,
            startMinuteOfDay = 21 * 60 + 30,
            endMinuteOfDay = 6 * 60 + 15,
            silenceUrgent = true,
        )
        val reminderSettings = FakeReminderSettingsRepository(quiet)

        val viewModel = SettingsViewModel(appSettings, journalSettings, reminderSettings)

        val state = viewModel.state.value
        assertFalse(state.hapticsEnabled)
        assertEquals(ReduceMotionMode.ALWAYS_REDUCE, state.reduceMotion)
        assertFalse(state.journalPreviewsHidden)
        assertEquals(quiet, state.quietHours)
    }

    @Test
    fun updatesStateAndPersistsAcrossReload() {
        val appSettings = FakeAppSettingsRepository()
        val journalSettings = FakeJournalSettingsRepository()
        val reminderSettings = FakeReminderSettingsRepository()
        val viewModel = SettingsViewModel(appSettings, journalSettings, reminderSettings)

        assertTrue(viewModel.state.value.hapticsEnabled)
        assertEquals(ReduceMotionMode.FOLLOW_SYSTEM, viewModel.state.value.reduceMotion)
        assertTrue(viewModel.state.value.journalPreviewsHidden)

        viewModel.setHapticsEnabled(false)
        viewModel.setReduceMotion(ReduceMotionMode.ALWAYS_REDUCE)
        viewModel.setJournalPreviewsHidden(false)
        val quiet = QuietHoursSettings(
            enabled = true,
            startMinuteOfDay = 23 * 60,
            endMinuteOfDay = 8 * 60,
            silenceUrgent = true,
        )
        viewModel.saveQuietHours(quiet)

        assertFalse(appSettings.settings.hapticsEnabled)
        assertEquals(ReduceMotionMode.ALWAYS_REDUCE, appSettings.settings.reduceMotion)
        assertFalse(journalSettings.previewsHiddenValue)
        assertEquals(quiet, reminderSettings.settings)

        val reloaded = SettingsViewModel(appSettings, journalSettings, reminderSettings)
        assertFalse(reloaded.state.value.hapticsEnabled)
        assertEquals(ReduceMotionMode.ALWAYS_REDUCE, reloaded.state.value.reduceMotion)
        assertFalse(reloaded.state.value.journalPreviewsHidden)
        assertEquals(quiet, reloaded.state.value.quietHours)
    }

    @Test
    fun quietHoursSummaryLabelCoversOffAndWindow() {
        assertEquals("Quiet hours off", QuietHoursSettings().summaryLabel())
        val quiet = QuietHoursSettings(
            enabled = true,
            startMinuteOfDay = 22 * 60,
            endMinuteOfDay = 7 * 60,
        )
        assertEquals("Quiet hours 22:00–07:00", quiet.summaryLabel())
    }
}
