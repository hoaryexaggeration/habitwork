package com.habitwork.app.alarm

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.habitwork.app.domain.reminder.VibrationPreset
import com.habitwork.app.domain.reminder.VibrationPatterns

class AlarmRingService : Service() {

    companion object {
        const val EXTRA_SOUND_URI = "sound_uri"
        const val EXTRA_VIBRATION = "vibration"
        const val ACTION_STOP_REMINDER = "com.habitwork.app.action.STOP_REMINDER"

        fun stopIntent(context: Context, reminderId: Long): Intent =
            Intent(context, AlarmRingService::class.java).apply {
                action = ACTION_STOP_REMINDER
                putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            }

        /**
         * Stops only the alarm session for this reminder. Other active urgent
         * reminders keep ringing or move to the front of the queue.
         */
        fun stopReminder(context: Context, reminderId: Long) {
            if (reminderId <= 0) return
            runCatching { context.startService(stopIntent(context, reminderId)) }
        }
    }

    private val sessionQueue = AlarmSessionQueue()
    private var mediaPlayer: MediaPlayer? = null

    override fun onCreate() {
        super.onCreate()
        ReminderNotifications.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_REMINDER) {
            val reminderId = intent.getLongExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1L)
            stopReminderSession(reminderId)
            return START_NOT_STICKY
        }

        val reminderId = intent?.getLongExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1) ?: -1
        val habitName = intent?.getStringExtra(AlarmReceiver.EXTRA_HABIT_NAME) ?: "Habit"
        val soundUri = intent?.getStringExtra(EXTRA_SOUND_URI)
        val vibrationName = intent?.getStringExtra(EXTRA_VIBRATION)
        if (reminderId <= 0) {
            if (sessionQueue.isEmpty()) stopSelf()
            return START_NOT_STICKY
        }

        val session = AlarmSession(
            reminderId = reminderId,
            habitName = habitName,
            soundUri = soundUri,
            vibrationName = vibrationName,
        )
        val previousActive = sessionQueue.add(session)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        startForeground(
            ReminderNotifications.notificationId(reminderId),
            ReminderNotifications.buildUrgentNotification(
                this,
                reminderId,
                habitName,
                allowFullScreen = true,
            ),
        )
        // Switching the foreground notification can remove the old foreground
        // notification. Re-post the earlier active session without a full-screen
        // intent so it stays visible and can be opened or dismissed on its own.
        if (previousActive != null) {
            manager.notify(
                ReminderNotifications.notificationId(previousActive.reminderId),
                ReminderNotifications.buildUrgentNotification(
                    this,
                    previousActive.reminderId,
                    previousActive.habitName,
                    allowFullScreen = false,
                ),
            )
        }

        val fallbackUsed = playAlarmSound(soundUri)
        if (fallbackUsed) {
            manager.notify(
                ReminderNotifications.notificationId(reminderId),
                ReminderNotifications.buildUrgentNotification(
                    this,
                    reminderId,
                    habitName,
                    soundFallbackUsed = true,
                    allowFullScreen = true,
                ),
            )
        }
        startVibration(vibrationName)
        return START_NOT_STICKY
    }

    private fun stopReminderSession(reminderId: Long) {
        if (reminderId <= 0) return
        val result = sessionQueue.remove(reminderId)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(ReminderNotifications.notificationId(reminderId))

        if (sessionQueue.isEmpty()) {
            stopPlayback()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        if (result.wasActive) {
            val next = result.newActive ?: return
            startForeground(
                ReminderNotifications.notificationId(next.reminderId),
                ReminderNotifications.buildUrgentNotification(
                    this,
                    next.reminderId,
                    next.habitName,
                    allowFullScreen = false,
                ),
            )
            val fallbackUsed = playAlarmSound(next.soundUri)
            if (fallbackUsed) {
                manager.notify(
                    ReminderNotifications.notificationId(next.reminderId),
                    ReminderNotifications.buildUrgentNotification(
                        this,
                        next.reminderId,
                        next.habitName,
                        soundFallbackUsed = true,
                        allowFullScreen = false,
                    ),
                )
            }
            startVibration(next.vibrationName)
        }
    }

    /** Returns true when a custom sound URI failed and the default sound is used. */
    private fun playAlarmSound(soundUri: String?): Boolean {
        stopSound()
        val customUri = soundUri?.trim()?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (customUri != null && tryPlay(customUri)) return false
        val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        if (defaultUri != null) {
            tryPlay(defaultUri)
        }
        return customUri != null
    }

    private fun tryPlay(uri: Uri): Boolean {
        return try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmRingService, uri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = player
            true
        } catch (e: Exception) {
            mediaPlayer?.release()
            mediaPlayer = null
            false
        }
    }

    private fun startVibration(vibrationName: String?) {
        val preset = runCatching { VibrationPreset.valueOf(vibrationName ?: VibrationPreset.SHORT.name) }
            .getOrDefault(VibrationPreset.SHORT)
        stopVibration()
        val pattern = VibrationPatterns.pattern(preset) ?: return
        val vibrator = vibrator()
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                it.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                it.vibrate(pattern, 0)
            }
        }
    }

    private fun vibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun stopVibration() {
        runCatching { vibrator()?.cancel() }
    }

    private fun stopSound() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun stopPlayback() {
        stopSound()
        stopVibration()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopPlayback()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        sessionQueue.sessions().forEach { session ->
            manager.cancel(ReminderNotifications.notificationId(session.reminderId))
        }
        sessionQueue.clear()
        super.onDestroy()
    }
}
