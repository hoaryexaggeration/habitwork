package com.habitwork.app.backup.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.habitwork.app.TestApplication
import com.habitwork.app.domain.backup.BackupMetadata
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
class RestoreScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun restorePromptRequiresTypingBeforeRestore() {
        val repository = TestBackupRepository().apply {
            setSession(TestBackupRepository.signedIn())
            localData = true
            metadata = BackupMetadata(
                revision = 5,
                schemaVersion = 1,
                appVersion = "1.0.1",
                sizeBytes = 2048,
                updatedAt = "2026-12-24T08:00:00Z",
                deviceLabel = "Old phone",
            )
        }
        val viewModel = RestoreViewModel(repository)

        composeRule.setContent {
            HabitWorkTheme {
                RestoreScreen(
                    onBack = {},
                    onOpenAccount = {},
                    onTurnOnBackup = {},
                    onDone = {},
                    viewModel = viewModel,
                )
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Replace and restore")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Device: Old phone").assertExists()
        composeRule.onNodeWithText("Replace and restore").assertIsNotEnabled()

        composeRule.onNode(hasSetTextAction()).performTextInput("RESTORE")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Replace and restore").assertIsEnabled().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Restore complete.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Restore complete.").assertExists()
        assertEquals(1, repository.restoreCalls)
    }
}
