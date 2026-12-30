package com.habitwork.app.settings.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.habitwork.app.TestApplication
import com.habitwork.app.domain.journal.FakeJournalSettingsRepository
import com.habitwork.app.domain.reminder.QuietHoursSettings
import com.habitwork.app.domain.reminder.ReminderSettingsRepository
import com.habitwork.app.domain.repository.AppSettingsRepository
import com.habitwork.app.domain.settings.AppSettings
import com.habitwork.app.ui.theme.HabitWorkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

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
    fun settingsScreenShowsSectionsAndPersistsToggle() {
        val appSettings = FakeAppSettingsRepository()
        val journalSettings = FakeJournalSettingsRepository()
        val reminderSettings = FakeReminderSettingsRepository(
            QuietHoursSettings(
                enabled = false,
                startMinuteOfDay = 22 * 60,
                endMinuteOfDay = 7 * 60,
                silenceUrgent = false,
            )
        )
        val viewModel = SettingsViewModel(appSettings, journalSettings, reminderSettings)

        composeRule.setContent {
            HabitWorkTheme {
                SettingsScreen(onBack = {}, viewModel = viewModel)
            }
        }

        composeRule.onNodeWithText("Quiet hours").assertIsDisplayed()
        composeRule.onNodeWithText("Turn on quiet hours").assertIsDisplayed()

        // First toggle on the screen is quiet hours.
        composeRule.onAllNodes(isToggleable())[0].performClick()
        composeRule.waitForIdle()

        assertEquals(true, reminderSettings.settings.enabled)
        assertEquals(true, viewModel.state.value.quietHours.enabled)

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("Haptics"))
        composeRule.onNodeWithText("Haptics").assertIsDisplayed()
    }
}
