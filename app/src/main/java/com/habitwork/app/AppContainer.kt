package com.habitwork.app

import android.content.Context
import com.habitwork.app.alarm.AndroidHabitAlarmScheduler
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.repository.ContactRepository as RoomContactRepository
import com.habitwork.app.data.repository.HabitRepository as RoomHabitRepository
import com.habitwork.app.data.repository.ReviewRepository as RoomReviewRepository
import com.habitwork.app.data.repository.TaskRepository as RoomTaskRepository
import com.habitwork.app.domain.alarm.HabitAlarmScheduler
import com.habitwork.app.domain.repository.ContactRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReviewRepository
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.domain.usecase.habit.AddHabitUseCase
import com.habitwork.app.domain.usecase.habit.DeleteHabitUseCase
import com.habitwork.app.domain.usecase.habit.RelapseHabitUseCase
import com.habitwork.app.domain.usecase.habit.RestartHabitUseCase
import com.habitwork.app.domain.usecase.habit.UpdateHabitUseCase

class AppContainer(
    context: Context,
    val database: AppDatabase,
    val timeProvider: TimeProvider = AppClock.provider
) {
    private val appContext = context.applicationContext

    val habitRepository: HabitRepository = RoomHabitRepository(database)
    val taskRepository: TaskRepository = RoomTaskRepository(database)
    val reviewRepository: ReviewRepository = RoomReviewRepository(database)
    val contactRepository: ContactRepository = RoomContactRepository(database)

    val alarmScheduler: HabitAlarmScheduler = AndroidHabitAlarmScheduler(appContext)

    val addHabitUseCase = AddHabitUseCase(habitRepository, alarmScheduler, timeProvider)
    val deleteHabitUseCase = DeleteHabitUseCase(habitRepository, alarmScheduler)
    val relapseHabitUseCase = RelapseHabitUseCase(habitRepository, alarmScheduler, timeProvider)
    val restartHabitUseCase = RestartHabitUseCase(habitRepository, alarmScheduler, timeProvider)
    val updateHabitUseCase = UpdateHabitUseCase(habitRepository, alarmScheduler)
}
