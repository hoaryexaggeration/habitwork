package com.habitwork.app.streaks.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.habitwork.app.TestApplication
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.review.ui.JournalDeleteConfirmDialog
import com.habitwork.app.ui.theme.HabitWorkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HabitDialogsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun checkInDialogCallsCheckInForToday() {
        val today = LocalDate.of(2026, 12, 24)
        val habit = HabitEntity(
            id = 1L,
            name = "Read daily",
            kind = HabitKind.ROUTINE,
            state = HabitState.ACTIVE,
            streakStartEpochMillis = 1_766_000_000_000L,
        )
        val detail = HabitWithStreak(
            habit = habit,
            currentStreakDays = 3,
            longestStreakDays = 5,
            formattedStreak = "3",
            formattedLongestStreak = "5",
            today = today,
            todayStatus = null,
            completedToday = false,
            todayScheduled = true,
        )
        var checkedInDate: LocalDate? = null

        composeRule.setContent {
            HabitWorkTheme {
                HabitDetailDialog(
                    habit = detail,
                    onDismiss = {},
                    onCheckIn = { checkedInDate = it },
                    onUndo = {},
                    onRelapse = {},
                    onRestart = {},
                    onShowHistory = {},
                    onShowSchedule = {},
                    onShowStats = {},
                    onShowReminders = {},
                    onEdit = {},
                    onArchive = {},
                )
            }
        }

        composeRule.onNodeWithText("Check in today").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(today, checkedInDate)
    }

    @Test
    fun archiveDialogExplainsHistoryAndCallsConfirmOrDismiss() {
        var confirmed = false
        var dismissed = false

        composeRule.setContent {
            HabitWorkTheme {
                ArchiveHabitConfirmDialog(
                    habitName = "Read daily",
                    onConfirm = { confirmed = true },
                    onDismiss = { dismissed = true },
                )
            }
        }

        composeRule.onNodeWithText("Archive habit?").assertIsDisplayed()
        composeRule.onNodeWithText("Read daily", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Archive").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(confirmed)
        assertFalse(dismissed)
    }

    @Test
    fun archiveDialogCancelCallsDismiss() {
        var dismissed = false

        composeRule.setContent {
            HabitWorkTheme {
                ArchiveHabitConfirmDialog(
                    habitName = "Read daily",
                    onConfirm = {},
                    onDismiss = { dismissed = true },
                )
            }
        }

        composeRule.onNodeWithText("Cancel").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun deleteDialogWarnsPermanentlyAndCallsConfirm() {
        var confirmed = false

        composeRule.setContent {
            HabitWorkTheme {
                DeleteHabitConfirmDialog(
                    habitName = "Read daily",
                    onConfirm = { confirmed = true },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Delete permanently?").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Read daily and all of its history are removed. This cannot be undone."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Delete forever").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(confirmed)
    }

    @Test
    fun journalDeleteDialogShowsEntryTitleAndCallsConfirm() {
        var confirmed = false

        composeRule.setContent {
            HabitWorkTheme {
                JournalDeleteConfirmDialog(
                    entryTitle = "Morning notes",
                    onConfirm = { confirmed = true },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Delete journal entry?").assertIsDisplayed()
        composeRule.onNodeWithText("Morning notes", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(confirmed)
    }
}
