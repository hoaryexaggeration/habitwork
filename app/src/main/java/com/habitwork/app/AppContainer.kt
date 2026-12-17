package com.habitwork.app

import android.content.Context
import com.habitwork.app.alarm.AndroidHabitAlarmScheduler
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.repository.ContactRepository as RoomContactRepository
import com.habitwork.app.data.repository.HabitHistoryRepository as RoomHabitHistoryRepository
import com.habitwork.app.data.repository.HabitRepository as RoomHabitRepository
import com.habitwork.app.data.repository.ReviewRepository as RoomReviewRepository
import com.habitwork.app.data.repository.TaskRepository as RoomTaskRepository
import com.habitwork.app.domain.alarm.HabitAlarmScheduler
import com.habitwork.app.domain.repository.ContactRepository
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReviewRepository
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.domain.usecase.habit.AddHabitUseCase
import com.habitwork.app.domain.usecase.habit.CompleteHabitDayUseCase
import com.habitwork.app.domain.usecase.habit.DeleteHabitUseCase
import com.habitwork.app.domain.usecase.habit.FreezeHabitDayUseCase
import com.habitwork.app.domain.usecase.habit.RefreshHabitStreakUseCase
import com.habitwork.app.domain.usecase.habit.RelapseHabitUseCase
import com.habitwork.app.domain.usecase.habit.RestartHabitUseCase
import com.habitwork.app.domain.usecase.habit.UndoHabitCompletionUseCase
import com.habitwork.app.domain.usecase.habit.UndoHabitFreezeUseCase
import com.habitwork.app.domain.usecase.habit.UpdateHabitScheduleUseCase
import com.habitwork.app.domain.usecase.habit.UpdateHabitUseCase

class AppContainer(
    context: Context,
    val database: AppDatabase,
    val timeProvider: TimeProvider = AppClock.provider
) {
    private val appContext = context.applicationContext

    val habitRepository: HabitRepository = RoomHabitRepository(database)
    val habitHistoryRepository: HabitHistoryRepository = RoomHabitHistoryRepository(database)
    val taskRepository: TaskRepository = RoomTaskRepository(database)
    val reviewRepository: ReviewRepository = RoomReviewRepository(database)
    val contactRepository: ContactRepository = RoomContactRepository(database)

    val alarmScheduler: HabitAlarmScheduler = AndroidHabitAlarmScheduler(appContext)

    val addHabitUseCase = AddHabitUseCase(habitRepository, habitHistoryRepository, alarmScheduler, timeProvider)
    val deleteHabitUseCase = DeleteHabitUseCase(habitRepository, alarmScheduler)
    val relapseHabitUseCase = RelapseHabitUseCase(habitRepository, habitHistoryRepository, alarmScheduler, timeProvider)
    val restartHabitUseCase = RestartHabitUseCase(habitRepository, habitHistoryRepository, alarmScheduler, timeProvider)
    val updateHabitUseCase = UpdateHabitUseCase(habitRepository, alarmScheduler)
    val completeHabitDayUseCase = CompleteHabitDayUseCase(habitRepository, habitHistoryRepository, timeProvider)
    val undoHabitCompletionUseCase = UndoHabitCompletionUseCase(habitHistoryRepository)
    val freezeHabitDayUseCase = FreezeHabitDayUseCase(habitRepository, habitHistoryRepository, timeProvider)
    val undoHabitFreezeUseCase = UndoHabitFreezeUseCase(habitHistoryRepository)
    val updateHabitScheduleUseCase = UpdateHabitScheduleUseCase(habitRepository, habitHistoryRepository, timeProvider)
    val refreshHabitStreakUseCase = RefreshHabitStreakUseCase(habitRepository, habitHistoryRepository, timeProvider)
}
