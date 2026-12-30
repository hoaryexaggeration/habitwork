package com.habitwork.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.alarm.NudgeNotifications
import com.habitwork.app.domain.reminder.QuietHoursPolicy
import com.habitwork.app.domain.reminder.QuietHoursSettings
import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.social.NudgeNotificationPlan
import com.habitwork.app.domain.social.NudgeNotificationPolicy
import java.time.LocalTime
import java.util.concurrent.TimeUnit

enum class NudgeCheckOutcome {
    NOT_SIGNED_IN,
    NOTIFICATIONS_BLOCKED,
    QUIET_HOURS,
    NO_UNREAD,
    NOTIFIED,
}

/**
 * Checks the nudge inbox in the background and shows one local notification
 * for unread nudges that were not shown before.
 */
class NudgeChecker(
    private val socialRepository: SocialRepository,
    private val quietHours: () -> QuietHoursSettings,
    private val notificationsAllowed: () -> Boolean,
    private val localTime: () -> LocalTime,
    private val notifiedIds: () -> Set<String>,
    private val markNotified: (Collection<String>) -> Unit,
    private val show: (NudgeNotificationPlan) -> Unit,
) {
    suspend fun check(): NudgeCheckOutcome {
        if (socialRepository.session.value == null) return NudgeCheckOutcome.NOT_SIGNED_IN
        if (!notificationsAllowed()) return NudgeCheckOutcome.NOTIFICATIONS_BLOCKED
        if (QuietHoursPolicy.isQuiet(localTime(), quietHours())) return NudgeCheckOutcome.QUIET_HOURS
        val inbox = socialRepository.listNudges()
        val plan = NudgeNotificationPolicy.plan(inbox, notifiedIds())
            ?: return NudgeCheckOutcome.NO_UNREAD
        show(plan)
        markNotified(plan.nudgeIds)
        return NudgeCheckOutcome.NOTIFIED
    }
}

class NudgeCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? HabitWorkApp ?: return Result.success()
        val container = app.container
        val checker = NudgeChecker(
            socialRepository = container.socialRepository,
            quietHours = { container.reminderSettingsRepository.get() },
            notificationsAllowed = { NudgeNotifications.allowed(applicationContext) },
            localTime = {
                container.timeProvider.nowInstant()
                    .atZone(container.timeProvider.zoneId())
                    .toLocalTime()
            },
            notifiedIds = { container.nudgeNotificationStore.notifiedIds() },
            markNotified = { ids -> container.nudgeNotificationStore.markNotified(ids) },
            show = { plan -> NudgeNotifications.show(applicationContext, plan) },
        )
        return try {
            checker.check()
            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "social_nudge_check"
        const val INTERVAL_MINUTES = 15L

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<NudgeCheckWorker>(
                INTERVAL_MINUTES,
                TimeUnit.MINUTES,
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
