package com.example.model

import androidx.annotation.StringRes
import com.example.R

enum class AlertStyle(
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int
) {
    STANDARD_NOTIFICATION(
        titleRes = R.string.alert_style_standard_title,
        descriptionRes = R.string.alert_style_standard_desc
    ),
    FULL_SCREEN_ALERT(
        titleRes = R.string.alert_style_fullscreen_title,
        descriptionRes = R.string.alert_style_fullscreen_desc
    ),
    FLASHING_LIGHT(
        titleRes = R.string.alert_style_flash_title,
        descriptionRes = R.string.alert_style_flash_desc
    ),
    COMBINED(
        titleRes = R.string.alert_style_combined_title,
        descriptionRes = R.string.alert_style_combined_desc
    );

    companion object {
        fun fromName(name: String?): AlertStyle {
            return entries.firstOrNull { it.name == name } ?: STANDARD_NOTIFICATION
        }
    }
}

/**
 * Moderate, accessibility-safe flashlight blink rates (all strictly <= 1.7 Hz, well below
 * sensitive strobe thresholds).
 */
enum class FlashSpeed(
    @StringRes val labelRes: Int,
    val onMs: Long,
    val offMs: Long
) {
    SLOW(R.string.flash_speed_slow, onMs = 420L, offMs = 480L),
    MODERATE(R.string.flash_speed_moderate, onMs = 280L, offMs = 320L),
    BRISK(R.string.flash_speed_brisk, onMs = 190L, offMs = 210L);

    companion object {
        fun fromName(name: String?): FlashSpeed {
            return entries.firstOrNull { it.name == name } ?: MODERATE
        }
    }
}

enum class AlertPriority(
    @StringRes val labelRes: Int
) {
    NORMAL(R.string.alert_priority_normal),
    HIGH(R.string.alert_priority_high),
    URGENT(R.string.alert_priority_urgent);

    companion object {
        fun fromName(name: String?): AlertPriority {
            return entries.firstOrNull { it.name == name } ?: HIGH
        }
    }
}

data class CombinedAlertOptions(
    val fullScreen: Boolean = true,
    val flashlight: Boolean = true,
    val vibration: Boolean = true,
    val standardNotification: Boolean = true
)

data class SoundAlertConfig(
    val alertStyle: AlertStyle = AlertStyle.STANDARD_NOTIFICATION,
    val vibrationEnabled: Boolean = true,
    val flashlightEnabled: Boolean = false,
    val notificationEnabled: Boolean = true,
    val fullScreenEnabled: Boolean = false,
    val alertDurationSeconds: Int = 15, // 0 = Until dismissed (flashlight always capped at MAX_FLASH_DURATION_SECONDS)
    val snoozeEnabled: Boolean = true,
    val priority: AlertPriority = AlertPriority.HIGH
) {
    fun effectiveStandardNotification(): Boolean {
        return when (alertStyle) {
            AlertStyle.STANDARD_NOTIFICATION -> true
            AlertStyle.FULL_SCREEN_ALERT -> notificationEnabled
            AlertStyle.FLASHING_LIGHT -> notificationEnabled
            AlertStyle.COMBINED -> notificationEnabled
        }
    }

    fun effectiveFullScreen(): Boolean {
        return when (alertStyle) {
            AlertStyle.FULL_SCREEN_ALERT -> true
            AlertStyle.COMBINED -> fullScreenEnabled
            else -> false
        }
    }

    fun effectiveFlashlight(): Boolean {
        return when (alertStyle) {
            AlertStyle.FLASHING_LIGHT -> true
            AlertStyle.COMBINED -> flashlightEnabled
            AlertStyle.STANDARD_NOTIFICATION, AlertStyle.FULL_SCREEN_ALERT -> flashlightEnabled
        }
    }

    fun effectiveFlashDurationSeconds(globalFallbackSeconds: Int): Int {
        val raw = if (alertDurationSeconds <= 0) globalFallbackSeconds else alertDurationSeconds
        return raw.coerceIn(MIN_FLASH_DURATION_SECONDS, MAX_FLASH_DURATION_SECONDS)
    }

    fun serialize(): String {
        return listOf(
            alertStyle.name,
            vibrationEnabled,
            flashlightEnabled,
            notificationEnabled,
            fullScreenEnabled,
            alertDurationSeconds,
            snoozeEnabled,
            priority.name
        ).joinToString("|")
    }

    companion object {
        const val DURATION_UNTIL_DISMISSED = 0
        const val MIN_FLASH_DURATION_SECONDS = 5
        const val MAX_FLASH_DURATION_SECONDS = 30
        const val SNOOZE_DURATION_MILLIS = 5 * 60_000L

        fun deserialize(raw: String?): SoundAlertConfig? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split("|")
            if (parts.size < 8) return null
            return runCatching {
                SoundAlertConfig(
                    alertStyle = AlertStyle.fromName(parts[0]),
                    vibrationEnabled = parts[1].toBooleanStrictOrNull() ?: true,
                    flashlightEnabled = parts[2].toBooleanStrictOrNull() ?: false,
                    notificationEnabled = parts[3].toBooleanStrictOrNull() ?: true,
                    fullScreenEnabled = parts[4].toBooleanStrictOrNull() ?: false,
                    alertDurationSeconds = parts[5].toIntOrNull()?.coerceIn(0, 60) ?: 15,
                    snoozeEnabled = parts[6].toBooleanStrictOrNull() ?: true,
                    priority = AlertPriority.fromName(parts[7])
                )
            }.getOrNull()
        }

        fun defaultForCategory(category: SoundCategory): SoundAlertConfig {
            return when (category) {
                SoundCategory.SMOKE_ALARM -> SoundAlertConfig(
                    alertStyle = AlertStyle.COMBINED,
                    vibrationEnabled = true,
                    flashlightEnabled = true,
                    notificationEnabled = true,
                    fullScreenEnabled = true,
                    alertDurationSeconds = 30,
                    snoozeEnabled = true,
                    priority = AlertPriority.URGENT
                )
                SoundCategory.DOORBELL -> SoundAlertConfig(
                    alertStyle = AlertStyle.STANDARD_NOTIFICATION,
                    vibrationEnabled = true,
                    flashlightEnabled = false,
                    notificationEnabled = true,
                    fullScreenEnabled = false,
                    alertDurationSeconds = 10,
                    snoozeEnabled = false,
                    priority = AlertPriority.HIGH
                )
                SoundCategory.BABY_CRYING -> SoundAlertConfig(
                    alertStyle = AlertStyle.FULL_SCREEN_ALERT,
                    vibrationEnabled = true,
                    flashlightEnabled = false,
                    notificationEnabled = true,
                    fullScreenEnabled = true,
                    alertDurationSeconds = 20,
                    snoozeEnabled = true,
                    priority = AlertPriority.URGENT
                )
                SoundCategory.CALLING_SHOUTING -> SoundAlertConfig(
                    alertStyle = AlertStyle.FLASHING_LIGHT,
                    vibrationEnabled = true,
                    flashlightEnabled = true,
                    notificationEnabled = true,
                    fullScreenEnabled = false,
                    alertDurationSeconds = 15,
                    snoozeEnabled = true,
                    priority = AlertPriority.URGENT
                )
                SoundCategory.DOG_BARKING -> SoundAlertConfig(
                    alertStyle = AlertStyle.STANDARD_NOTIFICATION,
                    vibrationEnabled = true,
                    flashlightEnabled = false,
                    notificationEnabled = true,
                    fullScreenEnabled = false,
                    alertDurationSeconds = 10,
                    snoozeEnabled = false,
                    priority = AlertPriority.NORMAL
                )
                SoundCategory.APPLIANCE_ALARM -> SoundAlertConfig(
                    alertStyle = AlertStyle.STANDARD_NOTIFICATION,
                    vibrationEnabled = true,
                    flashlightEnabled = false,
                    notificationEnabled = true,
                    fullScreenEnabled = false,
                    alertDurationSeconds = 10,
                    snoozeEnabled = true,
                    priority = AlertPriority.NORMAL
                )
            }
        }

        fun defaultCategoryConfigs(): Map<String, SoundAlertConfig> {
            return SoundCategory.entries.associate { it.id to defaultForCategory(it) }
        }
    }
}
