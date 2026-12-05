package com.example.alert

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class AlertCapabilitiesSnapshot(
    val hasFlashlightHardware: Boolean = false,
    val hasVibrator: Boolean = false,
    val hasPostNotificationsPermission: Boolean = true,
    val areSystemNotificationsEnabled: Boolean = true,
    val canUseFullScreenIntent: Boolean = true,
    val isDoNotDisturbActive: Boolean = false
) {
    val canPostNotifications: Boolean
        get() = hasPostNotificationsPermission && areSystemNotificationsEnabled
}

object AlertCapabilities {

    fun inspect(context: Context): AlertCapabilitiesSnapshot {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        val hasFlash = detectFlashlightHardware(context)
        val hasVibrator = detectVibrator(context)

        val hasPostPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val systemNotificationsEnabled = runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)

        val fullScreenAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                notificationManager?.canUseFullScreenIntent() ?: true
            }.getOrDefault(true)
        } else {
            true
        }

        val dndActive = if (notificationManager != null) {
            runCatching {
                notificationManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
            }.getOrDefault(false)
        } else {
            false
        }

        return AlertCapabilitiesSnapshot(
            hasFlashlightHardware = hasFlash,
            hasVibrator = hasVibrator,
            hasPostNotificationsPermission = hasPostPermission,
            areSystemNotificationsEnabled = systemNotificationsEnabled,
            canUseFullScreenIntent = fullScreenAllowed,
            isDoNotDisturbActive = dndActive
        )
    }

    fun detectFlashlightHardware(context: Context): Boolean {
        val featureAvailable = runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
        }.getOrDefault(false)
        if (!featureAvailable) return false

        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return false
        return runCatching {
            cameraManager.cameraIdList.any { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrDefault(false)
    }

    fun detectVibrator(context: Context): Boolean {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        return vibrator?.hasVibrator() == true
    }

    fun openFullScreenIntentSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(
                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                Uri.fromParts("package", context.packageName, null)
            )
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
