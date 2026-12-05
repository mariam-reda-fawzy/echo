package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.alert.AlertCapabilities
import com.example.alert.AlertCapabilitiesSnapshot
import com.example.model.AlertPriority
import com.example.model.AlertStyle
import com.example.model.SoundAlertConfig
import com.example.ui.theme.echoStatusColors
import com.example.util.echoString

private enum class SoundConfigPendingAction {
    GRANT_FLASH_AND_ENABLE,
    GRANT_FULLSCREEN_AND_ENABLE,
    GRANT_FLASH_AND_PREVIEW,
    GRANT_FULLSCREEN_AND_PREVIEW
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundAlertConfigDialog(
    soundName: String,
    initialConfig: SoundAlertConfig,
    capabilities: AlertCapabilitiesSnapshot,
    flashlightConsentGranted: Boolean,
    fullScreenConsentGranted: Boolean,
    onGrantFlashlightConsent: (Boolean) -> Unit,
    onGrantFullScreenConsent: (Boolean) -> Unit,
    onPreview: (SoundAlertConfig) -> Unit,
    onSave: (SoundAlertConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    var style by remember(soundName) { mutableStateOf(initialConfig.alertStyle) }
    var vibrationEnabled by remember(soundName) { mutableStateOf(initialConfig.vibrationEnabled) }
    var flashlightEnabled by remember(soundName) { mutableStateOf(initialConfig.flashlightEnabled) }
    var notificationEnabled by remember(soundName) { mutableStateOf(initialConfig.notificationEnabled) }
    var fullScreenEnabled by remember(soundName) { mutableStateOf(initialConfig.fullScreenEnabled) }
    var durationSeconds by remember(soundName) { mutableIntStateOf(initialConfig.alertDurationSeconds) }
    var snoozeEnabled by remember(soundName) { mutableStateOf(initialConfig.snoozeEnabled) }
    var priority by remember(soundName) { mutableStateOf(initialConfig.priority) }

    var flashConsent by remember { mutableStateOf(flashlightConsentGranted) }
    var fsConsent by remember { mutableStateOf(fullScreenConsentGranted) }
    var showFlashConsent by remember { mutableStateOf(false) }
    var showFsConsent by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<SoundConfigPendingAction?>(null) }

    val buildConfig: () -> SoundAlertConfig = {
        SoundAlertConfig(
            alertStyle = style,
            vibrationEnabled = vibrationEnabled,
            flashlightEnabled = flashlightEnabled,
            notificationEnabled = notificationEnabled,
            fullScreenEnabled = fullScreenEnabled,
            alertDurationSeconds = durationSeconds,
            snoozeEnabled = snoozeEnabled,
            priority = priority
        )
    }

    if (showFlashConsent) {
        FlashlightConsentDialog(
            onConfirm = {
                showFlashConsent = false
                flashConsent = true
                onGrantFlashlightConsent(true)
                when (pendingAction) {
                    SoundConfigPendingAction.GRANT_FLASH_AND_ENABLE -> {
                        flashlightEnabled = true
                    }
                    SoundConfigPendingAction.GRANT_FLASH_AND_PREVIEW -> {
                        flashlightEnabled = true
                        onPreview(buildConfig())
                    }
                    else -> Unit
                }
                pendingAction = null
            },
            onDismiss = {
                showFlashConsent = false
                pendingAction = null
            }
        )
    }

    if (showFsConsent) {
        FullScreenConsentDialog(
            onConfirm = {
                showFsConsent = false
                fsConsent = true
                onGrantFullScreenConsent(true)
                when (pendingAction) {
                    SoundConfigPendingAction.GRANT_FULLSCREEN_AND_ENABLE -> {
                        fullScreenEnabled = true
                    }
                    SoundConfigPendingAction.GRANT_FULLSCREEN_AND_PREVIEW -> {
                        fullScreenEnabled = true
                        onPreview(buildConfig())
                    }
                    else -> Unit
                }
                pendingAction = null
            },
            onDismiss = {
                showFsConsent = false
                pendingAction = null
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("sound_alert_config_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = echoString(R.string.sound_alert_config_title, soundName),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = echoString(R.string.sound_alert_config_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // 1. Alert Style selector
                    Text(
                        text = echoString(R.string.sound_alert_style_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AlertStyle.entries.forEach { entry ->
                            FilterChip(
                                selected = style == entry,
                                onClick = {
                                    style = entry
                                    when (entry) {
                                        AlertStyle.STANDARD_NOTIFICATION -> {
                                            notificationEnabled = true
                                            fullScreenEnabled = false
                                            flashlightEnabled = false
                                        }
                                        AlertStyle.FULL_SCREEN_ALERT -> {
                                            if (!fsConsent) {
                                                pendingAction = SoundConfigPendingAction.GRANT_FULLSCREEN_AND_ENABLE
                                                showFsConsent = true
                                            }
                                            fullScreenEnabled = true
                                            notificationEnabled = true
                                        }
                                        AlertStyle.FLASHING_LIGHT -> {
                                            if (!flashConsent && capabilities.hasFlashlightHardware) {
                                                pendingAction = SoundConfigPendingAction.GRANT_FLASH_AND_ENABLE
                                                showFlashConsent = true
                                            }
                                            flashlightEnabled = capabilities.hasFlashlightHardware
                                            notificationEnabled = true
                                            fullScreenEnabled = false
                                        }
                                        AlertStyle.COMBINED -> {
                                            if (!fsConsent) {
                                                pendingAction = SoundConfigPendingAction.GRANT_FULLSCREEN_AND_ENABLE
                                                showFsConsent = true
                                            }
                                            fullScreenEnabled = true
                                            notificationEnabled = true
                                            if (capabilities.hasFlashlightHardware && flashConsent) {
                                                flashlightEnabled = true
                                            }
                                        }
                                    }
                                },
                                label = { Text(echoString(entry.titleRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("config_style_${entry.name}")
                            )
                        }
                    }

                    if (style == AlertStyle.COMBINED) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = echoString(R.string.combined_layer_fullscreen),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Checkbox(
                                checked = fullScreenEnabled,
                                onCheckedChange = { want ->
                                    if (want && !fsConsent) {
                                        pendingAction = SoundConfigPendingAction.GRANT_FULLSCREEN_AND_ENABLE
                                        showFsConsent = true
                                    } else {
                                        fullScreenEnabled = want
                                    }
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = echoString(R.string.combined_layer_notification),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Checkbox(
                                checked = notificationEnabled,
                                onCheckedChange = { notificationEnabled = it }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // 2. Vibration On/Off
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = echoString(R.string.sound_alert_vibrate_toggle_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = echoString(R.string.sound_alert_vibrate_toggle_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = vibrationEnabled,
                            onCheckedChange = { vibrationEnabled = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.testTag("config_vibration_switch")
                        )
                    }

                    // 3. Flashlight On/Off
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = echoString(R.string.sound_alert_flash_toggle_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (capabilities.hasFlashlightHardware) {
                                    echoString(R.string.sound_alert_flash_toggle_desc)
                                } else {
                                    echoString(R.string.status_flash_unavailable)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = flashlightEnabled && capabilities.hasFlashlightHardware,
                            enabled = capabilities.hasFlashlightHardware,
                            onCheckedChange = { want ->
                                if (want && !flashConsent) {
                                    pendingAction = SoundConfigPendingAction.GRANT_FLASH_AND_ENABLE
                                    showFlashConsent = true
                                } else {
                                    flashlightEnabled = want
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.testTag("config_flashlight_switch")
                        )
                    }

                    if (flashlightEnabled || style == AlertStyle.FLASHING_LIGHT) {
                        val statusColors = echoStatusColors()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = statusColors.warningContainer,
                            border = BorderStroke(1.dp, statusColors.warning.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = statusColors.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = echoString(R.string.photosensitive_warning_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = statusColors.onWarningContainer
                                )
                            }
                        }
                    }

                    val fullScreenSelected =
                        style == AlertStyle.FULL_SCREEN_ALERT || (style == AlertStyle.COMBINED && fullScreenEnabled)
                    if (fullScreenSelected && !capabilities.canDisplayOverOtherApps) {
                        SystemStatusNoticeCard(
                            icon = Icons.Rounded.WarningAmber,
                            title = echoString(R.string.status_overlay_blocked_title),
                            body = echoString(R.string.status_overlay_blocked_body),
                            actionLabel = echoString(R.string.action_allow_overlay_apps),
                            onActionClick = { AlertCapabilities.openOverlayPermissionSettings(context) }
                        )
                    }

                    if (fullScreenSelected && !capabilities.canUseFullScreenIntent) {
                        SystemStatusNoticeCard(
                            icon = Icons.Rounded.WarningAmber,
                            title = echoString(R.string.status_fullscreen_blocked_title),
                            body = echoString(R.string.status_fullscreen_blocked_body),
                            actionLabel = echoString(R.string.action_allow_fullscreen_system),
                            onActionClick = { AlertCapabilities.openFullScreenIntentSettings(context) }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // 4. Alert Duration
                    Text(
                        text = echoString(R.string.alert_duration_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(5, 10, 15, 30, 0).forEach { sec ->
                            FilterChip(
                                selected = durationSeconds == sec,
                                onClick = { durationSeconds = sec },
                                label = {
                                    Text(
                                        if (sec == 0) {
                                            echoString(R.string.alert_duration_until_dismissed)
                                        } else {
                                            echoString(R.string.seconds_short, sec)
                                        }
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("config_duration_$sec")
                            )
                        }
                    }

                    // 5. Snooze Availability
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = echoString(R.string.fullscreen_snooze_toggle_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = echoString(R.string.sound_alert_snooze_toggle_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = snoozeEnabled,
                            onCheckedChange = { snoozeEnabled = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.testTag("config_snooze_switch")
                        )
                    }

                    // 6. Notification Priority
                    Text(
                        text = echoString(R.string.alert_priority_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AlertPriority.entries.forEach { level ->
                            FilterChip(
                                selected = priority == level,
                                onClick = { priority = level },
                                label = { Text(echoString(level.labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("config_priority_${level.name}")
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val cfg = buildConfig()
                            if (cfg.effectiveFlashlight() && !flashConsent && capabilities.hasFlashlightHardware) {
                                pendingAction = SoundConfigPendingAction.GRANT_FLASH_AND_PREVIEW
                                showFlashConsent = true
                            } else if (cfg.effectiveFullScreen() && !fsConsent) {
                                pendingAction = SoundConfigPendingAction.GRANT_FULLSCREEN_AND_PREVIEW
                                showFsConsent = true
                            } else {
                                onPreview(cfg)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("config_preview_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(echoString(R.string.action_preview_alert))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text(echoString(R.string.action_cancel))
                        }
                        Button(
                            onClick = { onSave(buildConfig()) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("config_save_button")
                        ) {
                            Text(echoString(R.string.action_update))
                        }
                    }
                }
            }
        }
    }
}
