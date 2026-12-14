package com.habitwork.app

import android.app.Application
import androidx.room.Room
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.work.DailyWorker
import java.util.concurrent.TimeUnit

class HabitWorkApp : Application() {

    companion object {
        @Suppress("UNUSED_PARAMETER")
        var instance: HabitWorkApp? = null
            private set
    }

    private var database: AppDatabase? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        
        database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            AppDatabase.NAME
        ).build()
        
        // Schedule daily work
        scheduleDailyWork()
    }

    fun getDatabase(): AppDatabase {
        return database!!
    }
    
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