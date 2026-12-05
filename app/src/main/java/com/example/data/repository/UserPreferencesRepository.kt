package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AlertStyle
import com.example.model.CombinedAlertOptions
import com.example.model.FlashSpeed
import com.example.model.SoundAlertConfig
import com.example.model.SoundCategory
import com.example.ui.theme.ThemeMode
import com.example.util.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.soundAwareDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "soundaware_preferences"
)

data class UserPreferences(
    val enabledCategoryIds: Set<String> = SoundCategory.defaultEnabledIds,
    val confidenceThreshold: Float = DEFAULT_CONFIDENCE_THRESHOLD,
    val vibrationEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val visualAlertOverlayEnabled: Boolean = true,
    val alertCooldownSeconds: Int = DEFAULT_ALERT_COOLDOWN_SECONDS,
    // Global Alert Experience Preferences
    val defaultAlertStyle: AlertStyle = AlertStyle.COMBINED,
    val flashlightAlertEnabled: Boolean = false,
    val flashlightConsentGranted: Boolean = false,
    val flashDurationSeconds: Int = DEFAULT_FLASH_DURATION_SECONDS,
    val flashSpeed: FlashSpeed = FlashSpeed.MODERATE,
    val fullScreenAlertEnabled: Boolean = true,
    val fullScreenConsentGranted: Boolean = true,
    val fullScreenDurationSeconds: Int = DEFAULT_FULL_SCREEN_DURATION_SECONDS,
    val fullScreenSnoozeEnabled: Boolean = true,
    val isMonitoringActive: Boolean = false,
    val combinedOptions: CombinedAlertOptions = CombinedAlertOptions(),
    val categoryAlertConfigs: Map<String, SoundAlertConfig> = SoundAlertConfig.defaultCategoryConfigs()
) {
    fun configForCategory(category: SoundCategory): SoundAlertConfig {
        return categoryAlertConfigs[category.id] ?: SoundAlertConfig.defaultForCategory(category)
    }

    companion object {
        const val MIN_CONFIDENCE_THRESHOLD = 0.15f
        const val MAX_CONFIDENCE_THRESHOLD = 0.85f
        const val DEFAULT_CONFIDENCE_THRESHOLD = 0.35f
        const val DEFAULT_ALERT_COOLDOWN_SECONDS = 10
        const val DEFAULT_FLASH_DURATION_SECONDS = 10
        const val DEFAULT_FULL_SCREEN_DURATION_SECONDS = 15
    }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ENABLED_CATEGORIES = stringSetPreferencesKey("enabled_categories")
        val CATEGORIES_INITIALIZED = booleanPreferencesKey("categories_initialized")
        val CONFIDENCE_THRESHOLD = floatPreferencesKey("confidence_threshold")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VISUAL_ALERT_OVERLAY_ENABLED = booleanPreferencesKey("visual_alert_overlay_enabled")
        val ALERT_COOLDOWN_SECONDS = intPreferencesKey("alert_cooldown_seconds")

        val DEFAULT_ALERT_STYLE = stringPreferencesKey("default_alert_style")
        val FLASHLIGHT_ALERT_ENABLED = booleanPreferencesKey("flashlight_alert_enabled")
        val FLASHLIGHT_CONSENT_GRANTED = booleanPreferencesKey("flashlight_consent_granted")
        val FLASH_DURATION_SECONDS = intPreferencesKey("flash_duration_seconds")
        val FLASH_SPEED = stringPreferencesKey("flash_speed")
        val FULL_SCREEN_ALERT_ENABLED = booleanPreferencesKey("full_screen_alert_enabled")
        val FULL_SCREEN_CONSENT_GRANTED = booleanPreferencesKey("full_screen_consent_granted")
        val FULL_SCREEN_DURATION_SECONDS = intPreferencesKey("full_screen_duration_seconds")
        val FULL_SCREEN_SNOOZE_ENABLED = booleanPreferencesKey("full_screen_snooze_enabled")
        val COMBINED_FULL_SCREEN = booleanPreferencesKey("combined_full_screen")
        val COMBINED_FLASHLIGHT = booleanPreferencesKey("combined_flashlight")
        val COMBINED_VIBRATION = booleanPreferencesKey("combined_vibration")
        val COMBINED_NOTIFICATION = booleanPreferencesKey("combined_notification")
        val MONITORING_ACTIVE = booleanPreferencesKey("monitoring_active")
    }

    private fun categoryConfigKey(categoryId: String) =
        stringPreferencesKey("category_alert_config_$categoryId")

    val userPreferencesFlow: Flow<UserPreferences> = context.soundAwareDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val initialized = prefs[Keys.CATEGORIES_INITIALIZED] ?: false
            val enabledCategories = if (initialized) {
                prefs[Keys.ENABLED_CATEGORIES] ?: emptySet()
            } else {
                SoundCategory.defaultEnabledIds
            }

            val categoryConfigs = SoundCategory.entries.associate { cat ->
                val stored = SoundAlertConfig.deserialize(prefs[categoryConfigKey(cat.id)])
                cat.id to (stored ?: SoundAlertConfig.defaultForCategory(cat))
            }

            UserPreferences(
                enabledCategoryIds = enabledCategories,
                confidenceThreshold = (prefs[Keys.CONFIDENCE_THRESHOLD]
                    ?: UserPreferences.DEFAULT_CONFIDENCE_THRESHOLD)
                    .coerceIn(
                        UserPreferences.MIN_CONFIDENCE_THRESHOLD,
                        UserPreferences.MAX_CONFIDENCE_THRESHOLD
                    ),
                vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                language = AppLanguage.fromTag(prefs[Keys.APP_LANGUAGE]),
                themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE]),
                visualAlertOverlayEnabled = prefs[Keys.VISUAL_ALERT_OVERLAY_ENABLED] ?: true,
                alertCooldownSeconds = (prefs[Keys.ALERT_COOLDOWN_SECONDS]
                    ?: UserPreferences.DEFAULT_ALERT_COOLDOWN_SECONDS)
                    .coerceIn(5, 30),
                defaultAlertStyle = AlertStyle.fromName(
                    prefs[Keys.DEFAULT_ALERT_STYLE] ?: AlertStyle.COMBINED.name
                ),
                flashlightAlertEnabled = prefs[Keys.FLASHLIGHT_ALERT_ENABLED] ?: false,
                flashlightConsentGranted = prefs[Keys.FLASHLIGHT_CONSENT_GRANTED] ?: false,
                flashDurationSeconds = (prefs[Keys.FLASH_DURATION_SECONDS]
                    ?: UserPreferences.DEFAULT_FLASH_DURATION_SECONDS)
                    .coerceIn(
                        SoundAlertConfig.MIN_FLASH_DURATION_SECONDS,
                        SoundAlertConfig.MAX_FLASH_DURATION_SECONDS
                    ),
                flashSpeed = FlashSpeed.fromName(prefs[Keys.FLASH_SPEED]),
                fullScreenAlertEnabled = prefs[Keys.FULL_SCREEN_ALERT_ENABLED] ?: true,
                fullScreenConsentGranted = prefs[Keys.FULL_SCREEN_CONSENT_GRANTED] ?: true,
                fullScreenDurationSeconds = (prefs[Keys.FULL_SCREEN_DURATION_SECONDS]
                    ?: UserPreferences.DEFAULT_FULL_SCREEN_DURATION_SECONDS)
                    .coerceIn(0, 60),
                fullScreenSnoozeEnabled = prefs[Keys.FULL_SCREEN_SNOOZE_ENABLED] ?: true,
                isMonitoringActive = prefs[Keys.MONITORING_ACTIVE] ?: false,
                combinedOptions = CombinedAlertOptions(
                    fullScreen = prefs[Keys.COMBINED_FULL_SCREEN] ?: true,
                    flashlight = prefs[Keys.COMBINED_FLASHLIGHT] ?: true,
                    vibration = prefs[Keys.COMBINED_VIBRATION] ?: true,
                    standardNotification = prefs[Keys.COMBINED_NOTIFICATION] ?: true
                ),
                categoryAlertConfigs = categoryConfigs
            )
        }

    suspend fun setCategoryEnabled(categoryId: String, enabled: Boolean) {
        context.soundAwareDataStore.edit { prefs ->
            val initialized = prefs[Keys.CATEGORIES_INITIALIZED] ?: false
            val current = if (initialized) {
                prefs[Keys.ENABLED_CATEGORIES]?.toMutableSet() ?: mutableSetOf()
            } else {
                SoundCategory.defaultEnabledIds.toMutableSet()
            }
            if (enabled) {
                current.add(categoryId)
            } else {
                current.remove(categoryId)
            }
            prefs[Keys.CATEGORIES_INITIALIZED] = true
            prefs[Keys.ENABLED_CATEGORIES] = current
        }
    }

    suspend fun setAllCategoriesEnabled(enabled: Boolean) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.CATEGORIES_INITIALIZED] = true
            prefs[Keys.ENABLED_CATEGORIES] = if (enabled) {
                SoundCategory.defaultEnabledIds
            } else {
                emptySet()
            }
        }
    }

    suspend fun setConfidenceThreshold(threshold: Float) {
        val clamped = threshold.coerceIn(
            UserPreferences.MIN_CONFIDENCE_THRESHOLD,
            UserPreferences.MAX_CONFIDENCE_THRESHOLD
        )
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.CONFIDENCE_THRESHOLD] = clamped
        }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.VIBRATION_ENABLED] = enabled
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.tag
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun setVisualAlertOverlayEnabled(enabled: Boolean) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.VISUAL_ALERT_OVERLAY_ENABLED] = enabled
        }
    }

    suspend fun setAlertCooldownSeconds(seconds: Int) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.ALERT_COOLDOWN_SECONDS] = seconds.coerceIn(5, 30)
        }
    }

    suspend fun saveAlertExperienceSettings(
        defaultAlertStyle: AlertStyle,
        flashlightAlertEnabled: Boolean,
        flashlightConsentGranted: Boolean,
        flashDurationSeconds: Int,
        flashSpeed: FlashSpeed,
        fullScreenAlertEnabled: Boolean,
        fullScreenConsentGranted: Boolean,
        fullScreenDurationSeconds: Int,
        fullScreenSnoozeEnabled: Boolean,
        combinedOptions: CombinedAlertOptions
    ) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_ALERT_STYLE] = defaultAlertStyle.name
            prefs[Keys.FLASHLIGHT_ALERT_ENABLED] = flashlightAlertEnabled
            prefs[Keys.FLASHLIGHT_CONSENT_GRANTED] = flashlightConsentGranted
            prefs[Keys.FLASH_DURATION_SECONDS] = flashDurationSeconds.coerceIn(
                SoundAlertConfig.MIN_FLASH_DURATION_SECONDS,
                SoundAlertConfig.MAX_FLASH_DURATION_SECONDS
            )
            prefs[Keys.FLASH_SPEED] = flashSpeed.name
            prefs[Keys.FULL_SCREEN_ALERT_ENABLED] = fullScreenAlertEnabled
            prefs[Keys.FULL_SCREEN_CONSENT_GRANTED] = fullScreenConsentGranted
            prefs[Keys.FULL_SCREEN_DURATION_SECONDS] = fullScreenDurationSeconds.coerceIn(0, 60)
            prefs[Keys.FULL_SCREEN_SNOOZE_ENABLED] = fullScreenSnoozeEnabled
            prefs[Keys.COMBINED_FULL_SCREEN] = combinedOptions.fullScreen
            prefs[Keys.COMBINED_FLASHLIGHT] = combinedOptions.flashlight
            prefs[Keys.COMBINED_VIBRATION] = combinedOptions.vibration
            prefs[Keys.COMBINED_NOTIFICATION] = combinedOptions.standardNotification
        }
    }

    suspend fun grantFlashlightConsent(enabled: Boolean = true) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.FLASHLIGHT_CONSENT_GRANTED] = true
            prefs[Keys.FLASHLIGHT_ALERT_ENABLED] = enabled
        }
    }

    suspend fun grantFullScreenConsent(enabled: Boolean = true) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.FULL_SCREEN_CONSENT_GRANTED] = true
            prefs[Keys.FULL_SCREEN_ALERT_ENABLED] = enabled
        }
    }

    suspend fun setCategoryAlertConfig(categoryId: String, config: SoundAlertConfig) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[categoryConfigKey(categoryId)] = config.serialize()
        }
    }

    suspend fun setMonitoringActive(active: Boolean) {
        context.soundAwareDataStore.edit { prefs ->
            prefs[Keys.MONITORING_ACTIVE] = active
        }
    }

    suspend fun isMonitoringActiveOnce(): Boolean {
        return userPreferencesFlow.first().isMonitoringActive
    }
}
