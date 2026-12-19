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
    }

    private var mediaPlayer: MediaPlayer? = null
    private var activeReminderId: Long = -1L

    override fun onCreate() {
        super.onCreate()
        ReminderNotifications.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val reminderId = intent?.getLongExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1) ?: -1
        val habitName = intent?.getStringExtra(AlarmReceiver.EXTRA_HABIT_NAME) ?: "Habit"
        val soundUri = intent?.getStringExtra(EXTRA_SOUND_URI)
        val vibrationName = intent?.getStringExtra(EXTRA_VIBRATION)
        if (reminderId <= 0) {
            stopSelf()
            return START_NOT_STICKY
        }
        activeReminderId = reminderId
        startForeground(
            ReminderNotifications.notificationId(reminderId),
            ReminderNotifications.buildUrgentNotification(this, reminderId, habitName),
        )
        val fallbackUsed = playAlarmSound(soundUri)
        if (fallbackUsed) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(
                ReminderNotifications.notificationId(reminderId),
                ReminderNotifications.buildUrgentNotification(
                    this,
                    reminderId,
                    habitName,
                    soundFallbackUsed = true,
                ),
            )
        }
        startVibration(vibrationName)
        return START_NOT_STICKY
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

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopSound()
        stopVibration()
        super.onDestroy()
    }
}
