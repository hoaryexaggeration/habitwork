package com.habitwork.app.backup.ui

import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import com.habitwork.app.domain.backup.BackupLocalState
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.backup.BackupRestoreResult
import com.habitwork.app.domain.backup.BackupRunOutcome
import com.habitwork.app.domain.backup.SyncQueueState
import com.habitwork.app.domain.backup.SyncQueueStatus
import com.habitwork.app.domain.repository.BackupRepository
import com.habitwork.app.domain.social.SocialSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackupViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeBackupRepository : BackupRepository {
        val sessionFlow = MutableStateFlow<SocialSession?>(null)
        private val localFlow = MutableStateFlow<BackupLocalState?>(null)
        override val session: StateFlow<SocialSession?> = sessionFlow
        override val localState: StateFlow<BackupLocalState?> = localFlow

        var metadata: BackupMetadata? = null
        var uploadError: BackupException? = null
        var restoreError: BackupException? = null
        var deleteError: BackupException? = null
        var hasLocal = false
        var uploadCalls = 0
        var forceOverwriteFlags = mutableListOf<Boolean>()
        var restoreCalls = 0
        var deleteCalls = 0
        var enabledCalls = mutableListOf<Pair<String, Boolean>>()
        var counts = mapOf("habits" to 2, "tasks" to 1, "journal_entries" to 3)
        var restoreResult = BackupRestoreResult(
            revision = 3,
            counts = mapOf("habits" to 2, "tasks" to 1, "journal_entries" to 3),
        )
        var cancelCalls = 0
        var markDirtyCalls = 0

        private val states = mutableMapOf<String, BackupLocalState>()
        override fun refreshLocalState() {
            localFlow.value = sessionFlow.value?.let { localStateFor(it.userId) }
        }
        override fun localStateFor(userId: String): BackupLocalState =
            states[userId] ?: BackupLocalState(userId = userId)
        override fun setEnabled(userId: String, enabled: Boolean) {
            enabledCalls.add(userId to enabled)
            states[userId] = localStateFor(userId).copy(enabled = enabled)
            refreshLocalState()
        }
        override suspend fun getCloudMetadata(): BackupMetadata? = metadata
        override suspend fun localTableCounts(): Map<String, Int> = counts
        override suspend fun hasLocalData(): Boolean = hasLocal
        override suspend fun uploadNow(forceOverwrite: Boolean): BackupMetadata {
            uploadCalls += 1
            forceOverwriteFlags.add(forceOverwrite)
            uploadError?.let { throw it }
            val meta = BackupMetadata(
                revision = (metadata?.revision ?: 0) + 1,
                schemaVersion = 1,
                appVersion = "1.0.1",
                sizeBytes = 1234,
                updatedAt = "2026-12-23T12:00:00Z",
                deviceLabel = "Phone",
            )
            metadata = meta
            return meta
        }
        override suspend fun deleteCloudCopy() {
            deleteCalls += 1
            deleteError?.let { throw it }
            metadata = null
        }
        override suspend fun restoreFromCloud(): BackupRestoreResult {
            restoreCalls += 1
            restoreError?.let { throw it }
            return restoreResult
        }
        override suspend fun markDirtyAndSchedule() { markDirtyCalls += 1 }
        override suspend fun runScheduledUpload(): BackupRunOutcome = BackupRunOutcome.SUCCESS
        override fun cancelAutomaticUploads() { cancelCalls += 1 }
        var pendingCount = 0
        var queue: SyncQueueState? = null
        override suspend fun pendingOutboxCount(): Int = pendingCount
        override suspend fun syncQueueState(): SyncQueueState? = queue
        var exportBytes: ByteArray = ByteArray(0)
        var importCalls = 0
        override suspend fun exportSnapshot(): ByteArray = exportBytes
        override suspend fun importSnapshot(raw: ByteArray): BackupRestoreResult {
            importCalls += 1
            return restoreResult
        }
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
    fun signedOutStateMakesNoCloudCall() {
        val repo = FakeBackupRepository()
        val vm = BackupViewModel(repo)
        val state = vm.state.value
        assertFalse(state.signedIn)
        assertFalse(state.isLoading)
        assertNull(state.cloud)
    }

    @Test
    fun signedInLoadsCloudMetadataAndEnablesBackup() {
        val repo = FakeBackupRepository()
        repo.sessionFlow.value = signedIn()
        repo.metadata = BackupMetadata(2, 1, "1.0.1", 2048, "2026-12-23T12:00:00Z", "Old phone")
        val vm = BackupViewModel(repo)
        val state = vm.state.value
        assertTrue(state.signedIn)
        assertEquals("user_1", state.username)
        assertEquals(2, state.cloud?.revision)
        assertFalse(state.local?.enabled ?: true)

        vm.enableBackup()
        assertEquals(listOf("u1" to true), repo.enabledCalls)
        assertTrue(vm.state.value.local?.enabled ?: false)

        vm.disableBackup()
        assertEquals(listOf("u1" to true, "u1" to false), repo.enabledCalls)
        assertFalse(vm.state.value.local?.enabled ?: true)
    }

    @Test
    fun deleteCloudCopyClearsCloudAndShowsMessage() {
        val repo = FakeBackupRepository()
        repo.sessionFlow.value = signedIn()
        repo.metadata = BackupMetadata(2, 1, "1.0.1", 2048, "2026-12-23T12:00:00Z", null)
        val vm = BackupViewModel(repo)
        vm.deleteCloudCopy()
        assertEquals(1, repo.deleteCalls)
        assertNull(vm.state.value.cloud)
        assertEquals("Cloud copy deleted.", vm.state.value.message)
    }

    @Test
    fun uploadFlowSuccessAndErrorStates() {
        val repo = FakeBackupRepository()
        repo.sessionFlow.value = signedIn()
        val vm = BackupUploadViewModel(repo)
        vm.start()
        assertEquals(UploadPhase.DONE, vm.state.value.phase)
        assertEquals(1, vm.state.value.metadata?.revision)
        assertEquals(1, repo.uploadCalls)

        repo.uploadError = BackupException(BackupErrorKind.OFFLINE, "No internet. Connect and try again.")
        vm.start()
        assertEquals(UploadPhase.ERROR, vm.state.value.phase)
        assertEquals(BackupErrorKind.OFFLINE, vm.state.value.errorKind)
        vm.retry()
        assertEquals(UploadPhase.ERROR, vm.state.value.phase)

        repo.uploadError = BackupException(BackupErrorKind.CONFLICT, "The cloud copy is newer.")
        vm.start()
        assertEquals(BackupErrorKind.CONFLICT, vm.state.value.errorKind)
        assertTrue(vm.state.value.conflict)
        vm.overwriteCloud()
        assertTrue(repo.forceOverwriteFlags.last())
    }

    @Test
    fun backupStatusExposesPendingChangesAndRetryState() {
        val repo = FakeBackupRepository()
        repo.sessionFlow.value = signedIn()
        repo.metadata = BackupMetadata(2, 1, "1.0.1", 2048, "2026-12-23T12:00:00Z", "Phone")
        repo.setEnabled("u1", true)
        repo.pendingCount = 4
        repo.queue = SyncQueueState(
            userId = "u1",
            idempotencyKey = "key-1",
            baseRevision = 2,
            status = SyncQueueStatus.RETRY,
            attempts = 2,
            nextAttemptAtMillis = 123456L,
            createdAtMillis = 1L,
            updatedAtMillis = 2L,
        )
        val vm = BackupViewModel(repo)
        assertEquals(4, vm.state.value.pendingChanges)
        assertEquals(SyncQueueStatus.RETRY, vm.state.value.queueStatus)
        assertEquals(123456L, vm.state.value.queueRetryAtMillis)
        assertEquals(2, vm.state.value.queueAttempts)
        assertTrue(vm.state.value.local!!.enabled)
    }

    @Test
    fun restoreRequiresTypingWhenPhoneHasData() {
        val repo = FakeBackupRepository()
        repo.sessionFlow.value = signedIn()
        repo.metadata = BackupMetadata(2, 1, "1.0.1", 2048, "2026-12-23T12:00:00Z", "Phone")
        repo.hasLocal = true
        val vm = RestoreViewModel(repo)
        assertEquals(RestoreStep.CONFIRM, vm.state.value.step)
        assertTrue(vm.state.value.requiresTyping)
        assertFalse(vm.canConfirm())
        vm.restore()
        assertEquals(0, repo.restoreCalls)
        vm.onConfirmTextChange("RESTORE")
        assertTrue(vm.canConfirm())
        vm.restore()
        assertEquals(1, repo.restoreCalls)
        assertEquals(RestoreStep.DONE, vm.state.value.step)
        assertEquals(2, vm.state.value.counts["habits"])
    }

    @Test
    fun freshInstallRestoreDoesNotRequireTypingAndStaysOff() {
        val repo = FakeBackupRepository()
        repo.sessionFlow.value = signedIn()
        repo.metadata = BackupMetadata(2, 1, "1.0.1", 2048, "2026-12-23T12:00:00Z", null)
        repo.hasLocal = false
        val vm = RestoreViewModel(repo)
        assertEquals(RestoreStep.CONFIRM, vm.state.value.step)
        assertFalse(vm.state.value.requiresTyping)
        assertTrue(vm.canConfirm())
        vm.restore()
        assertEquals(RestoreStep.DONE, vm.state.value.step)
        assertFalse(repo.localStateFor("u1").enabled)
    }

    @Test
    fun restoreHandlesMissingBackupAndErrors() {
        val repo = FakeBackupRepository()
        repo.sessionFlow.value = signedIn()
        repo.metadata = null
        val vm = RestoreViewModel(repo)
        assertEquals(RestoreStep.ERROR, vm.state.value.step)
        assertEquals(BackupErrorKind.NOT_FOUND, vm.state.value.errorKind)
        assertEquals("No cloud backup found for this account.", vm.state.value.errorMessage)

        val repo2 = FakeBackupRepository()
        repo2.sessionFlow.value = signedIn()
        repo2.metadata = BackupMetadata(2, 1, "1.0.1", 2048, "2026-12-23T12:00:00Z", null)
        repo2.restoreError = BackupException(BackupErrorKind.INVALID, "This backup is damaged and cannot be restored. Nothing changed on this phone.")
        val vm2 = RestoreViewModel(repo2)
        vm2.restore()
        assertEquals(RestoreStep.ERROR, vm2.state.value.step)
        assertEquals(BackupErrorKind.INVALID, vm2.state.value.errorKind)
        assertTrue(vm2.state.value.errorMessage!!.contains("Nothing changed"))

        val repo3 = FakeBackupRepository()
        val vm3 = RestoreViewModel(repo3)
        assertEquals(RestoreStep.ERROR, vm3.state.value.step)
        assertTrue(vm3.state.value.signedOut)
        assertEquals("Sign in again to restore.", vm3.state.value.errorMessage)
    }
}
