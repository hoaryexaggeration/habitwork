package com.habitwork.app.profile.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.repository.BackupRepository
import com.habitwork.app.domain.repository.ContactRepository
import com.habitwork.app.domain.repository.FocusRepository
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.domain.social.SocialSession
import com.habitwork.app.ui.theme.HabitWorkTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileRestorePromptUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun defaultValue(type: Class<*>): Any? = when {
        type == java.lang.Boolean.TYPE -> false
        type == Integer.TYPE -> 0
        type == java.lang.Long.TYPE -> 0L
        type == Void.TYPE -> null
        Flow::class.java.isAssignableFrom(type) -> MutableStateFlow<List<Any>>(emptyList())
        List::class.java.isAssignableFrom(type) -> emptyList<Any>()
        else -> null
    }

    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T> proxy(crossinline handler: (String) -> Any?): T =
        Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java),
        ) { _, method, _ ->
            handler(method.name) ?: defaultValue(method.returnType)
        } as T

    private val timeProvider = object : TimeProvider {
        override fun nowInstant(): Instant = Instant.parse("2026-12-24T12:00:00Z")
        override fun zoneId() = ZoneOffset.UTC
    }

    private fun signedIn(id: String = "u1") = SocialSession(
        userId = id,
        email = "u@example.com",
        username = "user_1",
        displayName = "User One",
        accessToken = "a",
        refreshToken = "r",
    )

    @Test
    fun profileScreenShowsRestorePromptWhenCloudCopyExists() {
        val sessionFlow = MutableStateFlow<SocialSession?>(signedIn())
        val backup = TestBackupRepositoryForProfile().apply {
            metadata = BackupMetadata(
                revision = 3,
                schemaVersion = 1,
                appVersion = "1.0.1",
                sizeBytes = 4096,
                updatedAt = "2026-12-24T08:00:00Z",
                deviceLabel = "Old phone",
            )
            localEmpty = true
            setSessionForTest(signedIn())
        }
        val social = proxy<SocialRepository> { name ->
            if (name == "getSession") sessionFlow else null
        }
        val viewModel = ProfileViewModel(
            habitRepository = proxy<HabitRepository> { null },
            historyRepository = proxy<HabitHistoryRepository> { null },
            taskRepository = proxy<TaskRepository> { null },
            contactRepository = proxy<ContactRepository> { null },
            focusRepository = proxy<FocusRepository> { null },
            timeProvider = timeProvider,
            socialRepository = social,
            backupRepository = backup,
        )
        var restoreOpened = false

        composeRule.setContent {
            HabitWorkTheme {
                ProfileScreen(
                    onBack = {},
                    onAddAlly = {},
                    onManageAllies = {},
                    onOpenRestore = { restoreOpened = true },
                    viewModel = viewModel,
                )
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Cloud backup found"))
        composeRule.onNodeWithText("Cloud backup found").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Restore your progress"))
        composeRule.onNodeWithText("Restore your progress").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(restoreOpened)
    }

    private class TestBackupRepositoryForProfile : BackupRepository {
        private val sessionFlow = MutableStateFlow<SocialSession?>(null)
        private val localFlow = MutableStateFlow<com.habitwork.app.domain.backup.BackupLocalState?>(null)
        var metadata: BackupMetadata? = null
        var localEmpty = true

        fun setSessionForTest(value: SocialSession) {
            sessionFlow.value = value
        }

        override val session: kotlinx.coroutines.flow.StateFlow<SocialSession?> get() = sessionFlow
        override val localState: kotlinx.coroutines.flow.StateFlow<com.habitwork.app.domain.backup.BackupLocalState?> get() = localFlow
        override fun refreshLocalState() {}
        override fun localStateFor(userId: String) = com.habitwork.app.domain.backup.BackupLocalState(userId)
        override fun setEnabled(userId: String, enabled: Boolean) {}
        override suspend fun getCloudMetadata(): BackupMetadata? = metadata
        override suspend fun localTableCounts(): Map<String, Int> = emptyMap()
        override suspend fun hasLocalData(): Boolean = !localEmpty
        override suspend fun uploadNow(forceOverwrite: Boolean): BackupMetadata = metadata!!
        override suspend fun deleteCloudCopy() {}
        override suspend fun restoreFromCloud() = com.habitwork.app.domain.backup.BackupRestoreResult(1, emptyMap())
        override suspend fun markDirtyAndSchedule() {}
        override suspend fun runScheduledUpload() = com.habitwork.app.domain.backup.BackupRunOutcome.SUCCESS
        override fun cancelAutomaticUploads() {}
        override suspend fun pendingOutboxCount() = 0
        override suspend fun syncQueueState() = null
        override suspend fun exportSnapshot(): ByteArray = ByteArray(0)
        override suspend fun importSnapshot(raw: ByteArray) = com.habitwork.app.domain.backup.BackupRestoreResult(1, emptyMap())
    }
}
