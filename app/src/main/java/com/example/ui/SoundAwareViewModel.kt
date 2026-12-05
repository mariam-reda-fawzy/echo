package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.SoundAwareApplication
import com.example.alert.AlertCapabilitiesSnapshot
import com.example.alert.AlertManager
import com.example.alert.ConfiguredAlertRequest
import com.example.audio.ActiveAlert
import com.example.audio.MonitoringSnapshot
import com.example.audio.SoundMonitoringController
import com.example.audio.custom.AudioFileImporter
import com.example.audio.custom.AudioImportResult
import com.example.audio.custom.CustomSoundRecorder
import com.example.audio.custom.SampleRecordingState
import com.example.audio.custom.WavAudioStorage
import com.example.data.local.CustomSoundEntity
import com.example.data.local.DetectionRecord
import com.example.data.repository.CustomSoundRepository
import com.example.data.repository.DetectionHistoryRepository
import com.example.data.repository.UserPreferences
import com.example.data.repository.UserPreferencesRepository
import com.example.model.AlertPriority
import com.example.model.AlertStyle
import com.example.model.CombinedAlertOptions
import com.example.model.FlashSpeed
import com.example.model.SoundAlertConfig
import com.example.model.SoundCategory
import com.example.ui.theme.ThemeMode
import com.example.util.AppLanguage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed class HistoryFilter {
    data object All : HistoryFilter()
    data object PredefinedAll : HistoryFilter()
    data object CustomSounds : HistoryFilter()
    data class Predefined(val category: SoundCategory) : HistoryFilter()
}

data class ImportedSampleDraft(
    val filePath: String,
    val durationMs: Long,
    val signatureCsv: String,
    val suggestedName: String
)

data class CustomSampleEditorState(
    val recordingState: SampleRecordingState = SampleRecordingState.Idle,
    val isImporting: Boolean = false,
    val importError: String? = null,
    val importedDraft: ImportedSampleDraft? = null,
    val isPlayingPreview: Boolean = false
)

data class SoundAwareUiState(
    val monitoring: MonitoringSnapshot = MonitoringSnapshot(),
    val preferences: UserPreferences = UserPreferences(),
    val capabilities: AlertCapabilitiesSnapshot = AlertCapabilitiesSnapshot(),
    val latestDetection: DetectionRecord? = null,
    val recentDetections: List<DetectionRecord> = emptyList(),
    val filteredHistory: List<DetectionRecord> = emptyList(),
    val selectedHistoryFilter: HistoryFilter = HistoryFilter.All,
    val totalHistoryCount: Int = 0,
    val customSounds: List<CustomSoundEntity> = emptyList(),
    val editorState: CustomSampleEditorState = CustomSampleEditorState(),
    val playingCustomSoundId: Long? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class SoundAwareViewModel(
    private val historyRepository: DetectionHistoryRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val customSoundRepository: CustomSoundRepository,
    private val monitoringController: SoundMonitoringController,
    private val alertManager: AlertManager,
    private val wavAudioStorage: WavAudioStorage,
    private val customSoundRecorder: CustomSoundRecorder,
    private val audioFileImporter: AudioFileImporter
) : ViewModel() {

    private val _selectedHistoryFilter = MutableStateFlow<HistoryFilter>(HistoryFilter.All)
    private val _isImporting = MutableStateFlow(false)
    private val _importError = MutableStateFlow<String?>(null)
    private val _importedDraft = MutableStateFlow<ImportedSampleDraft?>(null)
    private val _isPlayingPreview = MutableStateFlow(false)
    private val _playingCustomSoundId = MutableStateFlow<Long?>(null)
    private val _capabilities = MutableStateFlow(alertManager.getCapabilities())

    private val filteredHistoryFlow = _selectedHistoryFilter.flatMapLatest { filter ->
        when (filter) {
            HistoryFilter.All -> historyRepository.allDetections
            HistoryFilter.PredefinedAll -> historyRepository.allDetections.map { records ->
                records.filter { SoundCategory.fromId(it.categoryId) != null }
            }
            HistoryFilter.CustomSounds -> historyRepository.customSoundDetections
            is HistoryFilter.Predefined -> historyRepository.detectionsByCategory(filter.category.id)
        }
    }

    private val recentDetectionsFlow = historyRepository.allDetections.map { list ->
        list.take(3)
    }

    private val editorStateFlow = combine(
        customSoundRecorder.state,
        _isImporting,
        _importError,
        _importedDraft,
        _isPlayingPreview
    ) { recording, importing, error, draft, playing ->
        CustomSampleEditorState(
            recordingState = recording,
            isImporting = importing,
            importError = error,
            importedDraft = draft,
            isPlayingPreview = playing
        )
    }

    val uiState: StateFlow<SoundAwareUiState> = combine(
        monitoringController.state,
        preferencesRepository.userPreferencesFlow,
        _capabilities,
        historyRepository.latestDetection,
        recentDetectionsFlow,
        filteredHistoryFlow,
        _selectedHistoryFilter,
        historyRepository.detectionCount,
        customSoundRepository.allCustomSounds,
        editorStateFlow,
        _playingCustomSoundId
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        SoundAwareUiState(
            monitoring = values[0] as MonitoringSnapshot,
            preferences = values[1] as UserPreferences,
            capabilities = values[2] as AlertCapabilitiesSnapshot,
            latestDetection = values[3] as DetectionRecord?,
            recentDetections = values[4] as List<DetectionRecord>,
            filteredHistory = values[5] as List<DetectionRecord>,
            selectedHistoryFilter = values[6] as HistoryFilter,
            totalHistoryCount = values[7] as Int,
            customSounds = values[8] as List<CustomSoundEntity>,
            editorState = values[9] as CustomSampleEditorState,
            playingCustomSoundId = values[10] as Long?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SoundAwareUiState(capabilities = _capabilities.value)
    )

    fun refreshCapabilities() {
        _capabilities.value = alertManager.getCapabilities()
    }

    fun setAppInForeground(inForeground: Boolean) {
        monitoringController.setAppInForeground(inForeground)
    }

    // --- Monitoring & Predefined Sounds ---

    fun startListening() {
        monitoringController.startMonitoringWithService()
    }

    fun stopListening() {
        monitoringController.stopMonitoringWithService()
    }

    fun retryModelSetup() {
        monitoringController.warmupModel()
    }

    fun dismissActiveAlert() {
        monitoringController.dismissActiveAlert()
    }

    fun snoozeActiveAlert(soundKey: String) {
        monitoringController.snoozeSound(soundKey)
    }

    fun stopFlashlightPreview() {
        alertManager.stopFlashlight()
    }

    fun setCategoryEnabled(category: SoundCategory, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setCategoryEnabled(category.id, enabled)
        }
    }

    fun setAllCategoriesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAllCategoriesEnabled(enabled)
        }
    }

    fun selectHistoryFilter(filter: HistoryFilter) {
        _selectedHistoryFilter.value = filter
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clearHistory()
        }
    }

    fun setConfidenceThreshold(threshold: Float) {
        viewModelScope.launch {
            preferencesRepository.setConfidenceThreshold(threshold)
        }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVibrationEnabled(enabled)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNotificationsEnabled(enabled)
        }
    }

    fun setLanguage(language: AppLanguage) {
        alertManager.setLanguage(language)
        viewModelScope.launch {
            preferencesRepository.setLanguage(language)
        }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
        }
    }

    fun setVisualAlertOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVisualAlertOverlayEnabled(enabled)
        }
    }

    fun setAlertCooldownSeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.setAlertCooldownSeconds(seconds)
        }
    }

    fun testVibration() {
        alertManager.testVibration()
    }

    // --- Customizable Alert Experience ---

    fun grantFlashlightConsent(enabled: Boolean = true) {
        viewModelScope.launch {
            preferencesRepository.grantFlashlightConsent(enabled)
        }
    }

    fun grantFullScreenConsent(enabled: Boolean = true) {
        viewModelScope.launch {
            preferencesRepository.grantFullScreenConsent(enabled)
        }
    }

    fun saveAlertExperienceSettings(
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
        viewModelScope.launch {
            preferencesRepository.saveAlertExperienceSettings(
                defaultAlertStyle = defaultAlertStyle,
                flashlightAlertEnabled = flashlightAlertEnabled,
                flashlightConsentGranted = flashlightConsentGranted,
                flashDurationSeconds = flashDurationSeconds,
                flashSpeed = flashSpeed,
                fullScreenAlertEnabled = fullScreenAlertEnabled,
                fullScreenConsentGranted = fullScreenConsentGranted,
                fullScreenDurationSeconds = fullScreenDurationSeconds,
                fullScreenSnoozeEnabled = fullScreenSnoozeEnabled,
                combinedOptions = combinedOptions
            )
            refreshCapabilities()
        }
    }

    fun setCategoryAlertConfig(category: SoundCategory, config: SoundAlertConfig) {
        viewModelScope.launch {
            preferencesRepository.setCategoryAlertConfig(category.id, config)
        }
    }

    fun setCustomSoundAlertConfig(sound: CustomSoundEntity, config: SoundAlertConfig) {
        viewModelScope.launch {
            customSoundRepository.update(
                sound.copy(
                    alertStyle = config.alertStyle.name,
                    vibrationEnabled = config.vibrationEnabled,
                    flashlightEnabled = config.flashlightEnabled,
                    notificationEnabled = config.notificationEnabled,
                    fullScreenEnabled = config.fullScreenEnabled,
                    alertDurationSeconds = config.alertDurationSeconds,
                    snoozeEnabled = config.snoozeEnabled,
                    alertPriority = config.priority.name
                )
            )
        }
    }

    fun previewGlobalAlertStyle(
        style: AlertStyle,
        flashDurationSeconds: Int,
        flashSpeed: FlashSpeed,
        fullScreenDurationSeconds: Int,
        snoozeEnabled: Boolean,
        combinedOptions: CombinedAlertOptions,
        flashlightConsentGranted: Boolean,
        fullScreenConsentGranted: Boolean
    ) {
        val now = System.currentTimeMillis()
        val currentPrefs = uiState.value.preferences
        val previewCategory = SoundCategory.DOORBELL

        val previewConfig = SoundAlertConfig(
            alertStyle = style,
            vibrationEnabled = when (style) {
                AlertStyle.COMBINED -> combinedOptions.vibration
                AlertStyle.FLASHING_LIGHT -> false
                else -> currentPrefs.vibrationEnabled
            },
            flashlightEnabled = when (style) {
                AlertStyle.FLASHING_LIGHT -> true
                AlertStyle.COMBINED -> combinedOptions.flashlight
                else -> false
            },
            notificationEnabled = when (style) {
                AlertStyle.STANDARD_NOTIFICATION -> true
                AlertStyle.COMBINED -> combinedOptions.standardNotification
                AlertStyle.FULL_SCREEN_ALERT -> true
                AlertStyle.FLASHING_LIGHT -> true
            },
            fullScreenEnabled = when (style) {
                AlertStyle.FULL_SCREEN_ALERT -> true
                AlertStyle.COMBINED -> combinedOptions.fullScreen
                else -> false
            },
            alertDurationSeconds = if (style == AlertStyle.FLASHING_LIGHT) {
                flashDurationSeconds
            } else {
                fullScreenDurationSeconds
            },
            snoozeEnabled = snoozeEnabled,
            priority = if (style == AlertStyle.FULL_SCREEN_ALERT || (style == AlertStyle.COMBINED && combinedOptions.fullScreen)) {
                AlertPriority.URGENT
            } else {
                AlertPriority.HIGH
            }
        )

        val previewPrefs = currentPrefs.copy(
            flashlightAlertEnabled = previewConfig.effectiveFlashlight() && flashlightConsentGranted,
            flashlightConsentGranted = flashlightConsentGranted,
            flashDurationSeconds = flashDurationSeconds,
            flashSpeed = flashSpeed,
            fullScreenAlertEnabled = previewConfig.effectiveFullScreen() && fullScreenConsentGranted,
            fullScreenConsentGranted = fullScreenConsentGranted,
            fullScreenDurationSeconds = fullScreenDurationSeconds,
            fullScreenSnoozeEnabled = snoozeEnabled,
            combinedOptions = combinedOptions,
            notificationsEnabled = true,
            vibrationEnabled = if (style == AlertStyle.COMBINED && combinedOptions.vibration) true else currentPrefs.vibrationEnabled
        )

        monitoringController.showAlertPreview(
            ActiveAlert(
                soundKey = previewCategory.id,
                category = previewCategory,
                customSoundName = null,
                isCustom = false,
                isHighPriority = previewConfig.priority == AlertPriority.URGENT,
                snoozeEnabled = previewConfig.snoozeEnabled,
                confidence = 0.95f,
                timestampMillis = now
            )
        )

        alertManager.triggerConfiguredAlert(
            ConfiguredAlertRequest(
                soundKey = previewCategory.id,
                category = previewCategory,
                customSoundId = null,
                soundName = previewCategory.displayName,
                alertMessage = previewCategory.displayName,
                timestampMillis = now,
                confidence = 0.95f,
                config = previewConfig,
                preferences = previewPrefs,
                isAppInForeground = true,
                isPreview = true
            )
        )
    }

    fun previewSoundAlert(
        category: SoundCategory?,
        customSound: CustomSoundEntity?,
        config: SoundAlertConfig
    ) {
        val now = System.currentTimeMillis()
        val prefs = uiState.value.preferences
        val soundKey = category?.id ?: CustomSoundEntity.categoryIdFor(customSound?.id ?: 0L)
        val soundName = category?.displayName ?: customSound?.name.orEmpty()

        val previewPrefs = prefs.copy(
            notificationsEnabled = if (config.effectiveStandardNotification()) true else prefs.notificationsEnabled,
            vibrationEnabled = if (config.vibrationEnabled) true else prefs.vibrationEnabled,
            flashlightAlertEnabled = config.effectiveFlashlight() && prefs.flashlightConsentGranted,
            fullScreenAlertEnabled = config.effectiveFullScreen() && prefs.fullScreenConsentGranted
        )

        monitoringController.showAlertPreview(
            ActiveAlert(
                soundKey = soundKey,
                category = category,
                customSoundName = customSound?.name,
                isCustom = category == null,
                isHighPriority = config.priority == AlertPriority.URGENT,
                snoozeEnabled = config.snoozeEnabled,
                confidence = 0.96f,
                timestampMillis = now
            )
        )

        alertManager.triggerConfiguredAlert(
            ConfiguredAlertRequest(
                soundKey = soundKey,
                category = category,
                customSoundId = customSound?.id,
                soundName = soundName,
                alertMessage = soundName,
                timestampMillis = now,
                confidence = 0.96f,
                config = config,
                preferences = previewPrefs,
                isAppInForeground = true,
                isPreview = true
            )
        )
    }

    // --- Custom Sound Recognition ---

    fun startCustomSampleRecording() {
        monitoringController.pauseMonitoringForSampleRecording()
        _importError.value = null
        _importedDraft.value = null
        customSoundRecorder.startRecording(viewModelScope)
    }

    fun stopCustomSampleRecording() {
        customSoundRecorder.stopRecording()
    }

    fun importCustomAudioFile(uri: Uri) {
        customSoundRecorder.reset()
        _importError.value = null
        _isImporting.value = true
        viewModelScope.launch {
            when (val result = audioFileImporter.importFromUri(uri)) {
                is AudioImportResult.Success -> {
                    _importedDraft.value = ImportedSampleDraft(
                        filePath = result.file.absolutePath,
                        durationMs = result.durationMs,
                        signatureCsv = result.signatureCsv,
                        suggestedName = result.suggestedName
                    )
                    _importError.value = null
                }
                is AudioImportResult.Error -> {
                    _importedDraft.value = null
                    _importError.value = result.message
                }
            }
            _isImporting.value = false
        }
    }

    fun saveCustomSound(
        existing: CustomSoundEntity?,
        name: String,
        filePath: String,
        durationMs: Long,
        sourceType: String,
        signatureCsv: String,
        vibrationEnabled: Boolean,
        notificationEnabled: Boolean,
        confidenceThreshold: Float,
        cooldownSeconds: Int,
        alertConfig: SoundAlertConfig? = null
    ) {
        viewModelScope.launch {
            val cleanName = name.trim()
            if (cleanName.isBlank() || filePath.isBlank() || signatureCsv.isBlank()) return@launch

            val baseConfig = alertConfig ?: existing?.toAlertConfig() ?: SoundAlertConfig(
                alertStyle = uiState.value.preferences.defaultAlertStyle,
                vibrationEnabled = vibrationEnabled,
                flashlightEnabled = uiState.value.preferences.flashlightAlertEnabled,
                notificationEnabled = notificationEnabled,
                fullScreenEnabled = uiState.value.preferences.fullScreenAlertEnabled,
                alertDurationSeconds = uiState.value.preferences.fullScreenDurationSeconds,
                snoozeEnabled = uiState.value.preferences.fullScreenSnoozeEnabled,
                priority = AlertPriority.HIGH
            )

            if (existing == null) {
                customSoundRepository.insert(
                    CustomSoundEntity(
                        name = cleanName,
                        filePath = filePath,
                        durationMs = durationMs,
                        sourceType = sourceType,
                        isEnabled = true,
                        vibrationEnabled = vibrationEnabled,
                        notificationEnabled = notificationEnabled,
                        alertStyle = baseConfig.alertStyle.name,
                        flashlightEnabled = baseConfig.flashlightEnabled,
                        fullScreenEnabled = baseConfig.fullScreenEnabled,
                        alertDurationSeconds = baseConfig.alertDurationSeconds,
                        snoozeEnabled = baseConfig.snoozeEnabled,
                        alertPriority = baseConfig.priority.name,
                        confidenceThreshold = confidenceThreshold.coerceIn(
                            CustomSoundEntity.MIN_THRESHOLD,
                            CustomSoundEntity.MAX_THRESHOLD
                        ),
                        cooldownSeconds = cooldownSeconds.coerceIn(
                            CustomSoundEntity.MIN_COOLDOWN_SECONDS,
                            CustomSoundEntity.MAX_COOLDOWN_SECONDS
                        ),
                        featureSignatureCsv = signatureCsv,
                        isReady = true
                    )
                )
            } else {
                val replacedSample = existing.filePath != filePath
                customSoundRepository.update(
                    existing.copy(
                        name = cleanName,
                        filePath = filePath,
                        durationMs = durationMs,
                        sourceType = sourceType,
                        vibrationEnabled = vibrationEnabled,
                        notificationEnabled = notificationEnabled,
                        alertStyle = baseConfig.alertStyle.name,
                        flashlightEnabled = baseConfig.flashlightEnabled,
                        fullScreenEnabled = baseConfig.fullScreenEnabled,
                        alertDurationSeconds = baseConfig.alertDurationSeconds,
                        snoozeEnabled = baseConfig.snoozeEnabled,
                        alertPriority = baseConfig.priority.name,
                        confidenceThreshold = confidenceThreshold.coerceIn(
                            CustomSoundEntity.MIN_THRESHOLD,
                            CustomSoundEntity.MAX_THRESHOLD
                        ),
                        cooldownSeconds = cooldownSeconds.coerceIn(
                            CustomSoundEntity.MIN_COOLDOWN_SECONDS,
                            CustomSoundEntity.MAX_COOLDOWN_SECONDS
                        ),
                        featureSignatureCsv = signatureCsv,
                        isReady = true
                    )
                )
                if (replacedSample) {
                    wavAudioStorage.deleteFileIfOwned(existing.filePath)
                }
            }

            resetEditorAndResumeMonitoring(discardUnsavedPath = null)
        }
    }

    fun resetEditorAndResumeMonitoring(discardUnsavedPath: String?) {
        customSoundRecorder.reset()
        _isImporting.value = false
        _importError.value = null
        _importedDraft.value = null
        if (!discardUnsavedPath.isNullOrBlank()) {
            wavAudioStorage.deleteFileIfOwned(discardUnsavedPath)
        }
        monitoringController.resumeMonitoringAfterSampleRecording()
    }

    fun setCustomSoundEnabled(sound: CustomSoundEntity, enabled: Boolean) {
        viewModelScope.launch {
            customSoundRepository.setEnabled(sound.id, enabled)
        }
    }

    fun deleteCustomSound(sound: CustomSoundEntity) {
        viewModelScope.launch {
            customSoundRepository.delete(sound)
        }
    }

    fun playCustomSoundSample(sound: CustomSoundEntity) {
        if (_playingCustomSoundId.value != null) return
        val file = File(sound.filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _playingCustomSoundId.value = sound.id
            try {
                wavAudioStorage.playWavFile(file)
            } finally {
                _playingCustomSoundId.value = null
            }
        }
    }

    fun playDraftSample(filePath: String) {
        if (_isPlayingPreview.value || filePath.isBlank()) return
        val file = File(filePath)
        if (!file.exists()) return
        viewModelScope.launch {
            _isPlayingPreview.value = true
            try {
                wavAudioStorage.playWavFile(file)
            } finally {
                _isPlayingPreview.value = false
            }
        }
    }

    fun startLiveTestCustomSound(sound: CustomSoundEntity) {
        monitoringController.startLiveCustomSoundTest(sound.id)
    }

    fun stopLiveTestCustomSound() {
        monitoringController.stopLiveCustomSoundTest()
    }

    fun triggerCustomSoundAlertPreview(sound: CustomSoundEntity) {
        previewSoundAlert(
            category = null,
            customSound = sound,
            config = sound.toAlertConfig()
        )
    }

    class Factory(private val app: SoundAwareApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SoundAwareViewModel(
                historyRepository = app.historyRepository,
                preferencesRepository = app.preferencesRepository,
                customSoundRepository = app.customSoundRepository,
                monitoringController = app.monitoringController,
                alertManager = app.alertManager,
                wavAudioStorage = app.wavAudioStorage,
                customSoundRecorder = app.customSoundRecorder,
                audioFileImporter = app.audioFileImporter
            ) as T
        }
    }
}
