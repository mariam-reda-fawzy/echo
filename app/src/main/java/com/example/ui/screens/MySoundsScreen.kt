package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.LiveCustomTestStatus
import com.example.data.local.CustomSoundEntity
import com.example.ui.CustomSampleEditorState
import com.example.ui.components.CustomSoundIconBadge
import com.example.ui.theme.ActiveTeal
import com.example.ui.theme.ActiveTealContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import java.io.File
import kotlin.math.roundToInt

@Composable
fun MySoundsScreen(
    customSounds: List<CustomSoundEntity>,
    editorState: CustomSampleEditorState,
    liveCustomTest: LiveCustomTestStatus?,
    playingCustomSoundId: Long?,
    onStartSampleRecording: () -> Unit,
    onStopSampleRecording: () -> Unit,
    onLaunchAudioImporter: () -> Unit,
    onPlayDraftSample: (String) -> Unit,
    onSaveCustomSound: (
        existing: CustomSoundEntity?,
        name: String,
        filePath: String,
        durationMs: Long,
        sourceType: String,
        signatureCsv: String,
        vibrationEnabled: Boolean,
        notificationEnabled: Boolean,
        confidenceThreshold: Float,
        cooldownSeconds: Int
    ) -> Unit,
    onDismissEditor: (discardTempPath: String?) -> Unit,
    onToggleEnabled: (CustomSoundEntity, Boolean) -> Unit,
    onDeleteCustomSound: (CustomSoundEntity) -> Unit,
    onPlayCustomSound: (CustomSoundEntity) -> Unit,
    onStartLiveTest: (CustomSoundEntity) -> Unit,
    onStopLiveTest: () -> Unit,
    onTriggerAlertPreview: (CustomSoundEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingSound by remember { mutableStateOf<CustomSoundEntity?>(null) }
    var deletingSound by remember { mutableStateOf<CustomSoundEntity?>(null) }
    var testingSound by remember { mutableStateOf<CustomSoundEntity?>(null) }

    val activeReadyCount = customSounds.count { it.isEnabled && it.isReady && File(it.filePath).exists() }

    // Add / Edit Custom Sound Dialog
    if (showAddDialog || editingSound != null) {
        val target = editingSound
        AddEditCustomSoundDialog(
            existingSound = target,
            editorState = editorState,
            onStartRecording = onStartSampleRecording,
            onStopRecording = onStopSampleRecording,
            onImportAudioClick = onLaunchAudioImporter,
            onPlayDraft = onPlayDraftSample,
            onSave = { name, path, durationMs, sourceType, sigCsv, vib, notif, threshold, cooldown ->
                onSaveCustomSound(
                    target,
                    name,
                    path,
                    durationMs,
                    sourceType,
                    sigCsv,
                    vib,
                    notif,
                    threshold,
                    cooldown
                )
                showAddDialog = false
                editingSound = null
            },
            onDismiss = { unsavedPath ->
                onDismissEditor(unsavedPath)
                showAddDialog = false
                editingSound = null
            }
        )
    }

    // Delete Confirmation Dialog
    deletingSound?.let { soundToDelete ->
        AlertDialog(
            onDismissRequest = { deletingSound = null },
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Delete \"${soundToDelete.name}\"?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "This removes the custom sound and its saved audio recording from your device.",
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
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSound = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Live Test Custom Sound Dialog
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
            // Header + Add Custom Sound CTA
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.my_sounds_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "$activeReadyCount of ${customSounds.size} custom ${if (customSounds.size == 1) "sound" else "sounds"} active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.my_sounds_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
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
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_add_custom_sound),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // On-Device Acoustic Feature Matching Info Card
            item(key = "feature_matching_info") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Local Feature Matching (Alongside YAMNet)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Custom sounds use on-device MFCC & spectral similarity matching on the same microphone stream as YAMNet. All recordings remain strictly in private app storage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.90f)
                            )
                        }
                    }
                }
            }

            if (customSounds.isEmpty()) {
                item(key = "empty_state") {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .testTag("my_sounds_empty_state")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.my_sounds_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.my_sounds_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(
                    items = customSounds,
                    key = { it.id }
                ) { sound ->
                    CustomSoundItemCard(
                        sound = sound,
                        isPlaying = playingCustomSoundId == sound.id,
                        onToggleEnabled = { enabled -> onToggleEnabled(sound, enabled) },
                        onPlay = { onPlayCustomSound(sound) },
                        onTest = { testingSound = sound },
                        onEdit = { editingSound = sound },
                        onDelete = { deletingSound = sound }
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomSoundItemCard(
    sound: CustomSoundEntity,
    isPlaying: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onPlay: () -> Unit,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val fileExists = remember(sound.filePath) { File(sound.filePath).exists() }
    val readyForDetection = sound.isReady && fileExists && sound.featureSignatureCsv.isNotBlank()
    val thresholdPct = (sound.confidenceThreshold * 100f).roundToInt()
    val durationSec = "%.1fs".format(sound.durationMs / 1000f)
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
                MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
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
            // Top Row: Badge + Name + Ready Indicator + Enable Switch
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
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (readyForDetection) ActiveTealContainer else WarningAmberContainer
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
                                    tint = if (readyForDetection) ActiveTeal else WarningAmber,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (readyForDetection) {
                                        stringResource(R.string.custom_sound_ready)
                                    } else {
                                        stringResource(R.string.custom_sound_not_ready)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (readyForDetection) ActiveTeal else WarningAmber,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Text(
                            text = "• $durationSec",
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

            // Metadata Chips: Source, Alerts, Threshold, Cooldown
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoMiniPill(
                    icon = if (isImported) Icons.Rounded.AudioFile else Icons.Rounded.Mic,
                    label = if (isImported) "Imported" else "Recorded"
                )
                InfoMiniPill(
                    icon = if (sound.notificationEnabled) {
                        Icons.Rounded.NotificationsActive
                    } else {
                        Icons.Rounded.NotificationsOff
                    },
                    label = if (sound.notificationEnabled) "Notify On" else "Notify Off"
                )
                InfoMiniPill(
                    icon = Icons.Rounded.Vibration,
                    label = if (sound.vibrationEnabled) "Vibrate On" else "Vibrate Off"
                )
                InfoMiniPill(
                    icon = Icons.Rounded.Tune,
                    label = "Match ≥ $thresholdPct% • ${sound.cooldownSeconds}s"
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            // Action Row: Test, Play, Edit, Delete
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
                            text = "Test",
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
                            text = if (isPlaying) "Playing" else "Play",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = onEdit,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("edit_custom_sound_${sound.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${sound.name}",
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("delete_custom_sound_${sound.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${sound.name}",
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoMiniPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
