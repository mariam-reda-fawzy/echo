package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alert.AlertCapabilities
import com.example.alert.AlertCapabilitiesSnapshot
import com.example.data.repository.UserPreferences
import com.example.model.AlertStyle
import com.example.model.CombinedAlertOptions
import com.example.model.FlashSpeed
import com.example.ui.components.EchoLogoMark
import com.example.ui.theme.EchoObsidian
import com.example.ui.theme.EchoWaveViolet
import com.example.ui.theme.echoStatusColors
import com.example.util.echoString

private enum class PendingConsentAction {
    SELECT_FLASH_STYLE,
    ENABLE_COMBINED_FLASH,
    SELECT_FULLSCREEN_STYLE,
    ENABLE_COMBINED_FULLSCREEN,
    PREVIEW_SELECTED_STYLE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomizeAlertsScreen(
    preferences: UserPreferences,
    capabilities: AlertCapabilitiesSnapshot,
    isFlashlightActive: Boolean,
    onGrantFlashlightConsent: (Boolean) -> Unit,
    onGrantFullScreenConsent: (Boolean) -> Unit,
    onPreviewStyle: (
        style: AlertStyle,
        flashDurationSeconds: Int,
        flashSpeed: FlashSpeed,
        fullScreenDurationSeconds: Int,
        snoozeEnabled: Boolean,
        combinedOptions: CombinedAlertOptions,
        flashlightConsentGranted: Boolean,
        fullScreenConsentGranted: Boolean
    ) -> Unit,
    onStopFlashlight: () -> Unit,
    onSave: (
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
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var selectedStyleName by rememberSaveable { mutableStateOf(preferences.defaultAlertStyle.name) }
    var flashEnabled by rememberSaveable { mutableStateOf(preferences.flashlightAlertEnabled) }
    var flashConsent by rememberSaveable { mutableStateOf(preferences.flashlightConsentGranted) }
    var flashDuration by rememberSaveable { mutableIntStateOf(preferences.flashDurationSeconds) }
    var flashSpeedName by rememberSaveable { mutableStateOf(preferences.flashSpeed.name) }

    var fullScreenEnabled by rememberSaveable { mutableStateOf(preferences.fullScreenAlertEnabled) }
    var fullScreenConsent by rememberSaveable { mutableStateOf(preferences.fullScreenConsentGranted) }
    var fullScreenDuration by rememberSaveable { mutableIntStateOf(preferences.fullScreenDurationSeconds) }
    var snoozeEnabled by rememberSaveable { mutableStateOf(preferences.fullScreenSnoozeEnabled) }

    var combinedFullScreen by rememberSaveable { mutableStateOf(preferences.combinedOptions.fullScreen) }
    var combinedFlash by rememberSaveable { mutableStateOf(preferences.combinedOptions.flashlight) }
    var combinedVibration by rememberSaveable { mutableStateOf(preferences.combinedOptions.vibration) }
    var combinedNotification by rememberSaveable { mutableStateOf(preferences.combinedOptions.standardNotification) }

    var showFlashConsentDialog by remember { mutableStateOf(false) }
    var showFullScreenConsentDialog by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<PendingConsentAction?>(null) }

    val selectedStyle = AlertStyle.fromName(selectedStyleName)
    val flashSpeed = FlashSpeed.fromName(flashSpeedName)
    val combinedOptions = CombinedAlertOptions(
        fullScreen = combinedFullScreen,
        flashlight = combinedFlash,
        vibration = combinedVibration,
        standardNotification = combinedNotification
    )

    BackHandler(onBack = onBack)

    val triggerPreviewNow: () -> Unit = {
        onPreviewStyle(
            selectedStyle,
            flashDuration,
            flashSpeed,
            fullScreenDuration,
            snoozeEnabled,
            combinedOptions,
            flashConsent,
            fullScreenConsent
        )
    }

    val requestPreviewWithConsentCheck: () -> Unit = {
        val needsFlashConsent = !flashConsent && capabilities.hasFlashlightHardware &&
            (selectedStyle == AlertStyle.FLASHING_LIGHT || (selectedStyle == AlertStyle.COMBINED && combinedFlash))
        val needsFsConsent = !fullScreenConsent &&
            (selectedStyle == AlertStyle.FULL_SCREEN_ALERT || (selectedStyle == AlertStyle.COMBINED && combinedFullScreen))

        when {
            needsFsConsent -> {
                pendingAction = PendingConsentAction.PREVIEW_SELECTED_STYLE
                showFullScreenConsentDialog = true
            }
            needsFlashConsent -> {
                pendingAction = PendingConsentAction.PREVIEW_SELECTED_STYLE
                showFlashConsentDialog = true
            }
            else -> triggerPreviewNow()
        }
    }

    if (showFlashConsentDialog) {
        FlashlightConsentDialog(
            onConfirm = {
                showFlashConsentDialog = false
                flashConsent = true
                flashEnabled = true
                onGrantFlashlightConsent(true)
                when (pendingAction) {
                    PendingConsentAction.SELECT_FLASH_STYLE -> {
                        selectedStyleName = AlertStyle.FLASHING_LIGHT.name
                    }
                    PendingConsentAction.ENABLE_COMBINED_FLASH -> {
                        combinedFlash = true
                    }
                    PendingConsentAction.PREVIEW_SELECTED_STYLE -> {
                        triggerPreviewNow()
                    }
                    else -> Unit
                }
                pendingAction = null
            },
            onDismiss = {
                showFlashConsentDialog = false
                pendingAction = null
            }
        )
    }

    if (showFullScreenConsentDialog) {
        FullScreenConsentDialog(
            onConfirm = {
                showFullScreenConsentDialog = false
                fullScreenConsent = true
                fullScreenEnabled = true
                onGrantFullScreenConsent(true)
                when (pendingAction) {
                    PendingConsentAction.SELECT_FULLSCREEN_STYLE -> {
                        selectedStyleName = AlertStyle.FULL_SCREEN_ALERT.name
                    }
                    PendingConsentAction.ENABLE_COMBINED_FULLSCREEN -> {
                        combinedFullScreen = true
                    }
                    PendingConsentAction.PREVIEW_SELECTED_STYLE -> {
                        val stillNeedsFlash = !flashConsent && capabilities.hasFlashlightHardware &&
                            selectedStyle == AlertStyle.COMBINED && combinedFlash
                        if (stillNeedsFlash) {
                            showFlashConsentDialog = true
                            return@FullScreenConsentDialog
                        }
                        triggerPreviewNow()
                    }
                    else -> Unit
                }
                pendingAction = null
            },
            onDismiss = {
                showFullScreenConsentDialog = false
                pendingAction = null
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = echoString(R.string.customize_alerts_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("customize_alerts_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = echoString(R.string.action_back)
                        )
                    }
                },
                actions = {
                    EchoLogoMark(
                        size = 38.dp,
                        cornerRadius = 11.dp,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Echo Black-Purple-White Identity Banner
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = EchoObsidian,
                        border = BorderStroke(1.dp, EchoWaveViolet.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            EchoLogoMark(size = 44.dp, cornerRadius = 13.dp)
                            Text(
                                text = echoString(R.string.customize_alerts_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }

                    if (isFlashlightActive) {
                        Button(
                            onClick = onStopFlashlight,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stop_flashlight_preview_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FlashlightOff,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(echoString(R.string.action_stop_flash))
                        }
                    }

                    if (capabilities.isDoNotDisturbActive) {
                        SystemStatusNoticeCard(
                            icon = Icons.Rounded.Shield,
                            title = echoString(R.string.status_dnd_active_title),
                            body = echoString(R.string.status_dnd_active_body)
                        )
                    }

                    // Style A — Standard Notification
                    AlertStyleOptionCard(
                        style = AlertStyle.STANDARD_NOTIFICATION,
                        icon = Icons.Rounded.NotificationsActive,
                        selected = selectedStyle == AlertStyle.STANDARD_NOTIFICATION,
                        onSelect = { selectedStyleName = AlertStyle.STANDARD_NOTIFICATION.name }
                    )

                    // Style B — Full-Screen Alert
                    AlertStyleOptionCard(
                        style = AlertStyle.FULL_SCREEN_ALERT,
                        icon = Icons.Rounded.Fullscreen,
                        selected = selectedStyle == AlertStyle.FULL_SCREEN_ALERT,
                        onSelect = {
                            if (!fullScreenConsent) {
                                pendingAction = PendingConsentAction.SELECT_FULLSCREEN_STYLE
                                showFullScreenConsentDialog = true
                            } else {
                                fullScreenEnabled = true
                                selectedStyleName = AlertStyle.FULL_SCREEN_ALERT.name
                            }
                        }
                    ) {
                        FullScreenStyleDetails(
                            durationSeconds = fullScreenDuration,
                            snoozeEnabled = snoozeEnabled,
                            canUseFullScreenIntent = capabilities.canUseFullScreenIntent,
                            canDisplayOverOtherApps = capabilities.canDisplayOverOtherApps,
                            onDurationSelected = { fullScreenDuration = it },
                            onSnoozeToggle = { snoozeEnabled = it },
                            onOpenSystemSettings = { AlertCapabilities.openFullScreenIntentSettings(context) },
                            onOpenOverlaySettings = { AlertCapabilities.openOverlayPermissionSettings(context) }
                        )
                    }

                    // Style C — Flashing Light
                    AlertStyleOptionCard(
                        style = AlertStyle.FLASHING_LIGHT,
                        icon = Icons.Rounded.FlashlightOn,
                        selected = selectedStyle == AlertStyle.FLASHING_LIGHT,
                        onSelect = {
                            if (!capabilities.hasFlashlightHardware) {
                                selectedStyleName = AlertStyle.FLASHING_LIGHT.name
                            } else if (!flashConsent) {
                                pendingAction = PendingConsentAction.SELECT_FLASH_STYLE
                                showFlashConsentDialog = true
                            } else {
                                flashEnabled = true
                                selectedStyleName = AlertStyle.FLASHING_LIGHT.name
                            }
                        }
                    ) {
                        FlashingStyleDetails(
                            hasHardware = capabilities.hasFlashlightHardware,
                            consentGranted = flashConsent,
                            flashDuration = flashDuration,
                            flashSpeed = flashSpeed,
                            onRequestConsent = {
                                pendingAction = PendingConsentAction.SELECT_FLASH_STYLE
                                showFlashConsentDialog = true
                            },
                            onDurationSelected = { flashDuration = it },
                            onSpeedSelected = { flashSpeedName = it.name }
                        )
                    }

                    // Style D — Combined Alert
                    AlertStyleOptionCard(
                        style = AlertStyle.COMBINED,
                        icon = Icons.Rounded.Layers,
                        selected = selectedStyle == AlertStyle.COMBINED,
                        onSelect = { selectedStyleName = AlertStyle.COMBINED.name }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = echoString(R.string.customize_combined_layers_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            CombinedLayerCheckboxRow(
                                label = echoString(R.string.combined_layer_fullscreen),
                                icon = Icons.Rounded.Fullscreen,
                                checked = combinedFullScreen,
                                onCheckedChange = { want ->
                                    if (want && !fullScreenConsent) {
                                        pendingAction = PendingConsentAction.ENABLE_COMBINED_FULLSCREEN
                                        showFullScreenConsentDialog = true
                                    } else {
                                        if (want) fullScreenEnabled = true
                                        combinedFullScreen = want
                                    }
                                },
                                testTag = "combined_fullscreen_checkbox"
                            )

                            CombinedLayerCheckboxRow(
                                label = echoString(R.string.combined_layer_flashlight),
                                icon = Icons.Rounded.FlashlightOn,
                                checked = combinedFlash && capabilities.hasFlashlightHardware,
                                enabled = capabilities.hasFlashlightHardware,
                                onCheckedChange = { want ->
                                    if (want && !flashConsent) {
                                        pendingAction = PendingConsentAction.ENABLE_COMBINED_FLASH
                                        showFlashConsentDialog = true
                                    } else {
                                        if (want) flashEnabled = true
                                        combinedFlash = want
                                    }
                                },
                                testTag = "combined_flashlight_checkbox"
                            )

                            CombinedLayerCheckboxRow(
                                label = echoString(R.string.combined_layer_vibration),
                                icon = Icons.Rounded.Vibration,
                                checked = combinedVibration,
                                onCheckedChange = { combinedVibration = it },
                                testTag = "combined_vibration_checkbox"
                            )

                            CombinedLayerCheckboxRow(
                                label = echoString(R.string.combined_layer_notification),
                                icon = Icons.Rounded.NotificationsActive,
                                checked = combinedNotification,
                                onCheckedChange = { combinedNotification = it },
                                testTag = "combined_notification_checkbox"
                            )

                            if (combinedFlash) {
                                FlashingStyleDetails(
                                    hasHardware = capabilities.hasFlashlightHardware,
                                    consentGranted = flashConsent,
                                    flashDuration = flashDuration,
                                    flashSpeed = flashSpeed,
                                    onRequestConsent = {
                                        pendingAction = PendingConsentAction.ENABLE_COMBINED_FLASH
                                        showFlashConsentDialog = true
                                    },
                                    onDurationSelected = { flashDuration = it },
                                    onSpeedSelected = { flashSpeedName = it.name }
                                )
                            }

                            if (combinedFullScreen) {
                                FullScreenStyleDetails(
                                    durationSeconds = fullScreenDuration,
                                    snoozeEnabled = snoozeEnabled,
                                    canUseFullScreenIntent = capabilities.canUseFullScreenIntent,
                                    canDisplayOverOtherApps = capabilities.canDisplayOverOtherApps,
                                    onDurationSelected = { fullScreenDuration = it },
                                    onSnoozeToggle = { snoozeEnabled = it },
                                    onOpenSystemSettings = { AlertCapabilities.openFullScreenIntentSettings(context) },
                                    onOpenOverlaySettings = { AlertCapabilities.openOverlayPermissionSettings(context) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Bottom Bar: Preview Selected Style (before saving) + Save Preferences
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = requestPreviewWithConsentCheck,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                            border = BorderStroke(1.3.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_alert_style_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = echoString(R.string.action_preview_style),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Button(
                            onClick = {
                                onSave(
                                    selectedStyle,
                                    flashEnabled,
                                    flashConsent,
                                    flashDuration,
                                    flashSpeed,
                                    fullScreenEnabled,
                                    fullScreenConsent,
                                    fullScreenDuration,
                                    snoozeEnabled,
                                    combinedOptions
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("save_alert_style_button")
                        ) {
                            Text(
                                text = echoString(R.string.action_save_preferences),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertStyleOptionCard(
    style: AlertStyle,
    icon: ImageVector,
    selected: Boolean,
    onSelect: () -> Unit,
    expandedContent: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("alert_style_card_${style.name}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            }
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 3.dp else 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.RadioButton, onClick = onSelect)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = echoString(style.titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = echoString(style.descriptionRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Icon(
                    imageVector = if (selected) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = null,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(24.dp)
                )
            }

            if (expandedContent != null) {
                AnimatedVisibility(visible = selected) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        expandedContent()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullScreenStyleDetails(
    durationSeconds: Int,
    snoozeEnabled: Boolean,
    canUseFullScreenIntent: Boolean,
    canDisplayOverOtherApps: Boolean,
    onDurationSelected: (Int) -> Unit,
    onSnoozeToggle: (Boolean) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!canDisplayOverOtherApps) {
            val statusColors = echoStatusColors()
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = statusColors.warningContainer,
                border = BorderStroke(1.dp, statusColors.warning.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = statusColors.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = echoString(R.string.status_overlay_blocked_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = statusColors.warning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = echoString(R.string.status_overlay_blocked_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColors.onWarningContainer
                    )
                    OutlinedButton(
                        onClick = onOpenOverlaySettings,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, statusColors.warning)
                    ) {
                        Text(
                            text = echoString(R.string.action_allow_overlay_apps),
                            color = statusColors.warning
                        )
                    }
                }
            }
        }

        if (!canUseFullScreenIntent) {
            val statusColors = echoStatusColors()
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = statusColors.warningContainer,
                border = BorderStroke(1.dp, statusColors.warning.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = statusColors.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = echoString(R.string.status_fullscreen_blocked_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = statusColors.warning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = echoString(R.string.status_fullscreen_blocked_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColors.onWarningContainer
                    )
                    OutlinedButton(
                        onClick = onOpenSystemSettings,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, statusColors.warning)
                    ) {
                        Text(
                            text = echoString(R.string.action_allow_fullscreen_system),
                            color = statusColors.warning
                        )
                    }
                }
            }
        }

        Text(
            text = echoString(R.string.alert_duration_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(10, 15, 30, 0).forEach { sec ->
                val selected = durationSeconds == sec
                FilterChip(
                    selected = selected,
                    onClick = { onDurationSelected(sec) },
                    label = {
                        Text(
                            text = if (sec == 0) {
                                echoString(R.string.alert_duration_until_dismissed)
                            } else {
                                echoString(R.string.seconds_short, sec)
                            }
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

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
                    text = echoString(R.string.fullscreen_snooze_toggle_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = snoozeEnabled,
                onCheckedChange = onSnoozeToggle,
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("customize_fullscreen_snooze_switch")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlashingStyleDetails(
    hasHardware: Boolean,
    consentGranted: Boolean,
    flashDuration: Int,
    flashSpeed: FlashSpeed,
    onRequestConsent: () -> Unit,
    onDurationSelected: (Int) -> Unit,
    onSpeedSelected: (FlashSpeed) -> Unit
) {
    val statusColors = echoStatusColors()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Mandatory photosensitive safety warning card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = statusColors.warningContainer,
            border = BorderStroke(1.dp, statusColors.warning.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("photosensitive_warning_banner")
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = statusColors.warning,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = echoString(R.string.photosensitive_warning_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = statusColors.warning,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = echoString(R.string.photosensitive_warning_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColors.onWarningContainer
                    )
                }
            }
        }

        if (!hasHardware) {
            Text(
                text = echoString(R.string.status_flash_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("flash_hardware_unavailable_label")
            )
        } else {
            if (!consentGranted) {
                OutlinedButton(
                    onClick = onRequestConsent,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("grant_flashlight_consent_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlashlightOn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(echoString(R.string.action_allow))
                }
            }

            Text(
                text = echoString(R.string.flash_speed_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FlashSpeed.entries.forEach { speed ->
                    FilterChip(
                        selected = flashSpeed == speed,
                        onClick = { onSpeedSelected(speed) },
                        label = { Text(echoString(speed.labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("flash_speed_${speed.name}")
                    )
                }
            }

            Text(
                text = echoString(R.string.flash_duration_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(5, 10, 15, 30).forEach { sec ->
                    FilterChip(
                        selected = flashDuration == sec,
                        onClick = { onDurationSelected(sec) },
                        label = { Text(echoString(R.string.seconds_short, sec)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("flash_duration_${sec}s")
                    )
                }
            }
        }
    }
}

@Composable
private fun CombinedLayerCheckboxRow(
    label: String,
    icon: ImageVector,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = { onCheckedChange(!checked) })
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Checkbox(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun FlashlightConsentDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.FlashlightOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = echoString(R.string.flashlight_consent_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = echoString(R.string.flashlight_consent_body),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_flashlight_consent")
            ) {
                Text(echoString(R.string.action_allow))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(echoString(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun FullScreenConsentDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Fullscreen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = echoString(R.string.fullscreen_consent_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = echoString(R.string.fullscreen_consent_body),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_fullscreen_consent")
            ) {
                Text(echoString(R.string.action_allow))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(echoString(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun SystemStatusNoticeCard(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onActionClick != null) {
                OutlinedButton(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
