package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import com.example.R
import com.example.audio.custom.SampleRecordingState
import com.example.data.local.CustomSoundEntity
import com.example.ui.CustomSampleEditorState
import com.example.ui.theme.echoStatusColors
import com.example.util.LocalEchoLocale
import com.example.util.LocaleHelper
import com.example.util.echoString
import kotlin.math.roundToInt

/**
 * Dedicated full-screen, step-by-step guided flow for recording or importing a custom sound.
 * Designed for clarity and ease of use across all levels of technical experience.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCustomSoundScreen(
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
    onCancel: (discardUnsavedFilePath: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val echoLocale = LocalEchoLocale.current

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
    var showAdvanced by rememberSaveable(existingSound?.id) {
        mutableStateOf(false)
    }

    LaunchedEffect(editorState.recordingState) {
        val rec = editorState.recordingState
        if (rec is SampleRecordingState.Completed) {
            filePath = rec.file.absolutePath
            durationMs = rec.durationMs
            sourceType = CustomSoundEntity.SOURCE_RECORDED
            signatureCsv = rec.signatureCsv
        }
    }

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

    val handleExit: () -> Unit = {
        if (isRecording) onStopRecording()
        onCancel(unsavedTempPath)
    }

    BackHandler(onBack = handleExit)

    val friendlyError = when {
        editorState.recordingState is SampleRecordingState.Error -> {
            val raw = editorState.recordingState.message.lowercase()
            when {
                "short" in raw -> echoString(R.string.error_recording_short)
                "clear sound" in raw -> echoString(R.string.error_recording_quiet)
                else -> echoString(R.string.error_mic_busy)
            }
        }
        editorState.importError != null -> echoString(R.string.error_import_failed)
        else -> null
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (existingSound == null) {
                            echoString(R.string.add_sound_title)
                        } else {
                            echoString(R.string.edit_sound_title)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = handleExit,
                        modifier = Modifier.testTag("add_sound_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = echoString(R.string.action_back)
                        )
                    }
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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = echoString(R.string.add_sound_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // STEP 1: Record or Import Sound
                GuidedStepCard(
                    stepBadge = echoString(R.string.step_1_badge),
                    title = echoString(R.string.step_1_title),
                    description = echoString(R.string.step_1_desc),
                    isComplete = hasValidSample
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (isRecording) onStopRecording() else onStartRecording()
                            },
                            enabled = !isProcessingRecord && !editorState.isImporting,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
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
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isRecording) {
                                    echoString(R.string.action_stop_recording)
                                } else {
                                    echoString(R.string.action_record_sound)
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = onImportAudioClick,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_audio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AudioFile,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = echoString(R.string.action_import_audio),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // Active recording live meter
                    if (editorState.recordingState is SampleRecordingState.Recording) {
                        val rec = editorState.recordingState
                        val elapsedLabel = LocaleHelper.formatDurationSeconds(rec.elapsedMs, echoLocale.language)
                        val maxLabel = LocaleHelper.formatDurationSeconds(rec.maxDurationMs, echoLocale.language)
                        val animatedAmp by animateFloatAsState(
                            targetValue = rec.amplitude.coerceIn(0.06f, 1f),
                            label = "rec_amp"
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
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
                                            text = echoString(R.string.recording_in_progress),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = echoString(R.string.recording_time_progress, elapsedLabel, maxLabel),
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
                                    text = echoString(R.string.recording_tip),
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
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = if (editorState.isImporting) {
                                    echoString(R.string.processing_import)
                                } else {
                                    echoString(R.string.processing_recording)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Friendly error feedback
                    if (friendlyError != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(14.dp),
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
                                text = friendlyError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    // Sample Ready + Play Back card
                    if (hasValidSample && !isBusy) {
                        val sourceLabel = if (sourceType == CustomSoundEntity.SOURCE_IMPORTED) {
                            echoString(R.string.custom_source_imported)
                        } else {
                            echoString(R.string.custom_source_recorded)
                        }
                        val secLabel = LocaleHelper.formatDurationSeconds(durationMs, echoLocale.language)

                        val statusColors = echoStatusColors()
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = statusColors.successContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sample_ready_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = statusColors.success,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = echoString(R.string.sample_ready_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = statusColors.success,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = echoString(R.string.sample_ready_subtitle, sourceLabel, secLabel),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = statusColors.onSuccessContainer
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onPlayDraft(filePath) },
                                    enabled = !editorState.isPlayingPreview,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, statusColors.success),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = statusColors.success),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("play_draft_sample_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (editorState.isPlayingPreview) {
                                            echoString(R.string.action_playing)
                                        } else {
                                            echoString(R.string.action_play_recording)
                                        },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }

                // STEP 2: Name the sound
                GuidedStepCard(
                    stepBadge = echoString(R.string.step_2_badge),
                    title = echoString(R.string.step_2_title),
                    description = echoString(R.string.step_2_desc),
                    isComplete = name.trim().isNotEmpty()
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 40) name = it },
                        label = { Text(echoString(R.string.sound_name_label)) },
                        placeholder = { Text(echoString(R.string.sound_name_placeholder)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_sound_name_input")
                    )
                }

                // STEP 3: Alert Options
                GuidedStepCard(
                    stepBadge = echoString(R.string.step_3_badge),
                    title = echoString(R.string.step_3_title),
                    description = echoString(R.string.step_3_desc),
                    isComplete = notificationEnabled || vibrationEnabled
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = echoString(R.string.custom_alert_visual_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = echoString(R.string.custom_alert_visual_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = echoString(R.string.custom_alert_vibrate_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = echoString(R.string.custom_alert_vibrate_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Optional collapsible fine-tuning so beginners aren't overwhelmed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showAdvanced = !showAdvanced }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = echoString(R.string.custom_advanced_toggle),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = echoString(R.string.custom_strictness_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${(confidenceThreshold * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = echoString(R.string.custom_strictness_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                    text = echoString(R.string.custom_repeat_pause_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = echoString(R.string.seconds_short, cooldownSeconds),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = echoString(R.string.custom_repeat_pause_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                }

                // Helpful hint if user hasn't finished required steps
                if (!canSave && !isBusy) {
                    Text(
                        text = echoString(R.string.add_sound_missing_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                // Clear Save & Cancel Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = handleExit,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cancel_custom_sound_button")
                    ) {
                        Text(
                            text = echoString(R.string.action_cancel),
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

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
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("save_custom_sound_button")
                    ) {
                        Text(
                            text = if (existingSound == null) {
                                echoString(R.string.action_save)
                            } else {
                                echoString(R.string.action_update)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidedStepCard(
    stepBadge: String,
    title: String,
    description: String,
    isComplete: Boolean,
    content: @Composable () -> Unit
) {
    val statusColors = echoStatusColors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isComplete) {
                statusColors.success.copy(alpha = 0.40f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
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
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isComplete) statusColors.successContainer else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isComplete) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = statusColors.success,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = stepBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isComplete) statusColors.onSuccessContainer else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            content()
        }
    }
}
