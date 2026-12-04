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
import com.example.model.SoundCategory
import com.example.util.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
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
    val visualAlertOverlayEnabled: Boolean = true,
    val alertCooldownSeconds: Int = DEFAULT_ALERT_COOLDOWN_SECONDS
) {
    companion object {
        const val MIN_CONFIDENCE_THRESHOLD = 0.15f
        const val MAX_CONFIDENCE_THRESHOLD = 0.85f
        const val DEFAULT_CONFIDENCE_THRESHOLD = 0.35f
        const val DEFAULT_ALERT_COOLDOWN_SECONDS = 10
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
        val VISUAL_ALERT_OVERLAY_ENABLED = booleanPreferencesKey("visual_alert_overlay_enabled")
        val ALERT_COOLDOWN_SECONDS = intPreferencesKey("alert_cooldown_seconds")
    }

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
                visualAlertOverlayEnabled = prefs[Keys.VISUAL_ALERT_OVERLAY_ENABLED] ?: true,
                alertCooldownSeconds = (prefs[Keys.ALERT_COOLDOWN_SECONDS]
                    ?: UserPreferences.DEFAULT_ALERT_COOLDOWN_SECONDS)
                    .coerceIn(5, 30)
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
}
