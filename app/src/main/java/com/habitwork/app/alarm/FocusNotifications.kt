package com.habitwork.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.habitwork.app.MainActivity
import com.habitwork.app.R
import com.habitwork.app.domain.focus.FocusPhase
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionKind
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.focus.FocusTimerEngine

object FocusNotifications {
    const val CHANNEL_FOCUS = "habit_focus_v1"
    const val CHANNEL_FOCUS_ALERTS = "habit_focus_alerts_v1"
    const val ONGOING_ID = 4100
    const val ALERT_ID = 4101

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ongoing = NotificationChannel(
            CHANNEL_FOCUS,
            "Focus timer",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Active focus timer with a live timer"
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(ongoing)

        val alerts = NotificationChannel(
            CHANNEL_FOCUS_ALERTS,
            "Focus completion alerts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Sound and vibration when a focus phase or session ends"
            enableVibration(true)
        }
        manager.createNotificationChannel(alerts)
    }

    fun phaseLabel(session: FocusSession): String = when (session.kind) {
        FocusSessionKind.POMODORO -> if (session.currentPhase == FocusPhase.FOCUS) "Focus" else "Break"
        FocusSessionKind.INTERVAL -> if (session.currentPhase == FocusPhase.FOCUS) "Work" else "Rest"
        FocusSessionKind.COUNTDOWN -> "Countdown"
        FocusSessionKind.STOPWATCH -> "Stopwatch"
        FocusSessionKind.HABIT -> "Habit timer"
    }

    fun roundLabel(session: FocusSession): String =
        if (session.rounds > 1) "Round ${session.currentRound}/${session.rounds}" else ""

    fun showOngoing(
        context: Context,
        session: FocusSession,
        nowWallMillis: Long,
        nowElapsedMillis: Long,
        bootCount: Int?,
    ) {
        ensureChannels(context)
        val remaining = FocusTimerEngine.remainingMillis(session, nowElapsedMillis, bootCount)
        val elapsedFocus = FocusTimerEngine.totalFocusElapsedMillis(session, nowElapsedMillis, bootCount)
        val title = session.kind.title
        val phase = phaseLabel(session)
        val round = roundLabel(session)
        val suffix = if (round.isBlank()) "" else " · $round"
        val text = when {
            session.status == FocusSessionStatus.PAUSED && remaining != null ->
                "$phase$suffix · Paused · ${formatRemaining(remaining)} left"
            session.status == FocusSessionStatus.PAUSED ->
                "$phase$suffix · Paused · ${formatElapsed(elapsedFocus)}"
            remaining != null -> "$phase$suffix · ${formatRemaining(remaining)} left"
            else -> "$phase$suffix · ${formatElapsed(elapsedFocus)}"
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_stat_habitwork)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setAutoCancel(false)
            .setContentIntent(openAppIntent(context, ONGOING_ID))
        if (session.status == FocusSessionStatus.RUNNING) {
            builder.setUsesChronometer(true)
            if (remaining != null) {
                builder.setChronometerCountDown(true)
                builder.setWhen(nowWallMillis + remaining)
            } else {
                builder.setChronometerCountDown(false)
                builder.setWhen(nowWallMillis - elapsedFocus)
            }
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(ONGOING_ID, builder.build())
    }

    fun showCompletionAlert(context: Context, session: FocusSession) {
        ensureChannels(context)
        val focusText = formatElapsed(session.focusElapsedMillis)
        val builder = alertBuilder(
            context = context,
            title = "Focus session complete",
            text = "${session.kind.title} · $focusText focus",
        ).setSubText(if (session.kind == FocusSessionKind.STOPWATCH) "Stopwatch saved" else "Session saved")
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(ALERT_ID, builder.build())
    }

    fun showPhaseAlert(context: Context, session: FocusSession) {
        if (session.status != FocusSessionStatus.RUNNING) return
        ensureChannels(context)
        val phase = phaseLabel(session)
        val round = roundLabel(session)
        val title = if (session.currentPhase == FocusPhase.FOCUS) {
            if (session.kind == FocusSessionKind.INTERVAL) "Work time" else "Focus time"
        } else {
            if (session.kind == FocusSessionKind.INTERVAL) "Rest time" else "Break time"
        }
        val text = buildString {
            append(session.kind.title)
            if (round.isNotBlank()) append(" · ").append(round)
            append(" · ").append(phase)
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(ALERT_ID, alertBuilder(context, title, text).build())
    }

    fun cancelOngoing(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(ONGOING_ID)
    }

    fun cancelAlert(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(ALERT_ID)
    }

    private fun alertBuilder(context: Context, title: String, text: String): NotificationCompat.Builder =
        NotificationCompat.Builder(context, CHANNEL_FOCUS_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_habitwork)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(openAppIntent(context, ALERT_ID))

    private fun openAppIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_OPEN_FOCUS, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun formatRemaining(millis: Long): String {
        val totalSeconds = ((millis.coerceAtLeast(0L) + 999L) / 1000L)
        return formatSeconds(totalSeconds)
    }

    fun formatElapsed(millis: Long): String {
        val totalSeconds = millis.coerceAtLeast(0L) / 1000L
        return formatSeconds(totalSeconds)
    }

    private fun formatSeconds(totalSeconds: Long): String {
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    const val EXTRA_OPEN_FOCUS = "open_focus"
}
