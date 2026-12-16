package com.habitwork.app

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.work.DailyWorker
import java.util.concurrent.TimeUnit

class HabitWorkApp : Application() {

    companion object {
        lateinit var instance: HabitWorkApp
            private set
    }

    val container: AppContainer by lazy {
        AppContainer(this, AppDatabase.getInstance(this))
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        scheduleDailyWork()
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
