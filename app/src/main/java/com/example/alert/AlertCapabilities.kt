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
import android.os.PowerManager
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
    val canDisplayOverOtherApps: Boolean = false,
    val isDoNotDisturbActive: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = true,
    val manufacturerName: String = Build.MANUFACTURER.orEmpty()
) {
    val canPostNotifications: Boolean
        get() = hasPostNotificationsPermission && areSystemNotificationsEnabled

    val isAggressiveOem: Boolean
        get() = AlertCapabilities.isAggressiveOemManufacturer(manufacturerName)
}

object AlertCapabilities {

    private val AGGRESSIVE_OEM_NAMES = setOf(
        "samsung",
        "xiaomi",
        "redmi",
        "poco",
        "huawei",
        "honor",
        "oppo",
        "realme",
        "oneplus",
        "vivo",
        "iqoo",
        "asus",
        "tecno",
        "infinix"
    )

    fun isAggressiveOemManufacturer(manufacturer: String?): Boolean {
        val normalized = manufacturer?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return false
        return AGGRESSIVE_OEM_NAMES.any { normalized.contains(it) }
    }

    fun inspect(context: Context): AlertCapabilitiesSnapshot {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val powerManager =
            context.getSystemService(Context.POWER_SERVICE) as? PowerManager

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

        val ignoringBatteryOptimizations = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && powerManager != null) {
            runCatching {
                powerManager.isIgnoringBatteryOptimizations(context.packageName)
            }.getOrDefault(true)
        } else {
            true
        }

        val canDrawOverlays = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        } else {
            true
        }

        return AlertCapabilitiesSnapshot(
            hasFlashlightHardware = hasFlash,
            hasVibrator = hasVibrator,
            hasPostNotificationsPermission = hasPostPermission,
            areSystemNotificationsEnabled = systemNotificationsEnabled,
            canUseFullScreenIntent = fullScreenAllowed,
            canDisplayOverOtherApps = canDrawOverlays,
            isDoNotDisturbActive = dndActive,
            isIgnoringBatteryOptimizations = ignoringBatteryOptimizations,
            manufacturerName = Build.MANUFACTURER.orEmpty()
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

    fun openBatteryOptimizationSettings(context: Context) {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(primary) }
            .onFailure { openAppInfoSettings(context) }
    }

    fun openOverlayPermissionSettings(context: Context) {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.fromParts("package", context.packageName, null)
            )
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            )
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(primary) }
            .onFailure { openAppInfoSettings(context) }
    }

    fun openAppInfoSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
