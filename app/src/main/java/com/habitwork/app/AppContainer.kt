package com.habitwork.app

import android.content.Context
import android.os.Build
import androidx.room.InvalidationTracker
import com.habitwork.app.alarm.AndroidReminderScheduler
import com.habitwork.app.alarm.BootReceiver
import com.habitwork.app.alarm.AndroidCalendarReminderScheduler
import com.habitwork.app.alarm.AndroidFocusTimerScheduler
import com.habitwork.app.alarm.AndroidTaskReminderScheduler
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.ElapsedRealtimeProvider
import com.habitwork.app.core.time.SystemElapsedRealtimeProvider
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.repository.ContactRepository as RoomContactRepository
import com.habitwork.app.data.repository.HabitHistoryRepository as RoomHabitHistoryRepository
import com.habitwork.app.data.repository.HabitRepository as RoomHabitRepository
import com.habitwork.app.data.repository.ReminderRepository as RoomReminderRepository
import com.habitwork.app.data.repository.ReviewRepository as RoomReviewRepository
import com.habitwork.app.data.repository.SharedPreferencesAppSettingsRepository
import com.habitwork.app.data.repository.SharedPreferencesReminderSettingsRepository
import com.habitwork.app.data.repository.TaskRepository as RoomTaskRepository
import com.habitwork.app.data.repository.RoomCalendarRepository
import com.habitwork.app.data.repository.RoomFocusPresetRepository
import com.habitwork.app.data.repository.RoomFocusRepository
import com.habitwork.app.data.repository.JournalEncryptionMigrator
import com.habitwork.app.data.repository.NudgeNotificationStore
import com.habitwork.app.data.repository.RoomJournalRepository
import com.habitwork.app.data.security.KeystoreJournalCipher
import com.habitwork.app.data.backup.BackupApi
import com.habitwork.app.data.backup.BackupPayloadCodec
import com.habitwork.app.data.backup.BackupPreferences
import com.habitwork.app.data.backup.RoomBackupDataSource
import com.habitwork.app.work.WorkManagerBackupScheduler
import com.habitwork.app.data.remote.KeystoreTokenStore
import com.habitwork.app.data.remote.RemoteSocialRepository
import com.habitwork.app.data.remote.SocialApiClient
import com.habitwork.app.data.remote.TokenStore
import com.habitwork.app.data.repository.RemoteBackupRepository
import com.habitwork.app.domain.repository.AppSettingsRepository
import com.habitwork.app.domain.repository.BackupRepository
import com.habitwork.app.data.repository.SharedPreferencesJournalSettingsRepository
import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.reminder.ReminderScheduler
import com.habitwork.app.domain.reminder.ReminderSettingsRepository
import com.habitwork.app.domain.calendar.CalendarReminderScheduler
import com.habitwork.app.domain.focus.FocusTimerScheduler
import com.habitwork.app.domain.task.TaskReminderScheduler
import com.habitwork.app.domain.repository.CalendarRepository
import com.habitwork.app.domain.repository.ContactRepository
import com.habitwork.app.domain.repository.FocusPresetRepository
import com.habitwork.app.domain.repository.FocusRepository
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.journal.JournalCipher
import com.habitwork.app.domain.repository.JournalRepository
import com.habitwork.app.domain.repository.JournalSettingsRepository
import com.habitwork.app.domain.repository.ReminderRepository
import com.habitwork.app.domain.repository.ReviewRepository
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.domain.usecase.habit.AddHabitUseCase
import com.habitwork.app.domain.usecase.habit.ArchiveHabitUseCase
import com.habitwork.app.domain.usecase.habit.CompleteHabitDayUseCase
import com.habitwork.app.domain.usecase.habit.DeleteHabitUseCase
import com.habitwork.app.domain.usecase.habit.FreezeHabitDayUseCase
import com.habitwork.app.domain.usecase.habit.RefreshHabitStreakUseCase
import com.habitwork.app.domain.usecase.habit.RelapseHabitUseCase
import com.habitwork.app.domain.usecase.habit.RestartHabitUseCase
import com.habitwork.app.domain.usecase.habit.RestoreHabitUseCase
import com.habitwork.app.domain.usecase.habit.UndoHabitCompletionUseCase
import com.habitwork.app.domain.usecase.habit.UndoHabitFreezeUseCase
import com.habitwork.app.domain.usecase.habit.UpdateHabitScheduleUseCase
import com.habitwork.app.domain.usecase.habit.UpdateHabitUseCase
import com.habitwork.app.domain.usecase.reminder.AddReminderUseCase
import com.habitwork.app.domain.usecase.reminder.DeleteReminderUseCase
import com.habitwork.app.domain.usecase.reminder.ToggleReminderUseCase
import com.habitwork.app.domain.usecase.reminder.UpdateReminderUseCase
import com.habitwork.app.domain.usecase.task.AddSubtaskUseCase
import com.habitwork.app.domain.usecase.task.ArchiveTaskUseCase
import com.habitwork.app.domain.usecase.task.CompleteTaskUseCase
import com.habitwork.app.domain.usecase.task.CreateTaskListUseCase
import com.habitwork.app.domain.usecase.task.CreateTaskUseCase
import com.habitwork.app.domain.usecase.task.DeferTaskUseCase
import com.habitwork.app.domain.usecase.task.DeleteSubtaskUseCase
import com.habitwork.app.domain.usecase.task.DeleteTaskListUseCase
import com.habitwork.app.domain.usecase.task.DeleteTaskUseCase
import com.habitwork.app.domain.usecase.task.ReopenTaskUseCase
import com.habitwork.app.domain.usecase.task.SkipTaskUseCase
import com.habitwork.app.domain.usecase.task.ToggleSubtaskUseCase
import com.habitwork.app.domain.usecase.task.UpdateTaskListUseCase
import com.habitwork.app.domain.usecase.task.UpdateTaskUseCase
import com.habitwork.app.domain.usecase.calendar.CreateCalendarEventUseCase
import com.habitwork.app.domain.usecase.calendar.DeleteCalendarEventUseCase
import com.habitwork.app.domain.usecase.calendar.UpdateCalendarEventUseCase
import com.habitwork.app.domain.usecase.focus.CancelFocusSessionUseCase
import com.habitwork.app.domain.usecase.focus.CheckpointFocusSessionUseCase
import com.habitwork.app.domain.usecase.focus.CompleteFocusSessionUseCase
import com.habitwork.app.domain.usecase.focus.DeleteFocusPresetUseCase
import com.habitwork.app.domain.usecase.focus.GetFocusPresetsUseCase
import com.habitwork.app.domain.usecase.focus.SaveFocusPresetUseCase
import com.habitwork.app.domain.usecase.focus.GetFocusStatisticsUseCase
import com.habitwork.app.domain.usecase.focus.PauseFocusSessionUseCase
import com.habitwork.app.domain.usecase.focus.RecoverFocusSessionUseCase
import com.habitwork.app.domain.usecase.focus.ResolveFocusPromptUseCase
import com.habitwork.app.domain.usecase.focus.ResumeFocusSessionUseCase
import com.habitwork.app.domain.usecase.focus.SkipFocusSessionUseCase
import com.habitwork.app.domain.usecase.focus.StartFocusSessionUseCase
import com.habitwork.app.domain.usecase.focus.UpdateFocusSessionLinkUseCase
import com.habitwork.app.domain.usecase.journal.AddJournalEntryUseCase
import com.habitwork.app.domain.usecase.journal.ApplyReviewTemplateUseCase
import com.habitwork.app.domain.usecase.journal.DeleteJournalEntryUseCase
import com.habitwork.app.domain.usecase.journal.DeleteReviewTemplateUseCase
import com.habitwork.app.domain.usecase.journal.EnsureDefaultTemplatesUseCase
import com.habitwork.app.domain.usecase.journal.RestoreJournalEntryUseCase
import com.habitwork.app.domain.usecase.journal.SaveReviewTemplateUseCase
import com.habitwork.app.domain.usecase.journal.SearchJournalHistoryUseCase
import com.habitwork.app.domain.usecase.journal.UpdateJournalEntryUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(
    context: Context,
    val database: AppDatabase,
    val timeProvider: TimeProvider = AppClock.provider,
    elapsedRealtime: ElapsedRealtimeProvider = SystemElapsedRealtimeProvider(context.applicationContext),
    journalCipher: JournalCipher = KeystoreJournalCipher(),
) {
    private val appContext = context.applicationContext
    val elapsedRealtimeProvider: ElapsedRealtimeProvider = elapsedRealtime

    val habitRepository: HabitRepository = RoomHabitRepository(database)
    val habitHistoryRepository: HabitHistoryRepository = RoomHabitHistoryRepository(database)
    val reminderRepository: ReminderRepository = RoomReminderRepository(database)
    val reminderSettingsRepository: ReminderSettingsRepository =
        SharedPreferencesReminderSettingsRepository(appContext)
    val taskRepository: TaskRepository = RoomTaskRepository(database)
    val calendarRepository: CalendarRepository = RoomCalendarRepository(database)
    val focusRepository: FocusRepository = RoomFocusRepository(database)
    val focusPresetRepository: FocusPresetRepository = RoomFocusPresetRepository(database)
    val focusTimerScheduler: FocusTimerScheduler = AndroidFocusTimerScheduler(
        appContext,
        elapsedRealtimeProvider,
        timeProvider,
    )
    val reviewRepository: ReviewRepository = RoomReviewRepository(database)
    val journalSettingsRepository: JournalSettingsRepository =
        SharedPreferencesJournalSettingsRepository(appContext)
    val appSettingsRepository: AppSettingsRepository =
        SharedPreferencesAppSettingsRepository(appContext)
    val journalRepository: JournalRepository =
        RoomJournalRepository(database, journalSettingsRepository, timeProvider, journalCipher)
    val journalEncryptionMigrator: JournalEncryptionMigrator =
        JournalEncryptionMigrator(database, journalCipher, journalSettingsRepository)
    val contactRepository: ContactRepository = RoomContactRepository(database)

    // Phase 08 remote social layer. No network call is made until the user
    // signs in and opens an account or friends action.
    private val socialTokenStore: TokenStore = KeystoreTokenStore(appContext)
    private val socialHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
    private val socialApiClient: SocialApiClient =
        SocialApiClient(BuildConfig.API_BASE_URL, socialHttpClient, socialTokenStore)
    val socialRepository: SocialRepository = RemoteSocialRepository(
        api = socialApiClient,
        tokenStore = socialTokenStore,
        baseUrl = BuildConfig.API_BASE_URL,
    )
    val nudgeNotificationStore: NudgeNotificationStore = NudgeNotificationStore(appContext)

    // Phase 09 cloud backup. Off by default; no upload until the user opts in.
    val backupRepository: BackupRepository = RemoteBackupRepository(
        dataSource = RoomBackupDataSource(database, journalCipher),
        preferences = BackupPreferences(appContext),
        api = BackupApi(socialApiClient),
        tokenStore = socialTokenStore,
        scheduler = WorkManagerBackupScheduler(appContext),
        appVersion = BuildConfig.VERSION_NAME,
        deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            .ifEmpty { "Android device" }
            .take(100),
        onAfterRestore = { BootReceiver.rescheduleAll(this) },
    )

    val reminderScheduler: ReminderScheduler = AndroidReminderScheduler(
        appContext,
        reminderRepository,
        habitRepository,
        timeProvider,
    )
    val taskReminderScheduler: TaskReminderScheduler = AndroidTaskReminderScheduler(
        appContext,
        taskRepository,
        timeProvider,
    )
    val calendarReminderScheduler: CalendarReminderScheduler = AndroidCalendarReminderScheduler(
        appContext,
        calendarRepository,
        timeProvider,
    )

    val addHabitUseCase = AddHabitUseCase(
        habitRepository,
        habitHistoryRepository,
        reminderRepository,
        reminderScheduler,
        timeProvider,
    )
    val deleteHabitUseCase = DeleteHabitUseCase(habitRepository, reminderRepository, reminderScheduler)
    val archiveHabitUseCase = ArchiveHabitUseCase(habitRepository, reminderRepository, reminderScheduler, timeProvider)
    val restoreHabitUseCase = RestoreHabitUseCase(habitRepository, reminderRepository, reminderScheduler)
    val relapseHabitUseCase = RelapseHabitUseCase(
        habitRepository,
        habitHistoryRepository,
        reminderRepository,
        reminderScheduler,
        timeProvider,
    )
    val restartHabitUseCase = RestartHabitUseCase(
        habitRepository,
        habitHistoryRepository,
        reminderRepository,
        reminderScheduler,
        timeProvider,
    )
    val updateHabitUseCase = UpdateHabitUseCase(habitRepository, reminderRepository, reminderScheduler)
    val completeHabitDayUseCase = CompleteHabitDayUseCase(habitRepository, habitHistoryRepository, timeProvider)
    val undoHabitCompletionUseCase = UndoHabitCompletionUseCase(habitHistoryRepository)
    val freezeHabitDayUseCase = FreezeHabitDayUseCase(habitRepository, habitHistoryRepository, timeProvider)
    val undoHabitFreezeUseCase = UndoHabitFreezeUseCase(habitHistoryRepository)
    val updateHabitScheduleUseCase = UpdateHabitScheduleUseCase(habitRepository, habitHistoryRepository, timeProvider)
    val refreshHabitStreakUseCase = RefreshHabitStreakUseCase(habitRepository, habitHistoryRepository, timeProvider)

    val addReminderUseCase = AddReminderUseCase(
        reminderRepository,
        habitRepository,
        reminderScheduler,
        timeProvider,
    )
    val updateReminderUseCase = UpdateReminderUseCase(reminderRepository, habitRepository, reminderScheduler)
    val deleteReminderUseCase = DeleteReminderUseCase(reminderRepository, reminderScheduler)
    val toggleReminderUseCase = ToggleReminderUseCase(reminderRepository, habitRepository, reminderScheduler)

    val createTaskUseCase = CreateTaskUseCase(taskRepository, taskReminderScheduler, timeProvider)
    val updateTaskUseCase = UpdateTaskUseCase(taskRepository, taskReminderScheduler)
    val deleteTaskUseCase = DeleteTaskUseCase(taskRepository, taskReminderScheduler)
    val completeTaskUseCase = CompleteTaskUseCase(taskRepository, taskReminderScheduler, timeProvider)
    val skipTaskUseCase = SkipTaskUseCase(taskRepository, taskReminderScheduler, timeProvider)
    val reopenTaskUseCase = ReopenTaskUseCase(taskRepository, taskReminderScheduler, timeProvider)
    val deferTaskUseCase = DeferTaskUseCase(taskRepository, taskReminderScheduler, timeProvider)
    val archiveTaskUseCase = ArchiveTaskUseCase(taskRepository, taskReminderScheduler, timeProvider)
    val addSubtaskUseCase = AddSubtaskUseCase(taskRepository, timeProvider)
    val toggleSubtaskUseCase = ToggleSubtaskUseCase(taskRepository)
    val deleteSubtaskUseCase = DeleteSubtaskUseCase(taskRepository)
    val createTaskListUseCase = CreateTaskListUseCase(taskRepository, timeProvider)
    val updateTaskListUseCase = UpdateTaskListUseCase(taskRepository)
    val deleteTaskListUseCase = DeleteTaskListUseCase(taskRepository)

    val createCalendarEventUseCase = CreateCalendarEventUseCase(
        calendarRepository,
        taskRepository,
        calendarReminderScheduler,
        timeProvider,
    )
    val updateCalendarEventUseCase = UpdateCalendarEventUseCase(
        calendarRepository,
        taskRepository,
        calendarReminderScheduler,
        timeProvider,
    )
    val deleteCalendarEventUseCase = DeleteCalendarEventUseCase(
        calendarRepository,
        calendarReminderScheduler,
    )

    val startFocusSessionUseCase = StartFocusSessionUseCase(
        focusRepository,
        taskRepository,
        habitRepository,
        timeProvider,
        elapsedRealtimeProvider,
        focusTimerScheduler,
    )
    val pauseFocusSessionUseCase = PauseFocusSessionUseCase(
        focusRepository,
        timeProvider,
        elapsedRealtimeProvider,
        focusTimerScheduler,
    )
    val resumeFocusSessionUseCase = ResumeFocusSessionUseCase(
        focusRepository,
        timeProvider,
        elapsedRealtimeProvider,
        focusTimerScheduler,
    )
    val skipFocusSessionUseCase = SkipFocusSessionUseCase(
        focusRepository,
        timeProvider,
        elapsedRealtimeProvider,
        focusTimerScheduler,
    )
    val completeFocusSessionUseCase = CompleteFocusSessionUseCase(
        focusRepository,
        timeProvider,
        elapsedRealtimeProvider,
        focusTimerScheduler,
        taskRepository,
    )
    val cancelFocusSessionUseCase = CancelFocusSessionUseCase(
        focusRepository,
        timeProvider,
        elapsedRealtimeProvider,
        focusTimerScheduler,
    )
    val checkpointFocusSessionUseCase = CheckpointFocusSessionUseCase(
        focusRepository,
        timeProvider,
        elapsedRealtimeProvider,
    )
    val recoverFocusSessionUseCase = RecoverFocusSessionUseCase(
        focusRepository,
        timeProvider,
        elapsedRealtimeProvider,
        focusTimerScheduler,
    )
    val updateFocusSessionLinkUseCase = UpdateFocusSessionLinkUseCase(
        focusRepository,
        taskRepository,
        habitRepository,
        focusTimerScheduler,
    )
    val resolveFocusPromptUseCase = ResolveFocusPromptUseCase(focusRepository)
    val getFocusStatisticsUseCase = GetFocusStatisticsUseCase(focusRepository, timeProvider)
    val getFocusPresetsUseCase = GetFocusPresetsUseCase()
    val saveFocusPresetUseCase = SaveFocusPresetUseCase(focusPresetRepository)
    val deleteFocusPresetUseCase = DeleteFocusPresetUseCase(focusPresetRepository)

    init {
        // Mark backup dirty after local changes in backed-up tables. The
        // observer only schedules work when backup is ON for the signed-in user.
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        database.invalidationTracker.addObserver(
            object : InvalidationTracker.Observer(BackupPayloadCodec.INSERT_ORDER.toTypedArray()) {
                override fun onInvalidated(tables: Set<String>) {
                    scope.launch { backupRepository.markDirtyAndSchedule() }
                }
            }
        )
    }

    val addJournalEntryUseCase = AddJournalEntryUseCase(journalRepository, timeProvider)
    val updateJournalEntryUseCase = UpdateJournalEntryUseCase(journalRepository, timeProvider)
    val deleteJournalEntryUseCase = DeleteJournalEntryUseCase(journalRepository)
    val restoreJournalEntryUseCase = RestoreJournalEntryUseCase(journalRepository)
    val saveReviewTemplateUseCase = SaveReviewTemplateUseCase(journalRepository, timeProvider)
    val deleteReviewTemplateUseCase = DeleteReviewTemplateUseCase(journalRepository)
    val applyReviewTemplateUseCase = ApplyReviewTemplateUseCase(reviewRepository, journalRepository)
    val ensureDefaultTemplatesUseCase = EnsureDefaultTemplatesUseCase(journalRepository)
    val searchJournalHistoryUseCase = SearchJournalHistoryUseCase(journalRepository, reviewRepository)
}
