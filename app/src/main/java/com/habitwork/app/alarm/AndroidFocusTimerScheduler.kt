package com.habitwork.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.habitwork.app.core.time.ElapsedRealtimeProvider
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.focus.FocusTimerEngine
import com.habitwork.app.domain.focus.FocusTimerScheduler

class AndroidFocusTimerScheduler(
    context: Context,
    private val elapsedProvider: ElapsedRealtimeProvider,
    private val timeProvider: TimeProvider,
) : FocusTimerScheduler {

    private val appContext = context.applicationContext

    private fun alarmManager(): AlarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override suspend fun sync(session: FocusSession?) {
        FocusNotifications.ensureChannels(appContext)
        cancelAlarm()
        if (session == null) {
            FocusNotifications.cancelOngoing(appContext)
            return
        }
        val nowElapsed = elapsedProvider.elapsedRealtimeMillis()
        val bootCount = elapsedProvider.bootCount()
        when (session.status) {
            FocusSessionStatus.RUNNING -> {
                FocusNotifications.showOngoing(
                    appContext,
                    session,
                    timeProvider.nowMillis(),
                    nowElapsed,
                    bootCount,
                )
                schedulePhaseEnd(session, nowElapsed, bootCount)
            }
            FocusSessionStatus.PAUSED -> {
                FocusNotifications.showOngoing(
                    appContext,
                    session,
                    timeProvider.nowMillis(),
                    nowElapsed,
                    bootCount,
                )
            }
            FocusSessionStatus.COMPLETED -> {
                FocusNotifications.cancelOngoing(appContext)
                FocusNotifications.showCompletionAlert(appContext, session)
            }
            FocusSessionStatus.CANCELLED -> {
                FocusNotifications.cancelOngoing(appContext)
            }
        }
    }

    override suspend fun notifyPhaseEnded(session: FocusSession) {
        FocusNotifications.showPhaseAlert(appContext, session)
    }

    private fun schedulePhaseEnd(session: FocusSession, nowElapsed: Long, bootCount: Int?) {
        if (!session.hasFixedPhaseDuration) return
        val remaining = FocusTimerEngine.remainingMillis(session, nowElapsed, bootCount) ?: return
        if (remaining <= 0L) return
        val triggerAtMillis = timeProvider.nowMillis() + remaining
        val pendingIntent = pendingIntent(
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ) ?: return
        val manager = alarmManager()
        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        if (canUseExact) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    private fun cancelAlarm() {
        val pendingIntent = pendingIntent(
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )
        if (pendingIntent != null) {
            alarmManager().cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun intent(): Intent =
        Intent(appContext, FocusTimerReceiver::class.java).apply {
            action = FocusTimerReceiver.ACTION_FOCUS_PHASE_END
            data = Uri.parse("habitwork://focus/phase_end")
        }

    private fun pendingIntent(flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            appContext,
            FOCUS_ALARM_REQUEST_CODE,
            intent(),
            flags,
        )

    companion object {
        const val FOCUS_ALARM_REQUEST_CODE = 0x51000001
    }
}
