package com.habitwork.app.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.domain.backup.BackupRunOutcome
import java.util.concurrent.TimeUnit

interface BackupWorkScheduler {
    fun schedulePending(userId: String, delayMillis: Long)
    fun scheduleDaily(userId: String)
    fun cancelPending(userId: String)
    fun cancelAll()
}

class WorkManagerBackupScheduler(context: Context) : BackupWorkScheduler {
    private val appContext = context.applicationContext
    private val workManager: WorkManager get() = WorkManager.getInstance(appContext)

    private fun networkConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    override fun schedulePending(userId: String, delayMillis: Long) {
        val request = OneTimeWorkRequestBuilder<BackupUploadWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .setConstraints(networkConstraints())
            .addTag(TAG_BACKUP)
            .build()
        workManager.enqueueUniqueWork(
            pendingName(userId),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    override fun scheduleDaily(userId: String) {
        val request = PeriodicWorkRequestBuilder<BackupUploadWorker>(24, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .setConstraints(networkConstraints())
            .addTag(TAG_BACKUP)
            .build()
        workManager.enqueueUniquePeriodicWork(
            dailyName(userId),
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    override fun cancelPending(userId: String) {
        workManager.cancelUniqueWork(pendingName(userId))
    }

    override fun cancelAll() {
        workManager.cancelAllWorkByTag(TAG_BACKUP)
    }

    private fun pendingName(userId: String) = "backup_pending_$userId"
    private fun dailyName(userId: String) = "backup_daily_$userId"

    companion object {
        const val TAG_BACKUP = "habitwork_backup"
        const val DEFAULT_PENDING_DELAY_MILLIS = 2 * 60 * 1000L
    }
}

class BackupUploadWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? HabitWorkApp ?: return Result.success()
        return when (app.container.backupRepository.runScheduledUpload()) {
            BackupRunOutcome.RETRY -> Result.retry()
            else -> Result.success()
        }
    }
}
