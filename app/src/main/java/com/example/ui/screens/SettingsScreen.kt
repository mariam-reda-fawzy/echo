package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.R
import com.example.alert.AlertCapabilitiesSnapshot
import com.example.data.repository.UserPreferences
import com.example.ui.components.EchoBrandLockup
import com.example.ui.components.EchoLogoMark
import com.example.ui.theme.EchoObsidian
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.echoStatusColors
import com.example.util.AppLanguage
import com.example.util.echoString

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    capabilities: AlertCapabilitiesSnapshot,
    totalHistoryCount: Int,
    hasNotificationPermission: Boolean,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onOpenCustomizeAlerts: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onNotificationsEnabledChange: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onVibrationEnabledChange: (Boolean) -> Unit,
    onTestVibration: () -> Unit,
    onVisualAlertOverlayChange: (Boolean) -> Unit,
    onAlertCooldownChange: (Int) -> Unit,
    onConfidenceThresholdChange: (Float) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }

    if (showAboutDialog) {
        AboutEchoDialog(
            versionName = BuildConfig.VERSION_NAME,
            onDismiss = { showAboutDialog = false }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = echoString(R.string.history_clear_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = echoString(R.string.history_clear_dialog_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("settings_confirm_clear_history")
                ) {
                    Text(echoString(R.string.action_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(echoString(R.string.action_cancel))
                }
            }
        )
    }

    // Slider maps intuitively: left = Low sensitivity (higher threshold), right = High sensitivity (lower threshold)
    val sensitivitySliderValue = (
        UserPreferences.MAX_CONFIDENCE_THRESHOLD +
            UserPreferences.MIN_CONFIDENCE_THRESHOLD -
            preferences.confidenceThreshold
        ).coerceIn(
        UserPreferences.MIN_CONFIDENCE_THRESHOLD,
        UserPreferences.MAX_CONFIDENCE_THRESHOLD
    )

    val sensitivityLevel = when {
        preferences.confidenceThreshold <= 0.28f -> SensitivityLevel.HIGH
        preferences.confidenceThreshold <= 0.50f -> SensitivityLevel.BALANCED
        else -> SensitivityLevel.LOW
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = echoString(R.string.settings_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = echoString(R.string.settings_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 1. Appearance Section (Light Mode, Dark Mode, System Default)
            SettingsSectionCard(
                title = echoString(R.string.settings_appearance_title),
                icon = Icons.Rounded.Palette,
                modifier = Modifier.testTag("settings_appearance_card")
            ) {
                Text(
                    text = echoString(R.string.settings_appearance_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeModeOptionCard(
                        label = echoString(R.string.theme_mode_light),
                        icon = Icons.Rounded.LightMode,
                        selected = preferences.themeMode == ThemeMode.LIGHT,
                        onClick = { onThemeModeSelected(ThemeMode.LIGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_light")
                    )
                    ThemeModeOptionCard(
                        label = echoString(R.string.theme_mode_dark),
                        icon = Icons.Rounded.DarkMode,
                        selected = preferences.themeMode == ThemeMode.DARK,
                        onClick = { onThemeModeSelected(ThemeMode.DARK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_dark")
                    )
                    ThemeModeOptionCard(
                        label = echoString(R.string.theme_mode_system),
                        icon = Icons.Rounded.BrightnessAuto,
                        selected = preferences.themeMode == ThemeMode.SYSTEM,
                        onClick = { onThemeModeSelected(ThemeMode.SYSTEM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_system")
                    )
                }
            }

            // 1B. Language Section (English & Arabic with instant RTL switching)
            SettingsSectionCard(
                title = echoString(R.string.settings_language_title),
                icon = Icons.Rounded.Language
            ) {
                Text(
                    text = echoString(R.string.settings_language_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LanguageOptionCard(
                        primaryLabel = echoString(R.string.language_english_native),
                        secondaryLabel = echoString(R.string.language_english),
                        selected = preferences.language == AppLanguage.ENGLISH,
                        onClick = { onLanguageSelected(AppLanguage.ENGLISH) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("language_option_english")
                    )

                    LanguageOptionCard(
                        primaryLabel = echoString(R.string.language_arabic_native),
                        secondaryLabel = echoString(R.string.language_arabic),
                        selected = preferences.language == AppLanguage.ARABIC,
                        onClick = { onLanguageSelected(AppLanguage.ARABIC) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("language_option_arabic")
                    )
                }
            }

            // 1B. Alert Experience Section
            SettingsSectionCard(
                title = echoString(R.string.settings_alert_experience_title),
                icon = Icons.Rounded.Fullscreen,
                modifier = Modifier.testTag("settings_alert_experience_card")
            ) {
                Text(
                    text = echoString(R.string.settings_alert_experience_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = echoString(
                                R.string.settings_default_style_label,
                                echoString(preferences.defaultAlertStyle.titleRes)
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = echoString(preferences.defaultAlertStyle.descriptionRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CapabilityStatusChip(
                        icon = Icons.Rounded.NotificationsActive,
                        label = if (capabilities.canPostNotifications) {
                            echoString(R.string.status_notifications_ready)
                        } else {
                            echoString(R.string.status_notifications_blocked_title)
                        },
                        isReady = capabilities.canPostNotifications
                    )
                    CapabilityStatusChip(
                        icon = Icons.Rounded.Fullscreen,
                        label = if (capabilities.canUseFullScreenIntent) {
                            echoString(R.string.status_fullscreen_ready)
                        } else {
                            echoString(R.string.status_fullscreen_blocked_title)
                        },
                        isReady = capabilities.canUseFullScreenIntent
                    )
                    CapabilityStatusChip(
                        icon = Icons.Rounded.FlashlightOn,
                        label = if (capabilities.hasFlashlightHardware) {
                            echoString(R.string.status_flash_ready)
                        } else {
                            echoString(R.string.status_flash_unavailable)
                        },
                        isReady = capabilities.hasFlashlightHardware
                    )
                }

                if (!capabilities.canPostNotifications) {
                    OutlinedButton(
                        onClick = onOpenNotificationSettings,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(echoString(R.string.action_open_notification_settings))
                    }
                }

                if (!capabilities.canUseFullScreenIntent) {
                    OutlinedButton(
                        onClick = onOpenFullScreenIntentSettings,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(echoString(R.string.action_allow_fullscreen_system))
                    }
                }

                if (capabilities.isDoNotDisturbActive) {
                    val statusColors = echoStatusColors()
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = statusColors.warningContainer,
                        border = BorderStroke(1.dp, statusColors.warning.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = echoString(R.string.status_dnd_active_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = statusColors.warning,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = echoString(R.string.status_dnd_active_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.onWarningContainer
                            )
                        }
                    }
                }

                Button(
                    onClick = onOpenCustomizeAlerts,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_customize_alerts_button")
                ) {
                    Text(
                        text = echoString(R.string.action_customize_your_alerts),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 1C. Background & Lock-Screen Reliability Section
            SettingsSectionCard(
                title = echoString(R.string.settings_background_reliability_title),
                icon = Icons.Rounded.BatteryChargingFull,
                modifier = Modifier.testTag("settings_background_reliability_card")
            ) {
                Text(
                    text = echoString(R.string.settings_background_reliability_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CapabilityStatusChip(
                        icon = Icons.Rounded.BatteryChargingFull,
                        label = if (capabilities.isIgnoringBatteryOptimizations) {
                            echoString(R.string.status_battery_unrestricted)
                        } else {
                            echoString(R.string.status_battery_optimized)
                        },
                        isReady = capabilities.isIgnoringBatteryOptimizations
                    )
                    CapabilityStatusChip(
                        icon = Icons.Rounded.Fullscreen,
                        label = if (capabilities.canUseFullScreenIntent) {
                            echoString(R.string.status_fullscreen_ready)
                        } else {
                            echoString(R.string.status_fullscreen_blocked_title)
                        },
                        isReady = capabilities.canUseFullScreenIntent
                    )
                    CapabilityStatusChip(
                        icon = Icons.Rounded.Fullscreen,
                        label = if (capabilities.canDisplayOverOtherApps) {
                            echoString(R.string.status_overlay_ready)
                        } else {
                            echoString(R.string.status_overlay_needed)
                        },
                        isReady = capabilities.canDisplayOverOtherApps
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!capabilities.canDisplayOverOtherApps) {
                        OutlinedButton(
                            onClick = onOpenOverlaySettings,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("settings_overlay_button")
                        ) {
                            Text(echoString(R.string.action_allow_overlay_apps))
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("settings_battery_button")
                    ) {
                        Text(echoString(R.string.action_open_battery_settings))
                    }
                    OutlinedButton(
                        onClick = onOpenAppInfoSettings,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("settings_app_info_button")
                    ) {
                        Text(echoString(R.string.action_open_app_info))
                    }
                    if (!capabilities.canUseFullScreenIntent) {
                        OutlinedButton(
                            onClick = onOpenFullScreenIntentSettings,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("settings_fullscreen_perm_button")
                        ) {
                            Text(echoString(R.string.action_allow_fullscreen_system))
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = echoString(R.string.device_restriction_android_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (capabilities.isAggressiveOem || !capabilities.isIgnoringBatteryOptimizations) {
                            val oemName = capabilities.manufacturerName.ifBlank { "Android" }
                            Text(
                                text = echoString(R.string.device_restriction_oem_note, oemName),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // 2. Notifications Section
            SettingsSectionCard(
                title = echoString(R.string.settings_notifications_section),
                icon = Icons.Rounded.NotificationsActive
            ) {
                SettingsSwitchRow(
                    title = echoString(R.string.settings_notifications_title),
                    description = echoString(R.string.settings_notifications_desc),
                    checked = preferences.notificationsEnabled,
                    onCheckedChange = onNotificationsEnabledChange,
                    testTag = "notifications_switch"
                )

                if (preferences.notificationsEnabled && !hasNotificationPermission) {
                    OutlinedButton(
                        onClick = onRequestNotificationPermission,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("grant_notification_permission_button")
                    ) {
                        Text(echoString(R.string.settings_allow_notifications))
                    }
                }
            }

            // 3. Vibration Section
            SettingsSectionCard(
                title = echoString(R.string.settings_vibration_section),
                icon = Icons.Rounded.Vibration
            ) {
                SettingsSwitchRow(
                    title = echoString(R.string.settings_vibration_title),
                    description = echoString(R.string.settings_vibration_desc),
                    checked = preferences.vibrationEnabled,
                    onCheckedChange = onVibrationEnabledChange,
                    testTag = "vibration_switch"
                )

                if (preferences.vibrationEnabled) {
                    OutlinedButton(
                        onClick = onTestVibration,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("test_vibration_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(echoString(R.string.settings_test_vibration))
                    }
                }
            }

            // 4. Listening Preferences Section
            SettingsSectionCard(
                title = echoString(R.string.settings_listening_section),
                icon = Icons.Rounded.Hearing
            ) {
                SettingsSwitchRow(
                    title = echoString(R.string.settings_visual_popup_title),
                    description = echoString(R.string.settings_visual_popup_desc),
                    checked = preferences.visualAlertOverlayEnabled,
                    onCheckedChange = onVisualAlertOverlayChange,
                    testTag = "visual_popup_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = echoString(R.string.settings_cooldown_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = echoString(R.string.settings_cooldown_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(
                            5 to R.string.settings_cooldown_5s,
                            10 to R.string.settings_cooldown_10s,
                            20 to R.string.settings_cooldown_20s
                        )
                        options.forEach { (seconds, labelRes) ->
                            val selected = preferences.alertCooldownSeconds == seconds
                            SelectablePillButton(
                                label = echoString(labelRes),
                                selected = selected,
                                onClick = { onAlertCooldownChange(seconds) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cooldown_option_${seconds}s")
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = echoString(R.string.settings_clear_history_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (totalHistoryCount > 0) {
                                echoString(R.string.settings_clear_history_desc_count, totalHistoryCount)
                            } else {
                                echoString(R.string.settings_clear_history_empty)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = { showClearDialog = true },
                        enabled = totalHistoryCount > 0,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (totalHistoryCount > 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("settings_clear_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(echoString(R.string.action_clear))
                    }
                }
            }

            // 5. Sound Sensitivity Section
            SettingsSectionCard(
                title = echoString(R.string.settings_sensitivity_title),
                icon = Icons.Rounded.Tune
            ) {
                Text(
                    text = echoString(R.string.settings_sensitivity_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectablePillButton(
                        label = echoString(R.string.sensitivity_low),
                        selected = sensitivityLevel == SensitivityLevel.LOW,
                        onClick = { onConfidenceThresholdChange(0.65f) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sensitivity_low")
                    )
                    SelectablePillButton(
                        label = echoString(R.string.sensitivity_balanced),
                        selected = sensitivityLevel == SensitivityLevel.BALANCED,
                        onClick = { onConfidenceThresholdChange(0.35f) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sensitivity_balanced")
                    )
                    SelectablePillButton(
                        label = echoString(R.string.sensitivity_high),
                        selected = sensitivityLevel == SensitivityLevel.HIGH,
                        onClick = { onConfidenceThresholdChange(0.20f) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sensitivity_high")
                    )
                }

                Slider(
                    value = sensitivitySliderValue,
                    onValueChange = { sliderVal ->
                        val newThreshold = (
                            UserPreferences.MAX_CONFIDENCE_THRESHOLD +
                                UserPreferences.MIN_CONFIDENCE_THRESHOLD -
                                sliderVal
                            ).coerceIn(
                            UserPreferences.MIN_CONFIDENCE_THRESHOLD,
                            UserPreferences.MAX_CONFIDENCE_THRESHOLD
                        )
                        onConfidenceThresholdChange(newThreshold)
                    },
                    valueRange = UserPreferences.MIN_CONFIDENCE_THRESHOLD..UserPreferences.MAX_CONFIDENCE_THRESHOLD,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sensitivity_slider")
                )

                Text(
                    text = when (sensitivityLevel) {
                        SensitivityLevel.LOW -> echoString(R.string.sensitivity_hint_low)
                        SensitivityLevel.BALANCED -> echoString(R.string.sensitivity_hint_balanced)
                        SensitivityLevel.HIGH -> echoString(R.string.sensitivity_hint_high)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            // 6. About Echo Section
            SettingsSectionCard(
                title = echoString(R.string.settings_about_title),
                icon = Icons.Rounded.Info,
                modifier = Modifier.testTag("settings_about_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    EchoLogoMark(size = 60.dp, cornerRadius = 16.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = echoString(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = echoString(R.string.app_slogan),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("settings_about_slogan")
                        )
                        Text(
                            text = echoString(R.string.settings_version_label, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = echoString(R.string.settings_about_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp)
                        )
                        Text(
                            text = echoString(R.string.settings_privacy_promise),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Text(
                    text = echoString(R.string.settings_safety_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { showAboutDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_about_dialog_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(echoString(R.string.action_about_details))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

private enum class SensitivityLevel {
    LOW,
    BALANCED,
    HIGH
}

@Composable
private fun LanguageOptionCard(
    primaryLabel: String,
    secondaryLabel: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectablePillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch, onClick = { onCheckedChange(!checked) })
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ThemeModeOptionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CapabilityStatusChip(
    icon: ImageVector,
    label: String,
    isReady: Boolean
) {
    val statusColors = echoStatusColors()
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isReady) statusColors.successContainer else statusColors.warningContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isReady) statusColors.success else statusColors.warning,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isReady) statusColors.onSuccessContainer else statusColors.onWarningContainer,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}

@Composable
private fun AboutEchoDialog(
    versionName: String,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("about_echo_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EchoObsidian)
                        .padding(vertical = 20.dp, horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EchoBrandLockup(
                        logoWidth = 76.dp,
                        wordmarkSize = 24.sp,
                        spacing = 8.dp
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = echoString(R.string.app_slogan),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .testTag("about_dialog_slogan")
                        )
                    }

                    Text(
                        text = echoString(R.string.settings_version_label, versionName),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = echoString(R.string.about_dialog_mission),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                            )
                            Text(
                                text = echoString(R.string.settings_privacy_promise),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Text(
                        text = echoString(R.string.settings_safety_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("about_dialog_close_button")
                    ) {
                        Text(echoString(R.string.action_done))
                    }
                }
            }
        }
    }
}

