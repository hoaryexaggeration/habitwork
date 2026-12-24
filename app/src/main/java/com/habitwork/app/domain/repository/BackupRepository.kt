package com.habitwork.app.domain.repository

import com.habitwork.app.domain.backup.BackupLocalState
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.backup.BackupRestoreResult
import com.habitwork.app.domain.backup.BackupRunOutcome
import com.habitwork.app.domain.social.SocialSession
import kotlinx.coroutines.flow.StateFlow

interface BackupRepository {
    val session: StateFlow<SocialSession?>
    val localState: StateFlow<BackupLocalState?>

    fun refreshLocalState()
    fun localStateFor(userId: String): BackupLocalState
    fun setEnabled(userId: String, enabled: Boolean)

    suspend fun getCloudMetadata(): BackupMetadata?
    suspend fun localTableCounts(): Map<String, Int>
    suspend fun hasLocalData(): Boolean
    suspend fun uploadNow(forceOverwrite: Boolean = false): BackupMetadata
    suspend fun deleteCloudCopy()
    suspend fun restoreFromCloud(): BackupRestoreResult

    suspend fun markDirtyAndSchedule()
    suspend fun runScheduledUpload(): BackupRunOutcome
    fun cancelAutomaticUploads()
}
