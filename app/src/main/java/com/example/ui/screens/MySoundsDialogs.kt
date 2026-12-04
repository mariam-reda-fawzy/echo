package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.audio.LiveCustomTestStatus
import com.example.audio.custom.SampleRecordingState
import com.example.data.local.CustomSoundEntity
import com.example.ui.CustomSampleEditorState
import com.example.ui.theme.ActiveTeal
import com.example.ui.theme.ActiveTealContainer
import kotlin.math.roundToInt

@Composable
fun AddEditCustomSoundDialog(
    existingSound: CustomSoundEntity?,
    editorState: CustomSampleEditorState,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onImportAudioClick: () -> Unit,
    onPlayDraft: (String) -> Unit,
    onSave: (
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
    onDismiss: (discardUnsavedFilePath: String?) -> Unit
) {
    var name by rememberSaveable(existingSound?.id) {
        mutableStateOf(existingSound?.name.orEmpty())
    }
    var filePath by rememberSaveable(existingSound?.id) {
        mutableStateOf(existingSound?.filePath.orEmpty())
    }
    var durationMs by rememberSaveable(existingSound?.id) {
        mutableStateOf(existingSound?.durationMs ?: 0L)
    }
    var sourceType by rememberSaveable(existingSound?.id) {
        mutableStateOf(existingSound?.sourceType ?: CustomSoundEntity.SOURCE_RECORDED)
    }
    var signatureCsv by rememberSaveable(existingSound?.id) {
        mutableStateOf(existingSound?.featureSignatureCsv.orEmpty())
    }
    var vibrationEnabled by rememberSaveable(existingSound?.id) {
        mutableStateOf(existingSound?.vibrationEnabled ?: true)
    }
    var notificationEnabled by rememberSaveable(existingSound?.id) {
        mutableStateOf(existingSound?.notificationEnabled ?: true)
    }
    var confidenceThreshold by rememberSaveable(existingSound?.id) {
        mutableFloatStateOf(existingSound?.confidenceThreshold ?: CustomSoundEntity.DEFAULT_THRESHOLD)
    }
    var cooldownSeconds by rememberSaveable(existingSound?.id) {
        mutableIntStateOf(existingSound?.cooldownSeconds ?: CustomSoundEntity.DEFAULT_COOLDOWN_SECONDS)
    }

    // Apply newly recorded sample when recording finishes
    LaunchedEffect(editorState.recordingState) {
        val rec = editorState.recordingState
        if (rec is SampleRecordingState.Completed) {
            filePath = rec.file.absolutePath
            durationMs = rec.durationMs
            sourceType = CustomSoundEntity.SOURCE_RECORDED
            signatureCsv = rec.signatureCsv
        }
    }

    // Apply newly imported audio file when import finishes
    LaunchedEffect(editorState.importedDraft) {
        val draft = editorState.importedDraft
        if (draft != null) {
            filePath = draft.filePath
            durationMs = draft.durationMs
            sourceType = CustomSoundEntity.SOURCE_IMPORTED
            signatureCsv = draft.signatureCsv
            if (name.isBlank() && draft.suggestedName.isNotBlank()) {
                name = draft.suggestedName.take(36)
            }
        }
    }

    val isRecording = editorState.recordingState is SampleRecordingState.Recording
    val isProcessingRecord = editorState.recordingState is SampleRecordingState.Processing
    val isBusy = isRecording || isProcessingRecord || editorState.isImporting
    val hasValidSample = filePath.isNotBlank() && signatureCsv.isNotBlank()
    val canSave = name.trim().isNotEmpty() && hasValidSample && !isBusy

    val unsavedTempPath = if (filePath.isNotBlank() && filePath != existingSound?.filePath) {
        filePath
    } else {
        null
    }

    val errorMessage = (editorState.recordingState as? SampleRecordingState.Error)?.message
        ?: editorState.importError

    AlertDialog(
        onDismissRequest = {
            if (!isRecording) {
                onDismiss(unsavedTempPath)
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (existingSound == null) "Add Custom Sound" else "Edit Custom Sound",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Custom Name Input
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Sound Name") },
                    placeholder = { Text("e.g., Washer Chime, Front Gate Bell") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_sound_name_input")
                )

                // 2. Capture or Import Audio Sample Section
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Audio Sample",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (isRecording) onStopRecording() else onStartRecording()
                            },
                            enabled = !isProcessingRecord && !editorState.isImporting,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("record_sample_button")
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRecording) "Stop" else "Record",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = onImportAudioClick,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 10.dp),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_audio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AudioFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Import File",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // Active recording live meter
                    if (editorState.recordingState is SampleRecordingState.Recording) {
                        val rec = editorState.recordingState
                        val elapsedSec = rec.elapsedMs / 1000f
                        val maxSec = rec.maxDurationMs / 1000f
                        val animatedAmp by animateFloatAsState(
                            targetValue = rec.amplitude.coerceIn(0.05f, 1f),
                            label = "rec_amp"
                        )
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.error)
                                        )
                                        Text(
                                            text = "Recording sample…",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Text(
                                        text = "${"%.1f".format(elapsedSec)}s / ${"%.0f".format(maxSec)}s",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { animatedAmp },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = MaterialTheme.colorScheme.error,
                                    trackColor = MaterialTheme.colorScheme.surface
                                )
                                Text(
                                    text = "Play or make the sound clearly near your microphone, then tap Stop.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    // Processing / importing indicator
                    if (isProcessingRecord || editorState.isImporting) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = if (editorState.isImporting) {
                                    "Decoding audio & extracting acoustic signature…"
                                } else {
                                    "Extracting acoustic features…"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Error display
                    if (errorMessage != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    // Sample Ready Badge & Preview Button
                    if (hasValidSample && !isBusy) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ActiveTealContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sample_ready_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = ActiveTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Audio fingerprint ready",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ActiveTeal,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val sourceLabel = if (sourceType == CustomSoundEntity.SOURCE_IMPORTED) {
                                            "Imported"
                                        } else {
                                            "Recorded"
                                        }
                                        Text(
                                            text = "$sourceLabel • ${"%.1f".format(durationMs / 1000f)}s private WAV",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                TextButton(
                                    onClick = { onPlayDraft(filePath) },
                                    enabled = !editorState.isPlayingPreview,
                                    modifier = Modifier.testTag("play_draft_sample_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (editorState.isPlayingPreview) "Playing" else "Play")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // 3. Per-Sound Notification & Vibration Preferences
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Alert Preferences for This Sound",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Visual Notification",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Show immediate heads-up alert",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = notificationEnabled,
                            onCheckedChange = { notificationEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("custom_sound_notification_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Vibration,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Vibration Alert",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Trigger tactile vibration pattern",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = vibrationEnabled,
                            onCheckedChange = { vibrationEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("custom_sound_vibration_switch")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // 4. Recognition Settings (Threshold + Cooldown)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Similarity Threshold",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${(confidenceThreshold * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = confidenceThreshold,
                        onValueChange = { confidenceThreshold = it },
                        valueRange = CustomSoundEntity.MIN_THRESHOLD..CustomSoundEntity.MAX_THRESHOLD,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("custom_sound_threshold_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Alert Cooldown",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${cooldownSeconds}s",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = cooldownSeconds.toFloat(),
                        onValueChange = { cooldownSeconds = it.roundToInt() },
                        valueRange = CustomSoundEntity.MIN_COOLDOWN_SECONDS.toFloat()..CustomSoundEntity.MAX_COOLDOWN_SECONDS.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("custom_sound_cooldown_slider")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        filePath,
                        durationMs,
                        sourceType,
                        signatureCsv,
                        vibrationEnabled,
                        notificationEnabled,
                        confidenceThreshold,
                        cooldownSeconds
                    )
                },
                enabled = canSave,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("save_custom_sound_button")
            ) {
                Text(if (existingSound == null) "Save Sound" else "Update")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (isRecording) onStopRecording()
                    onDismiss(unsavedTempPath)
                },
                modifier = Modifier.testTag("cancel_custom_sound_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun TestCustomSoundDialog(
    sound: CustomSoundEntity,
    liveTestStatus: LiveCustomTestStatus?,
    isPlayingSample: Boolean,
    onStartLiveTest: () -> Unit,
    onStopLiveTest: () -> Unit,
    onPlaySample: () -> Unit,
    onTriggerAlertPreview: () -> Unit,
    onDismiss: () -> Unit
) {
    DisposableEffect(sound.id) {
        onStartLiveTest()
        onDispose {
            onStopLiveTest()
        }
    }

    val currentPct = ((liveTestStatus?.currentSimilarity ?: 0f) * 100f).roundToInt()
    val peakPct = ((liveTestStatus?.peakSimilarity ?: 0f) * 100f).roundToInt()
    val thresholdPct = (sound.confidenceThreshold * 100f).roundToInt()
    val matched = (liveTestStatus?.matched == true) ||
        ((liveTestStatus?.peakSimilarity ?: 0f) >= sound.confidenceThreshold)

    val animatedScore by animateFloatAsState(
        targetValue = (liveTestStatus?.currentSimilarity ?: 0f).coerceIn(0f, 1f),
        label = "live_similarity"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Test \"${sound.name}\"",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Make the sound near your device microphone to verify live feature matching against your $thresholdPct% threshold.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Live Match Meter Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (matched) ActiveTealContainer else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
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
                                text = if (matched) "Match Detected!" else "Listening Live…",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (matched) ActiveTeal else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$currentPct%",
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (matched) ActiveTeal else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LinearProgressIndicator(
                            progress = { animatedScore },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (matched) ActiveTeal else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surface
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Peak similarity: $peakPct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Target: $thresholdPct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Sample Playback & Alert Preview Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onPlaySample,
                        enabled = !isPlayingSample,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_dialog_play_sample")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isPlayingSample) "Playing…" else "Play Clip")
                    }

                    OutlinedButton(
                        onClick = onTriggerAlertPreview,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_dialog_trigger_alert")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test Alert")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("close_test_custom_sound_button")
            ) {
                Text("Done")
            }
        }
    )
}
