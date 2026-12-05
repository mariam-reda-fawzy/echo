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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alert.AlertCapabilitiesSnapshot
import com.example.audio.LiveCustomTestStatus
import com.example.data.local.CustomSoundEntity
import com.example.model.AlertStyle
import com.example.model.SoundAlertConfig
import com.example.model.SoundCategory
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CustomSoundIconBadge
import com.example.ui.components.EchoLogoMark
import com.example.ui.components.SoundTypePill
import com.example.ui.theme.echoStatusColors
import com.example.util.LocalEchoLocale
import com.example.util.LocaleHelper
import com.example.util.echoString
import java.io.File

private enum class MySoundsSectionFilter {
    ALL,
    CUSTOM,
    PREDEFINED
}

@Composable
fun MySoundsScreen(
    enabledCategoryIds: Set<String>,
    categoryAlertConfigs: Map<String, SoundAlertConfig>,
    customSounds: List<CustomSoundEntity>,
    capabilities: AlertCapabilitiesSnapshot,
    flashlightConsentGranted: Boolean,
    fullScreenConsentGranted: Boolean,
    liveCustomTest: LiveCustomTestStatus?,
    playingCustomSoundId: Long?,
    onToggleCategory: (SoundCategory, Boolean) -> Unit,
    onSetAllCategories: (Boolean) -> Unit,
    onSaveCategoryAlertConfig: (SoundCategory, SoundAlertConfig) -> Unit,
    onSaveCustomAlertConfig: (CustomSoundEntity, SoundAlertConfig) -> Unit,
    onGrantFlashlightConsent: (Boolean) -> Unit,
    onGrantFullScreenConsent: (Boolean) -> Unit,
    onPreviewSoundAlert: (SoundCategory?, CustomSoundEntity?, SoundAlertConfig) -> Unit,
    onAddCustomSoundClick: () -> Unit,
    onEditCustomSoundClick: (CustomSoundEntity) -> Unit,
    onToggleCustomEnabled: (CustomSoundEntity, Boolean) -> Unit,
    onDeleteCustomSound: (CustomSoundEntity) -> Unit,
    onPlayCustomSound: (CustomSoundEntity) -> Unit,
    onStartLiveTest: (CustomSoundEntity) -> Unit,
    onStopLiveTest: () -> Unit,
    onTriggerAlertPreview: (CustomSoundEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by rememberSaveable { mutableStateOf(MySoundsSectionFilter.ALL) }
    var deletingSound by remember { mutableStateOf<CustomSoundEntity?>(null) }
    var testingSound by remember { mutableStateOf<CustomSoundEntity?>(null) }
    var configuringCategory by remember { mutableStateOf<SoundCategory?>(null) }
    var configuringCustomSound by remember { mutableStateOf<CustomSoundEntity?>(null) }

    val activeBuiltInCount = enabledCategoryIds.size
    val activeCustomCount = customSounds.count { it.isEnabled && it.isReady && File(it.filePath).exists() }
    val allBuiltInEnabled = enabledCategoryIds.size == SoundCategory.entries.size

    deletingSound?.let { soundToDelete ->
        AlertDialog(
            onDismissRequest = { deletingSound = null },
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = echoString(R.string.custom_delete_title, soundToDelete.name),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = echoString(R.string.custom_delete_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomSound(soundToDelete)
                        deletingSound = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_custom_sound")
                ) {
                    Text(echoString(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSound = null }) {
                    Text(echoString(R.string.action_cancel))
                }
            }
        )
    }

    testingSound?.let { soundToTest ->
        TestCustomSoundDialog(
            sound = soundToTest,
            liveTestStatus = liveCustomTest,
            isPlayingSample = playingCustomSoundId == soundToTest.id,
            onStartLiveTest = { onStartLiveTest(soundToTest) },
            onStopLiveTest = onStopLiveTest,
            onPlaySample = { onPlayCustomSound(soundToTest) },
            onTriggerAlertPreview = { onTriggerAlertPreview(soundToTest) },
            onDismiss = {
                onStopLiveTest()
                testingSound = null
            }
        )
    }

    configuringCategory?.let { category ->
        val currentConfig = categoryAlertConfigs[category.id] ?: SoundAlertConfig.defaultForCategory(category)
        SoundAlertConfigDialog(
            soundName = echoString(category.nameRes),
            initialConfig = currentConfig,
            capabilities = capabilities,
            flashlightConsentGranted = flashlightConsentGranted,
            fullScreenConsentGranted = fullScreenConsentGranted,
            onGrantFlashlightConsent = onGrantFlashlightConsent,
            onGrantFullScreenConsent = onGrantFullScreenConsent,
            onPreview = { cfg -> onPreviewSoundAlert(category, null, cfg) },
            onSave = { cfg ->
                onSaveCategoryAlertConfig(category, cfg)
                configuringCategory = null
            },
            onDismiss = { configuringCategory = null }
        )
    }

    configuringCustomSound?.let { customSound ->
        SoundAlertConfigDialog(
            soundName = customSound.name,
            initialConfig = customSound.toAlertConfig(),
            capabilities = capabilities,
            flashlightConsentGranted = flashlightConsentGranted,
            fullScreenConsentGranted = fullScreenConsentGranted,
            onGrantFlashlightConsent = onGrantFlashlightConsent,
            onGrantFullScreenConsent = onGrantFullScreenConsent,
            onPreview = { cfg -> onPreviewSoundAlert(null, customSound, cfg) },
            onSave = { cfg ->
                onSaveCustomAlertConfig(customSound, cfg)
                configuringCustomSound = null
            },
            onDismiss = { configuringCustomSound = null }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Add Custom Sound CTA + Clean Filter Chips
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = echoString(R.string.my_sounds_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = echoString(R.string.my_sounds_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = echoString(R.string.my_sounds_summary, activeBuiltInCount, activeCustomCount),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        onClick = onAddCustomSoundClick,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(vertical = 15.dp, horizontal = 18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_custom_sound_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = echoString(R.string.action_add_custom_sound),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilter == MySoundsSectionFilter.ALL,
                            onClick = { selectedFilter = MySoundsSectionFilter.ALL },
                            label = { Text(echoString(R.string.my_sounds_filter_all)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("my_sounds_filter_all")
                        )
                        FilterChip(
                            selected = selectedFilter == MySoundsSectionFilter.PREDEFINED,
                            onClick = { selectedFilter = MySoundsSectionFilter.PREDEFINED },
                            label = { Text(echoString(R.string.my_sounds_filter_predefined)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("my_sounds_filter_predefined")
                        )
                        FilterChip(
                            selected = selectedFilter == MySoundsSectionFilter.CUSTOM,
                            onClick = { selectedFilter = MySoundsSectionFilter.CUSTOM },
                            label = { Text(echoString(R.string.my_sounds_filter_custom)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("my_sounds_filter_custom")
                        )
                    }
                }
            }

            // Custom Sounds Section (clearly distinguished visually)
            if (selectedFilter == MySoundsSectionFilter.ALL || selectedFilter == MySoundsSectionFilter.CUSTOM) {
                item(key = "section_custom_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = echoString(R.string.my_sounds_section_custom),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            SoundTypePill(isCustom = true)
                        }
                    }
                }

                if (customSounds.isEmpty()) {
                    item(key = "custom_empty_card") {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("my_sounds_empty_state")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = echoString(R.string.my_sounds_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = echoString(R.string.my_sounds_empty_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        EchoLogoMark(size = 22.dp, cornerRadius = 6.dp)
                                        Text(
                                            text = echoString(R.string.app_slogan),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.testTag("my_sounds_empty_slogan")
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = customSounds,
                        key = { "custom_${it.id}" }
                    ) { sound ->
                        CustomSoundCard(
                            sound = sound,
                            isPlaying = playingCustomSoundId == sound.id,
                            onToggleEnabled = { enabled -> onToggleCustomEnabled(sound, enabled) },
                            onConfigureAlert = { configuringCustomSound = sound },
                            onPlay = { onPlayCustomSound(sound) },
                            onTest = { testingSound = sound },
                            onEdit = { onEditCustomSoundClick(sound) },
                            onDelete = { deletingSound = sound }
                        )
                    }
                }
            }

            // Predefined / Built-in Sounds Section
            if (selectedFilter == MySoundsSectionFilter.ALL || selectedFilter == MySoundsSectionFilter.PREDEFINED) {
                item(key = "section_predefined_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = echoString(R.string.my_sounds_section_predefined),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            SoundTypePill(isCustom = false)
                        }

                        TextButton(
                            onClick = { onSetAllCategories(!allBuiltInEnabled) },
                            modifier = Modifier.testTag("toggle_all_sounds_button")
                        ) {
                            Text(
                                text = if (allBuiltInEnabled) {
                                    echoString(R.string.action_disable_all)
                                } else {
                                    echoString(R.string.action_enable_all)
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                items(
                    items = SoundCategory.entries,
                    key = { "predefined_${it.id}" }
                ) { category ->
                    val isEnabled = category.id in enabledCategoryIds
                    val alertConfig = categoryAlertConfigs[category.id]
                        ?: SoundAlertConfig.defaultForCategory(category)
                    PredefinedSoundCard(
                        category = category,
                        alertConfig = alertConfig,
                        enabled = isEnabled,
                        onToggle = { checked -> onToggleCategory(category, checked) },
                        onConfigureAlert = { configuringCategory = category }
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

private fun iconForAlertStyle(style: AlertStyle): ImageVector {
    return when (style) {
        AlertStyle.STANDARD_NOTIFICATION -> Icons.Rounded.NotificationsActive
        AlertStyle.FULL_SCREEN_ALERT -> Icons.Rounded.Fullscreen
        AlertStyle.FLASHING_LIGHT -> Icons.Rounded.FlashlightOn
        AlertStyle.COMBINED -> Icons.Rounded.Layers
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PredefinedSoundCard(
    category: SoundCategory,
    alertConfig: SoundAlertConfig,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onConfigureAlert: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sound_card_${category.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (enabled) 1.5.dp else 1.dp,
            color = if (enabled) {
                category.accentColor.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (enabled) 1.dp else 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Switch, onClick = { onToggle(!enabled) }),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CategoryIconBadge(category = category, size = 48.dp, iconSize = 24.dp)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = echoString(category.nameRes),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (category.isHighPriority) {
                            val statusColors = echoStatusColors()
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = statusColors.urgentContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PriorityHigh,
                                        contentDescription = null,
                                        tint = statusColors.urgent,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = echoString(R.string.badge_urgent),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColors.urgent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = echoString(category.descriptionRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("sound_switch_${category.id}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SoundMetaPill(
                        icon = iconForAlertStyle(alertConfig.alertStyle),
                        label = echoString(alertConfig.alertStyle.titleRes)
                    )
                    if (alertConfig.effectiveFlashlight()) {
                        SoundMetaPill(
                            icon = Icons.Rounded.FlashlightOn,
                            label = echoString(R.string.sound_alert_flash_toggle_title)
                        )
                    }
                    if (alertConfig.vibrationEnabled) {
                        SoundMetaPill(
                            icon = Icons.Rounded.Vibration,
                            label = echoString(R.string.custom_vibrate_on)
                        )
                    }
                }

                TextButton(
                    onClick = onConfigureAlert,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("configure_sound_alert_${category.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = echoString(R.string.action_configure_alert),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomSoundCard(
    sound: CustomSoundEntity,
    isPlaying: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onConfigureAlert: () -> Unit,
    onPlay: () -> Unit,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val alertConfig = remember(sound) { sound.toAlertConfig() }
    val echoLocale = LocalEchoLocale.current
    val fileExists = remember(sound.filePath) { File(sound.filePath).exists() }
    val readyForDetection = sound.isReady && fileExists && sound.featureSignatureCsv.isNotBlank()
    val durationLabel = LocaleHelper.formatDurationSeconds(sound.durationMs, echoLocale.language)
    val isImported = sound.sourceType == CustomSoundEntity.SOURCE_IMPORTED

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_sound_card_${sound.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (sound.isEnabled && readyForDetection) 1.5.dp else 1.dp,
            color = if (sound.isEnabled && readyForDetection) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (sound.isEnabled) 2.dp else 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CustomSoundIconBadge(
                    contentDescription = sound.name,
                    size = 48.dp,
                    iconSize = 24.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = sound.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val statusColors = echoStatusColors()
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (readyForDetection) statusColors.successContainer else statusColors.warningContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (readyForDetection) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.WarningAmber
                                    },
                                    contentDescription = null,
                                    tint = if (readyForDetection) statusColors.success else statusColors.warning,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (readyForDetection) {
                                        echoString(R.string.custom_sound_ready)
                                    } else {
                                        echoString(R.string.custom_sound_not_ready)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (readyForDetection) statusColors.onSuccessContainer else statusColors.onWarningContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Text(
                            text = "• ${echoString(R.string.duration_seconds_short, durationLabel)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Switch(
                    checked = sound.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    enabled = readyForDetection,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("custom_sound_switch_${sound.id}")
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SoundMetaPill(
                    icon = if (isImported) Icons.Rounded.AudioFile else Icons.Rounded.Mic,
                    label = if (isImported) {
                        echoString(R.string.custom_source_imported)
                    } else {
                        echoString(R.string.custom_source_recorded)
                    }
                )
                SoundMetaPill(
                    icon = iconForAlertStyle(alertConfig.alertStyle),
                    label = echoString(alertConfig.alertStyle.titleRes)
                )
                if (alertConfig.effectiveFlashlight()) {
                    SoundMetaPill(
                        icon = Icons.Rounded.FlashlightOn,
                        label = echoString(R.string.sound_alert_flash_toggle_title)
                    )
                }
                SoundMetaPill(
                    icon = if (sound.notificationEnabled) {
                        Icons.Rounded.NotificationsActive
                    } else {
                        Icons.Rounded.NotificationsOff
                    },
                    label = if (sound.notificationEnabled) {
                        echoString(R.string.custom_notify_on)
                    } else {
                        echoString(R.string.custom_notify_off)
                    }
                )
                SoundMetaPill(
                    icon = Icons.Rounded.Vibration,
                    label = if (sound.vibrationEnabled) {
                        echoString(R.string.custom_vibrate_on)
                    } else {
                        echoString(R.string.custom_vibrate_off)
                    }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onTest,
                        enabled = readyForDetection,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("test_custom_sound_${sound.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Hearing,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = echoString(R.string.action_test),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    TextButton(
                        onClick = onPlay,
                        enabled = readyForDetection && !isPlaying,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("play_custom_sound_${sound.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = if (isPlaying) {
                                echoString(R.string.action_playing)
                            } else {
                                echoString(R.string.action_play)
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = onConfigureAlert,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("configure_sound_alert_${sound.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = echoString(R.string.action_configure_alert),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = echoString(R.string.action_configure_alert),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    TextButton(
                        onClick = onEdit,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("edit_custom_sound_${sound.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = echoString(R.string.action_edit),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = echoString(R.string.action_edit),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("delete_custom_sound_${sound.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = echoString(R.string.action_delete),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundMetaPill(
    icon: ImageVector,
    label: String
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
