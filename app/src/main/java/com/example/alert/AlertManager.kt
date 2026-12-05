package com.example.alert

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.CustomSoundEntity
import com.example.data.repository.UserPreferences
import com.example.model.AlertPriority
import com.example.model.AlertStyle
import com.example.model.FlashSpeed
import com.example.model.SoundAlertConfig
import com.example.model.SoundCategory
import com.example.service.SoundMonitoringService
import com.example.util.AppLanguage
import com.example.util.LocaleHelper
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.ConcurrentHashMap

data class ConfiguredAlertRequest(
    val soundKey: String,
    val category: SoundCategory?,
    val customSoundId: Long?,
    val soundName: String,
    val alertMessage: String,
    val timestampMillis: Long,
    val confidence: Float,
    val config: SoundAlertConfig,
    val preferences: UserPreferences,
    val isAppInForeground: Boolean,
    val isPreview: Boolean = false
)

class AlertManager(private val context: Context) {

    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    val flashlightController = FlashlightAlertController(context)
    val isFlashlightActive: StateFlow<Boolean> = flashlightController.isFlashing

    private val activeNotificationIds = ConcurrentHashMap.newKeySet<Int>()

    private val largeEchoLogoBitmap: Bitmap? by lazy {
        runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.echo_logo_tight)
        }.getOrNull()
    }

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

    fun getCapabilities(): AlertCapabilitiesSnapshot = AlertCapabilities.inspect(context)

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

            val standardAlertsChannel = NotificationChannel(
                CHANNEL_ALERTS_ID,
                lctx.getString(R.string.channel_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = lctx.getString(R.string.channel_alerts_desc)
                enableLights(true)
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 40L)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            val urgentAlertsChannel = NotificationChannel(
                CHANNEL_ALERTS_URGENT_ID,
                lctx.getString(R.string.channel_alerts_urgent_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = lctx.getString(R.string.channel_alerts_urgent_desc)
                enableLights(true)
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 50L)
                setBypassDnd(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_ALERTS_URGENT_ID)
            notificationManager.createNotificationChannel(monitoringChannel)
            notificationManager.createNotificationChannel(standardAlertsChannel)
            notificationManager.createNotificationChannel(urgentAlertsChannel)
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
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                0,
                lctx.getString(R.string.action_stop_listening),
                stopPendingIntent
            )
            .build()
    }

    fun triggerConfiguredAlert(request: ConfiguredAlertRequest) {
        val lctx = localizedContext()
        val config = request.config
        val prefs = request.preferences
        val capabilities = getCapabilities()

        val notificationId = resolveNotificationId(request.category, request.customSoundId, request.isPreview)

        val resolvedName = request.category?.let { lctx.getString(it.alertTitleRes) }
            ?: request.soundName
        val resolvedMessage = request.category?.let { lctx.getString(it.detectedBannerMessageRes) }
            ?: lctx.getString(R.string.alert_custom_detected_exclamation, request.soundName)

        // 1. Vibration
        val shouldVibrate = config.vibrationEnabled && prefs.vibrationEnabled &&
            (config.alertStyle != AlertStyle.COMBINED || prefs.combinedOptions.vibration || request.customSoundId != null || request.category != null)
        if (shouldVibrate) {
            vibrateForConfig(
                category = request.category,
                strongPulse = config.alertStyle == AlertStyle.COMBINED || config.priority == AlertPriority.URGENT
            )
        }

        // 2. Flashlight (strictly requires hardware availability AND explicit photosensitive consent)
        val wantFlashlight = config.effectiveFlashlight() &&
            prefs.flashlightConsentGranted &&
            capabilities.hasFlashlightHardware &&
            (prefs.flashlightAlertEnabled || config.flashlightEnabled || config.alertStyle == AlertStyle.FLASHING_LIGHT)

        val flashDurationSec = config.effectiveFlashDurationSeconds(prefs.flashDurationSeconds)
        val flashStarted = if (wantFlashlight) {
            flashlightController.startFlashing(
                durationSeconds = flashDurationSec,
                speed = prefs.flashSpeed
            )
        } else {
            false
        }

        // 3. Full-Screen Alert (independent alarm activity via Android full-screen notification)
        val wantFullScreen = config.effectiveFullScreen() &&
            prefs.fullScreenAlertEnabled &&
            prefs.fullScreenConsentGranted

        val payload = FullScreenAlertPayload(
            alertId = request.timestampMillis,
            soundKey = request.soundKey,
            notificationId = notificationId,
            category = request.category,
            customSoundName = if (request.category == null) request.soundName else null,
            soundName = resolvedName,
            alertMessage = resolvedMessage,
            timestampMillis = request.timestampMillis,
            priority = config.priority,
            durationSeconds = config.alertDurationSeconds,
            snoozeEnabled = config.snoozeEnabled,
            isFlashlightActive = flashStarted,
            isPreview = request.isPreview
        )

        if (wantFullScreen) {
            AlertSessionBus.publishFullScreenAlert(payload)
        }

        val canAttachFullScreenIntent = wantFullScreen && capabilities.canUseFullScreenIntent
        val hasDirectActivityLaunchPrivilege =
            request.isAppInForeground ||
                request.isPreview ||
                Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                capabilities.canDisplayOverOtherApps
        val shouldLaunchDirectly = wantFullScreen && hasDirectActivityLaunchPrivilege

        // 4. Android Notification (carries fullScreenIntent when allowed, or acts as high-priority heads-up fallback)
        val shouldPostNotification = capabilities.canPostNotifications && (
            canAttachFullScreenIntent ||
                wantFullScreen ||
                (prefs.notificationsEnabled && config.effectiveStandardNotification())
            )

        if (shouldPostNotification) {
            postDetectionNotification(
                payload = payload,
                includeFullScreenIntent = canAttachFullScreenIntent,
                isFullScreenAlarm = wantFullScreen
            )
        }

        if (shouldLaunchDirectly) {
            launchFullScreenActivity(payload)
        }
    }

    fun startFlashlightPreview(durationSeconds: Int, speed: FlashSpeed): Boolean {
        if (!flashlightController.hasTorchHardware()) return false
        return flashlightController.startFlashing(durationSeconds, speed)
    }

    fun stopFlashlight() {
        flashlightController.stopFlashing()
    }

    fun stopAllAlertEffects(notificationId: Int? = null) {
        flashlightController.stopFlashing()
        resolveVibrator()?.cancel()
        AlertSessionBus.clearFullScreenAlert()
        if (notificationId != null) {
            dismissNotification(notificationId)
        } else {
            activeNotificationIds.toList().forEach { id ->
                dismissNotification(id)
            }
        }
    }

    fun launchFullScreenActivity(payload: FullScreenAlertPayload) {
        val intent = FullScreenAlertActivity.createIntent(context, payload).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION
            )
        }
        runCatching {
            context.startActivity(intent)
        }
    }

    private fun postDetectionNotification(
        payload: FullScreenAlertPayload,
        includeFullScreenIntent: Boolean,
        isFullScreenAlarm: Boolean
    ) {
        val lctx = localizedContext()
        val notificationId = payload.notificationId
        val formattedTime = LocaleHelper.formatTimeOnly(payload.timestampMillis, currentLanguage)

        val openIntent = if (isFullScreenAlarm || includeFullScreenIntent || payload.priority == AlertPriority.URGENT) {
            FullScreenAlertActivity.createIntent(context, payload).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }

        val openPendingIntent = createActivityPendingIntent(
            requestCode = notificationId,
            intent = openIntent
        )

        val dismissIntent = Intent(context, NotificationDismissReceiver::class.java).apply {
            action = NotificationDismissReceiver.ACTION_DISMISS_ALERT
            putExtra(NotificationDismissReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(NotificationDismissReceiver.EXTRA_SOUND_KEY, payload.soundKey)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 100,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (isFullScreenAlarm || payload.priority == AlertPriority.URGENT) {
            CHANNEL_ALERTS_URGENT_ID
        } else {
            CHANNEL_ALERTS_ID
        }

        val compatPriority = when {
            isFullScreenAlarm || payload.priority == AlertPriority.URGENT -> NotificationCompat.PRIORITY_MAX
            payload.priority == AlertPriority.HIGH -> NotificationCompat.PRIORITY_HIGH
            else -> NotificationCompat.PRIORITY_DEFAULT
        }

        val category = if (includeFullScreenIntent || isFullScreenAlarm) {
            NotificationCompat.CATEGORY_ALARM
        } else {
            NotificationCompat.CATEGORY_EVENT
        }

        val timeLine = lctx.getString(R.string.alert_detected_at, formattedTime)
        val bigText = lctx.getString(R.string.alert_notification_body, payload.alertMessage, timeLine)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_soundaware)
            .setContentTitle(payload.soundName)
            .setContentText(bigText)
            .setSubText(timeLine)
            .setTicker(payload.alertMessage)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(compatPriority)
            .setCategory(category)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setWhen(payload.timestampMillis)
            .setShowWhen(true)
            .setContentIntent(openPendingIntent)
            .setDeleteIntent(dismissPendingIntent)
            .addAction(
                0,
                lctx.getString(R.string.action_dismiss),
                dismissPendingIntent
            )

        if (largeEchoLogoBitmap != null) {
            builder.setLargeIcon(largeEchoLogoBitmap)
        }

        if (payload.snoozeEnabled) {
            val snoozeIntent = Intent(context, NotificationDismissReceiver::class.java).apply {
                action = NotificationDismissReceiver.ACTION_SNOOZE_ALERT
                putExtra(NotificationDismissReceiver.EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(NotificationDismissReceiver.EXTRA_SOUND_KEY, payload.soundKey)
            }
            val snoozePendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId + 300,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                lctx.getString(R.string.action_snooze_5m),
                snoozePendingIntent
            )
        }

        if (includeFullScreenIntent) {
            val fsIntent = FullScreenAlertActivity.createIntent(context, payload).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val fsPendingIntent = createActivityPendingIntent(
                requestCode = notificationId + 500,
                intent = fsIntent
            )
            builder.setFullScreenIntent(fsPendingIntent, true)
        }

        activeNotificationIds.add(notificationId)
        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }

    fun vibrateForConfig(category: SoundCategory?, strongPulse: Boolean) {
        val vibrator = resolveVibrator() ?: return
        if (!vibrator.hasVibrator()) return

        val timings = when {
            strongPulse -> longArrayOf(0, 320, 110, 320, 110, 420)
            category != null -> category.vibrationTimings
            else -> longArrayOf(0, 220, 110, 240)
        }
        val amplitudes = when {
            strongPulse -> intArrayOf(0, 255, 0, 255, 0, 255)
            category != null -> category.vibrationAmplitudes
            else -> intArrayOf(0, 220, 0, 255)
        }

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

    fun testVibration(strong: Boolean = false) {
        val vibrator = resolveVibrator() ?: return
        if (!vibrator.hasVibrator()) return

        val timings = if (strong) {
            longArrayOf(0, 280, 100, 340)
        } else {
            longArrayOf(0, 160, 100, 220)
        }
        val amplitudes = if (strong) {
            intArrayOf(0, 255, 0, 255)
        } else {
            intArrayOf(0, 200, 0, 255)
        }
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

    fun dismissNotification(notificationId: Int) {
        activeNotificationIds.remove(notificationId)
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    fun canPostNotifications(): Boolean = getCapabilities().canPostNotifications

    private fun resolveNotificationId(
        category: SoundCategory?,
        customSoundId: Long?,
        isPreview: Boolean
    ): Int {
        if (isPreview) return PREVIEW_NOTIFICATION_ID
        return when {
            category != null -> ALERT_NOTIFICATION_BASE_ID + category.ordinal
            customSoundId != null -> CUSTOM_ALERT_NOTIFICATION_BASE_ID + (customSoundId % 1000L).toInt()
            else -> ALERT_NOTIFICATION_BASE_ID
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

    private fun createActivityPendingIntent(requestCode: Int, intent: Intent): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val optionsBundle: Bundle? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            runCatching {
                val mode = if (Build.VERSION.SDK_INT >= 36) {
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
                } else {
                    @Suppress("DEPRECATION")
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                }
                ActivityOptions.makeBasic()
                    .setPendingIntentCreatorBackgroundActivityStartMode(mode)
                    .toBundle()
            }.getOrNull()
        } else {
            null
        }
        return if (optionsBundle != null) {
            PendingIntent.getActivity(context, requestCode, intent, flags, optionsBundle)
        } else {
            PendingIntent.getActivity(context, requestCode, intent, flags)
        }
    }

    companion object {
        const val CHANNEL_MONITORING_ID = "soundaware_monitoring"
        const val CHANNEL_ALERTS_ID = "soundaware_alerts"
        private const val LEGACY_CHANNEL_ALERTS_URGENT_ID = "soundaware_alerts_urgent"
        const val CHANNEL_ALERTS_URGENT_ID = "soundaware_alerts_urgent_v2"
        const val MONITORING_NOTIFICATION_ID = 1001
        private const val ALERT_NOTIFICATION_BASE_ID = 2000
        private const val CUSTOM_ALERT_NOTIFICATION_BASE_ID = 3000
        private const val PREVIEW_NOTIFICATION_ID = 4001
        private const val REQUEST_OPEN_APP = 101
        private const val REQUEST_STOP_SERVICE = 102
    }
}
