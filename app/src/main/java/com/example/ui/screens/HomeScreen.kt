package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.ListeningState
import com.example.audio.ModelLoadState
import com.example.data.local.CustomSoundEntity
import com.example.data.local.DetectionRecord
import com.example.model.SoundCategory
import com.example.ui.SoundAwareUiState
import com.example.ui.components.ActiveAlertBanner
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CustomSoundIconBadge
import com.example.ui.components.EchoListeningVisualizer
import com.example.ui.components.EchoLogoMark
import com.example.ui.components.SoundTypePill
import com.example.ui.theme.EchoWaveViolet
import com.example.ui.theme.echoStatusColors
import com.example.util.LocalEchoLocale
import com.example.util.LocaleHelper
import com.example.util.echoString
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    uiState: SoundAwareUiState,
    hasMicPermission: Boolean,
    micPermissionDeniedPermanently: Boolean,
    onStartListeningClick: () -> Unit,
    onStopListeningClick: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRetryModelSetup: () -> Unit,
    onExpandAlert: () -> Unit,
    onDismissAlert: () -> Unit,
    onNavigateToMySounds: () -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier,
    onSnoozeAlert: (String) -> Unit = {},
    onStopFlashlight: () -> Unit = {},
    onOpenFullScreenIntentSettings: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenBatterySettings: () -> Unit = {},
    onOpenOverlaySettings: () -> Unit = {}
) {
    val monitoring = uiState.monitoring
    val isListening = monitoring.listeningState is ListeningState.Listening
    val isPreparing = monitoring.listeningState is ListeningState.Preparing

    val activePredefined = SoundCategory.entries.filter { it.id in uiState.preferences.enabledCategoryIds }
    val activeCustom = uiState.customSounds.filter { it.isEnabled && it.isReady && File(it.filePath).exists() }
    val totalActiveSounds = activePredefined.size + activeCustom.size

    val greetingRes = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> R.string.greeting_morning
            hour < 18 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        }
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Echo Brand Header + Welcoming Greeting
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EchoLogoMark(size = 48.dp, cornerRadius = 14.dp)
                    Column {
                        Text(
                            text = echoString(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = echoString(R.string.app_slogan),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("home_brand_slogan")
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = echoString(greetingRes),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = echoString(R.string.greeting_welcome_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 2. Active Visual Alert Banner (if any sound was detected)
            ActiveAlertBanner(
                alert = monitoring.activeAlert,
                isFlashlightActive = monitoring.isFlashlightActive,
                onExpand = onExpandAlert,
                onDismiss = onDismissAlert,
                onSnooze = { monitoring.activeAlert?.let { onSnoozeAlert(it.soundKey) } },
                onStopFlashlight = onStopFlashlight
            )

            // 3. Setup / Error Feedback Card if needed
            SetupFeedbackSection(
                modelState = monitoring.modelState,
                listeningState = monitoring.listeningState,
                onRetry = onRetryModelSetup
            )

            // 4. Microphone Permission Prompt (only shown if denied)
            if (!hasMicPermission && micPermissionDeniedPermanently) {
                MicPermissionCard(
                    onRequestPermission = onRequestMicPermission,
                    onOpenSettings = onOpenAppSettings
                )
            }

            // 4B. Background & Lock-Screen Alert Readiness Checklist (shown when permissions/battery limit background alerts)
            val capabilities = uiState.capabilities
            val needOverlayForUnlockedFullScreen =
                uiState.preferences.fullScreenAlertEnabled && !capabilities.canDisplayOverOtherApps
            if (!capabilities.canUseFullScreenIntent ||
                !capabilities.canPostNotifications ||
                !capabilities.isIgnoringBatteryOptimizations ||
                needOverlayForUnlockedFullScreen
            ) {
                BackgroundAlertReadinessCard(
                    canUseFullScreenIntent = capabilities.canUseFullScreenIntent,
                    canPostNotifications = capabilities.canPostNotifications,
                    isIgnoringBatteryOptimizations = capabilities.isIgnoringBatteryOptimizations,
                    needOverlayPermission = needOverlayForUnlockedFullScreen,
                    onOpenFullScreenIntentSettings = onOpenFullScreenIntentSettings,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onOpenOverlaySettings = onOpenOverlaySettings
                )
            }

            // 5. Primary Listening Status & Control Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    width = if (isListening) 1.5.dp else 1.dp,
                    color = if (isListening) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isListening) 4.dp else 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Accessible Status Pill (Icon + Clear Text — never color alone)
                    ListeningStatusBadge(
                        listeningState = monitoring.listeningState,
                        modifier = Modifier.testTag("listening_status_indicator")
                    )

                    // Calm Acoustic Wave Visualizer
                    EchoListeningVisualizer(
                        listeningState = monitoring.listeningState,
                        audioLevel = monitoring.audioLevel
                    )

                    // Plain-language status message
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = when (monitoring.listeningState) {
                                is ListeningState.Listening -> echoString(R.string.status_listening_desc)
                                is ListeningState.Preparing -> echoString(R.string.status_initializing_desc)
                                is ListeningState.Error -> echoString(R.string.error_mic_busy)
                                is ListeningState.Idle -> echoString(R.string.status_idle_desc)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        if (isListening) {
                            val hearingAudio = monitoring.audioLevel > 0.14f
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Hearing,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (hearingAudio) {
                                            echoString(R.string.home_sound_level_active)
                                        } else {
                                            echoString(R.string.home_sound_level_quiet)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = echoString(R.string.home_background_active_banner),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("home_background_active_banner")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Large, Unmistakable Primary Start / Stop Button (56dp+ comfortable target)
                    if (isListening || isPreparing) {
                        Button(
                            onClick = onStopListeningClick,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(vertical = 16.dp, horizontal = 20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stop_listening_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = echoString(R.string.action_stop_listening),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Button(
                            onClick = onStartListeningClick,
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(vertical = 16.dp, horizontal = 20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_listening_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = echoString(R.string.action_start_listening),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 6. Monitored Sounds Summary Section
            MonitoredSoundsCard(
                activePredefined = activePredefined,
                activeCustom = activeCustom,
                totalActive = totalActiveSounds,
                onManageClick = onNavigateToMySounds
            )

            // 7. Recent Detections Section + Shortcut to Full History
            RecentDetectionsCard(
                recentDetections = uiState.recentDetections,
                onViewAllHistoryClick = onNavigateToHistory
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ListeningStatusBadge(
    listeningState: ListeningState,
    modifier: Modifier = Modifier
) {
    val statusColors = echoStatusColors()
    val (bgColor, tintColor, icon, label) = when (listeningState) {
        is ListeningState.Listening -> StatusBadgeStyle(
            bgColor = statusColors.successContainer,
            tintColor = statusColors.success,
            icon = Icons.Rounded.CheckCircle,
            label = echoString(R.string.status_listening)
        )
        is ListeningState.Preparing -> StatusBadgeStyle(
            bgColor = MaterialTheme.colorScheme.primaryContainer,
            tintColor = MaterialTheme.colorScheme.primary,
            icon = Icons.Rounded.HourglassTop,
            label = echoString(R.string.status_initializing)
        )
        is ListeningState.Error -> StatusBadgeStyle(
            bgColor = MaterialTheme.colorScheme.errorContainer,
            tintColor = MaterialTheme.colorScheme.error,
            icon = Icons.Rounded.ErrorOutline,
            label = echoString(R.string.status_attention_needed)
        )
        is ListeningState.Idle -> StatusBadgeStyle(
            bgColor = MaterialTheme.colorScheme.surfaceVariant,
            tintColor = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Rounded.PauseCircleOutline,
            label = echoString(R.string.status_idle)
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tintColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = tintColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitoredSoundsCard(
    activePredefined: List<SoundCategory>,
    activeCustom: List<CustomSoundEntity>,
    totalActive: Int,
    onManageClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monitored_sounds_card"),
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = echoString(R.string.home_monitored_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = echoString(R.string.home_monitored_summary, totalActive),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                TextButton(
                    onClick = onManageClick,
                    modifier = Modifier.testTag("home_manage_sounds_button")
                ) {
                    Text(
                        text = echoString(R.string.action_manage),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (totalActive == 0) {
                val statusColors = echoStatusColors()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = statusColors.warningContainer,
                    border = BorderStroke(1.dp, statusColors.warning.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = statusColors.warning
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = echoString(R.string.home_no_sounds_warning_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = statusColors.warning,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = echoString(R.string.home_no_sounds_warning_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.onWarningContainer
                            )
                        }
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeCustom.forEach { sound ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = sound.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    activePredefined.forEach { category ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    tint = category.accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = echoString(category.nameRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentDetectionsCard(
    recentDetections: List<DetectionRecord>,
    onViewAllHistoryClick: () -> Unit
) {
    val echoLocale = LocalEchoLocale.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recent_detections_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = echoString(R.string.home_recent_detections_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onViewAllHistoryClick,
                    modifier = Modifier.testTag("view_history_link")
                ) {
                    Text(
                        text = echoString(R.string.action_view_all),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (recentDetections.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = echoString(R.string.home_no_detections_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = echoString(R.string.home_no_detections_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    recentDetections.forEach { record ->
                        val category = SoundCategory.fromId(record.categoryId)
                        val displayName = category?.let { echoString(it.nameRes) } ?: record.soundName
                        val isCustom = category == null

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (category != null) {
                                CategoryIconBadge(category = category, size = 44.dp, iconSize = 22.dp)
                            } else {
                                CustomSoundIconBadge(
                                    contentDescription = displayName,
                                    size = 44.dp,
                                    iconSize = 22.dp
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = LocaleHelper.formatDateTime(record.timestampMillis, echoLocale.language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            SoundTypePill(isCustom = isCustom)
                        }
                    }
                }

                OutlinedButton(
                    onClick = onViewAllHistoryClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_view_all_history_button")
                ) {
                    Text(
                        text = echoString(R.string.home_view_all_history),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupFeedbackSection(
    modelState: ModelLoadState,
    listeningState: ListeningState,
    onRetry: () -> Unit
) {
    if (modelState is ModelLoadState.Downloading) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("model_downloading_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = echoString(R.string.status_downloading_model),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${(modelState.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { modelState.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer
                )
                Text(
                    text = echoString(R.string.status_downloading_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    val hasError = listeningState is ListeningState.Error || modelState is ModelLoadState.Error
    if (hasError) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("engine_error_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.30f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = echoString(R.string.error_generic_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = echoString(R.string.error_mic_busy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("retry_model_setup_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(echoString(R.string.action_retry))
                }
            }
        }
    }
}

@Composable
private fun MicPermissionCard(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mic_permission_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MicOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = echoString(R.string.mic_permission_required_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = echoString(R.string.mic_permission_required_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("grant_mic_permission_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(echoString(R.string.action_grant_permission))
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("open_app_settings_button")
                ) {
                    Text(echoString(R.string.action_open_settings))
                }
            }
        }
    }
}

private data class StatusBadgeStyle(
    val bgColor: androidx.compose.ui.graphics.Color,
    val tintColor: androidx.compose.ui.graphics.Color,
    val icon: ImageVector,
    val label: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackgroundAlertReadinessCard(
    canUseFullScreenIntent: Boolean,
    canPostNotifications: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    needOverlayPermission: Boolean,
    onOpenFullScreenIntentSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    val statusColors = echoStatusColors()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_background_readiness_card"),
        shape = RoundedCornerShape(22.dp),
        color = statusColors.warningContainer,
        border = BorderStroke(1.dp, statusColors.warning.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = statusColors.warning,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = echoString(R.string.home_setup_checklist_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = statusColors.onWarningContainer,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = echoString(R.string.home_setup_checklist_body),
                style = MaterialTheme.typography.bodySmall,
                color = statusColors.onWarningContainer
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (needOverlayPermission) {
                    OutlinedButton(
                        onClick = onOpenOverlaySettings,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, statusColors.warning),
                        modifier = Modifier.testTag("home_fix_overlay_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = null,
                            tint = statusColors.onWarningContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = echoString(R.string.action_allow_overlay_apps),
                            color = statusColors.onWarningContainer
                        )
                    }
                }
                if (!canUseFullScreenIntent) {
                    OutlinedButton(
                        onClick = onOpenFullScreenIntentSettings,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, statusColors.warning),
                        modifier = Modifier.testTag("home_fix_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = null,
                            tint = statusColors.onWarningContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = echoString(R.string.action_allow_fullscreen_system),
                            color = statusColors.onWarningContainer
                        )
                    }
                }
                if (!canPostNotifications) {
                    OutlinedButton(
                        onClick = onOpenNotificationSettings,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, statusColors.warning),
                        modifier = Modifier.testTag("home_fix_notifications_button")
                    ) {
                        Text(
                            text = echoString(R.string.action_open_notification_settings),
                            color = statusColors.onWarningContainer
                        )
                    }
                }
                if (!isIgnoringBatteryOptimizations) {
                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, statusColors.warning),
                        modifier = Modifier.testTag("home_fix_battery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = statusColors.onWarningContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = echoString(R.string.action_open_battery_settings),
                            color = statusColors.onWarningContainer
                        )
                    }
                }
            }
        }
    }
}
