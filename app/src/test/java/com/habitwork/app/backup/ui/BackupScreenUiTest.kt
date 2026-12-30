package com.habitwork.app.backup.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.habitwork.app.TestApplication
import com.habitwork.app.domain.backup.BackupLocalState
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.ui.theme.HabitWorkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackupScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun backupStatusCardShowsPendingChangesAndCloudCopy() {
        val repository = TestBackupRepository().apply {
            setSession(TestBackupRepository.signedIn())
            setLocalState(BackupLocalState(
                userId = "u1",
                enabled = true,
                lastRevision = 3,
                lastBackupAtMillis = 1_766_000_000_000L,
                dirty = true,
            ))
            metadata = BackupMetadata(
                revision = 3,
                schemaVersion = 1,
                appVersion = "1.0.1",
                sizeBytes = 4096,
                updatedAt = "2026-12-24T08:00:00Z",
                deviceLabel = "Old phone",
            )
            pendingCount = 2
        }
        val viewModel = BackupViewModel(repository)

        composeRule.setContent {
            HabitWorkTheme {
                BackupScreen(
                    onBack = {},
                    onOpenAccount = {},
                    onOpenUpload = {},
                    onOpenRestore = {},
                    viewModel = viewModel,
                )
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("pending", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("2 changes pending — waiting to upload").assertIsDisplayed()
        composeRule.onNodeWithText("Cloud copy").assertIsDisplayed()
    }
}
