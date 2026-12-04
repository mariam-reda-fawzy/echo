package com.example.alert

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.SoundCategory
import com.example.service.SoundMonitoringService
import com.example.util.AppLanguage
import com.example.util.LocaleHelper

class AlertManager(private val context: Context) {

    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Volatile
    private var currentLanguage: AppLanguage = AppLanguage.ENGLISH

    init {
        ensureNotificationChannels()
    }

    fun setLanguage(language: AppLanguage) {
        if (currentLanguage != language) {
            currentLanguage = language
            ensureNotificationChannels()
        }
    }

    private fun localizedContext(): Context =
        LocaleHelper.createLocalizedContext(context, currentLanguage)

    fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val lctx = localizedContext()
            val monitoringChannel = NotificationChannel(
                CHANNEL_MONITORING_ID,
                lctx.getString(R.string.channel_monitoring_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = lctx.getString(R.string.channel_monitoring_desc)
                setShowBadge(false)
            }

            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS_ID,
                lctx.getString(R.string.channel_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = lctx.getString(R.string.channel_alerts_desc)
                enableLights(true)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            notificationManager.createNotificationChannel(monitoringChannel)
            notificationManager.createNotificationChannel(alertsChannel)
        }
    }

    fun buildMonitoringNotification(): Notification {
        val lctx = localizedContext()
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, SoundMonitoringService::class.java).apply {
            action = SoundMonitoringService.ACTION_STOP_MONITORING
        }
        val stopPendingIntent = PendingIntent.getService(
            context,
            REQUEST_STOP_SERVICE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_MONITORING_ID)
            .setSmallIcon(R.drawable.ic_stat_soundaware)
            .setContentTitle(lctx.getString(R.string.notification_monitoring_title))
            .setContentText(lctx.getString(R.string.notification_monitoring_body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                0,
                lctx.getString(R.string.action_stop_listening),
                stopPendingIntent
            )
            .build()
    }

    fun triggerAlert(
        category: SoundCategory,
        confidence: Float,
        timestampMillis: Long,
        notificationsEnabled: Boolean,
        vibrationEnabled: Boolean
    ) {
        if (vibrationEnabled) {
            vibrateForCategory(category)
        }
        if (notificationsEnabled) {
            showDetectionNotification(category, timestampMillis)
        }
    }

    fun vibrateForCategory(category: SoundCategory) {
        val vibrator = resolveVibrator() ?: return
        if (!vibrator.hasVibrator()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(
                    category.vibrationTimings,
                    category.vibrationAmplitudes,
                    -1
                )
            } else {
                VibrationEffect.createWaveform(category.vibrationTimings, -1)
            }
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(category.vibrationTimings, -1)
        }
    }

    fun testVibration() {
        val vibrator = resolveVibrator() ?: return
        if (!vibrator.hasVibrator()) return

        val timings = longArrayOf(0, 160, 100, 220)
        val amplitudes = intArrayOf(0, 200, 0, 255)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, amplitudes, -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(timings, -1)
        }
    }

    fun showDetectionNotification(
        category: SoundCategory,
        timestampMillis: Long
    ) {
        if (!canPostNotifications()) return

        val lctx = localizedContext()
        val notificationId = ALERT_NOTIFICATION_BASE_ID + category.ordinal
        val formattedTime = LocaleHelper.formatTimeOnly(timestampMillis, currentLanguage)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, NotificationDismissReceiver::class.java).apply {
            action = NotificationDismissReceiver.ACTION_DISMISS_ALERT
            putExtra(NotificationDismissReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 100,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = lctx.getString(category.alertTitleRes)
        val shortMsg = lctx.getString(category.alertMessageRes)
        val timeLine = lctx.getString(R.string.alert_detected_at, formattedTime)
        val bigText = lctx.getString(R.string.alert_notification_body, shortMsg, timeLine)

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
            .setSmallIcon(R.drawable.ic_stat_soundaware)
            .setContentTitle(title)
            .setContentText(shortMsg)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(
                if (category.isHighPriority) {
                    NotificationCompat.PRIORITY_MAX
                } else {
                    NotificationCompat.PRIORITY_HIGH
                }
            )
            .setCategory(
                if (category.isHighPriority) {
                    NotificationCompat.CATEGORY_ALARM
                } else {
                    NotificationCompat.CATEGORY_EVENT
                }
            )
            .setAutoCancel(true)
            .setWhen(timestampMillis)
            .setShowWhen(true)
            .setContentIntent(openPendingIntent)
            .addAction(
                0,
                lctx.getString(R.string.action_dismiss),
                dismissPendingIntent
            )
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun triggerCustomSoundAlert(
        customSoundId: Long,
        soundName: String,
        confidence: Float,
        timestampMillis: Long,
        notificationsEnabled: Boolean,
        vibrationEnabled: Boolean
    ) {
        if (vibrationEnabled) {
            vibrateForCustomSound()
        }
        if (notificationsEnabled) {
            showCustomSoundNotification(customSoundId, soundName, timestampMillis)
        }
    }

    fun vibrateForCustomSound() {
        val vibrator = resolveVibrator() ?: return
        if (!vibrator.hasVibrator()) return

        val timings = longArrayOf(0, 200, 100, 200, 100, 300)
        val amplitudes = intArrayOf(0, 220, 0, 220, 0, 255)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, amplitudes, -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(timings, -1)
        }
    }

    fun showCustomSoundNotification(
        customSoundId: Long,
        soundName: String,
        timestampMillis: Long
    ) {
        if (!canPostNotifications()) return

        val lctx = localizedContext()
        val notificationId = CUSTOM_ALERT_NOTIFICATION_BASE_ID + (customSoundId % 1000L).toInt()
        val formattedTime = LocaleHelper.formatTimeOnly(timestampMillis, currentLanguage)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, NotificationDismissReceiver::class.java).apply {
            action = NotificationDismissReceiver.ACTION_DISMISS_ALERT
            putExtra(NotificationDismissReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 500,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val shortMessage = lctx.getString(R.string.alert_custom_message, soundName)
        val timeLine = lctx.getString(R.string.alert_detected_at, formattedTime)
        val bodyText = lctx.getString(R.string.alert_notification_body, shortMessage, timeLine)

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
            .setSmallIcon(R.drawable.ic_stat_soundaware)
            .setContentTitle(soundName)
            .setContentText(shortMessage)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setWhen(timestampMillis)
            .setShowWhen(true)
            .setContentIntent(openPendingIntent)
            .addAction(
                0,
                lctx.getString(R.string.action_dismiss),
                dismissPendingIntent
            )
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun dismissNotification(notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun resolveVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    companion object {
        const val CHANNEL_MONITORING_ID = "soundaware_monitoring"
        const val CHANNEL_ALERTS_ID = "soundaware_alerts"
        const val MONITORING_NOTIFICATION_ID = 1001
        private const val ALERT_NOTIFICATION_BASE_ID = 2000
        private const val CUSTOM_ALERT_NOTIFICATION_BASE_ID = 3000
        private const val REQUEST_OPEN_APP = 101
        private const val REQUEST_STOP_SERVICE = 102
    }
}
