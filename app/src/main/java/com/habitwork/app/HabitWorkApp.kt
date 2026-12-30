package com.habitwork.app

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.work.DailyWorker
import com.habitwork.app.work.NudgeCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class HabitWorkApp : Application() {

    companion object {
        lateinit var instance: HabitWorkApp
            private set
    }

    val container: AppContainer by lazy {
        AppContainer(this, AppDatabase.getInstance(this))
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        instance = this
        scheduleDailyWork()
        NudgeCheckWorker.schedule(this)
        // Encrypt old plain text journal rows once, in the background.
        appScope.launch {
            runCatching { container.journalEncryptionMigrator.migrateIfNeeded() }
        }
    }

    fun getDatabase(): AppDatabase = container.database

    private fun scheduleDailyWork() {
        val workRequest = PeriodicWorkRequest.Builder(
            DailyWorker::class.java,
            24,
            TimeUnit.HOURS
        ).build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            DailyWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }
}
