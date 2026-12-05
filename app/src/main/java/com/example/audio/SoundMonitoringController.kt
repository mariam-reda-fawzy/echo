package com.example.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.alert.AlertManager
import com.example.alert.AlertSessionAction
import com.example.alert.AlertSessionBus
import com.example.alert.ConfiguredAlertRequest
import com.example.audio.custom.CustomSoundMatch
import com.example.audio.custom.CustomSoundMatcher
import com.example.data.local.CustomSoundEntity
import com.example.data.local.DetectionRecord
import com.example.data.repository.CustomSoundRepository
import com.example.data.repository.DetectionHistoryRepository
import com.example.data.repository.UserPreferences
import com.example.data.repository.UserPreferencesRepository
import com.example.model.AlertPriority
import com.example.model.SoundAlertConfig
import com.example.model.SoundCategory
import com.example.service.SoundMonitoringService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

sealed class ListeningState {
    data object Idle : ListeningState()
    data object Preparing : ListeningState()
    data object Listening : ListeningState()
    data class Error(
        val title: String,
        val message: String,
        val resolutionHint: String
    ) : ListeningState()
}

data class ActiveAlert(
    val soundKey: String,
    val category: SoundCategory?,
    val customSoundName: String?,
    val isCustom: Boolean,
    val isHighPriority: Boolean,
    val snoozeEnabled: Boolean,
    val confidence: Float,
    val timestampMillis: Long
)

data class LiveCustomTestStatus(
    val soundId: Long,
    val currentSimilarity: Float = 0f,
    val peakSimilarity: Float = 0f,
    val matched: Boolean = false
)

data class MonitoringSnapshot(
    val listeningState: ListeningState = ListeningState.Idle,
    val modelState: ModelLoadState = ModelLoadState.Idle,
    val audioLevel: Float = 0f,
    val liveTopPrediction: ClassificationPrediction? = null,
    val activeAlert: ActiveAlert? = null,
    val liveCustomTest: LiveCustomTestStatus? = null,
    val isFlashlightActive: Boolean = false
)

/**
 * Coordinates the single shared microphone stream for both built-in sound recognition
 * and custom personal sound matching, dispatching per-sound customizable alerts.
 */
class SoundMonitoringController(
    private val context: Context,
    private val modelManager: YamnetModelManager,
    private val historyRepository: DetectionHistoryRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val customSoundRepository: CustomSoundRepository,
    private val alertManager: AlertManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(MonitoringSnapshot())
    val state: StateFlow<MonitoringSnapshot> = _state.asStateFlow()

    @Volatile
    private var latestPreferences: UserPreferences = UserPreferences()

    @Volatile
    private var activeTestSoundId: Long? = null

    @Volatile
    private var startedEngineSpecificallyForTest: Boolean = false

    @Volatile
    private var wasListeningBeforeExternalRecord: Boolean = false

    @Volatile
    private var isAppInForeground: Boolean = false

    private val lastAlertTimestampByCategory = ConcurrentHashMap<String, Long>()
    private val snoozedUntilBySoundKey = ConcurrentHashMap<String, Long>()
    private val customSoundMatcher = CustomSoundMatcher()

    private val classifierEngine: YamnetAudioClassifierEngine = YamnetAudioClassifierEngine(
        context = context,
        listener = object : SoundClassifierListener {
            override fun onPredictions(
                predictions: List<ClassificationPrediction>,
                timestampMillis: Long
            ) {
                handleYamnetPredictions(predictions, timestampMillis)
            }

            override fun onAudioLevel(level: Float) {
                _state.update { current ->
                    val smoothed = current.audioLevel * 0.45f + level * 0.55f
                    current.copy(audioLevel = smoothed)
                }
            }

            override fun onAudioChunk(
                pcmChunk: ShortArray,
                count: Int,
                timestampMillis: Long
            ) {
                handleCustomSoundChunk(pcmChunk, count, timestampMillis)
            }

            override fun onError(title: String, message: String, resolutionHint: String) {
                scope.launch { preferencesRepository.setMonitoringActive(false) }
                stopServiceIfRunning()
                _state.update {
                    it.copy(
                        listeningState = ListeningState.Error(title, message, resolutionHint),
                        audioLevel = 0f,
                        liveTopPrediction = null
                    )
                }
            }
        }
    )

    init {
        scope.launch {
            preferencesRepository.userPreferencesFlow.collect { prefs ->
                latestPreferences = prefs
                alertManager.setLanguage(prefs.language)
            }
        }
        scope.launch {
            customSoundRepository.allCustomSounds.collect { sounds ->
                customSoundMatcher.updateCustomSounds(sounds)
            }
        }
        scope.launch {
            modelManager.modelState.collect { modelState ->
                _state.update { it.copy(modelState = modelState) }
            }
        }
        scope.launch {
            alertManager.isFlashlightActive.collect { active ->
                _state.update { it.copy(isFlashlightActive = active) }
            }
        }
        scope.launch {
            AlertSessionBus.actions.collect { action ->
                when (action) {
                    is AlertSessionAction.Dismiss -> {
                        _state.update { it.copy(activeAlert = null) }
                    }
                    is AlertSessionAction.Snooze -> {
                        if (action.soundKey.isNotBlank()) {
                            snoozedUntilBySoundKey[action.soundKey] =
                                System.currentTimeMillis() + action.snoozeMillis
                        }
                        _state.update { it.copy(activeAlert = null) }
                    }
                }
            }
        }
    }

    fun setAppInForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
    }

    fun warmupModel() {
        scope.launch {
            modelManager.ensureModelReady()
        }
    }

    fun startMonitoringWithService() {
        startedEngineSpecificallyForTest = false
        scope.launch { preferencesRepository.setMonitoringActive(true) }
        val intent = Intent(context, SoundMonitoringService::class.java).apply {
            action = SoundMonitoringService.ACTION_START_MONITORING
        }
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (_: Exception) {
            startEngineInternal()
        }
    }

    fun stopMonitoringWithService() {
        startedEngineSpecificallyForTest = false
        activeTestSoundId = null
        scope.launch { preferencesRepository.setMonitoringActive(false) }
        alertManager.stopAllAlertEffects()
        stopEngineInternal()
        stopServiceIfRunning()
    }

    fun handleServiceStopCommand() {
        startedEngineSpecificallyForTest = false
        activeTestSoundId = null
        scope.launch { preferencesRepository.setMonitoringActive(false) }
        alertManager.stopAllAlertEffects()
        stopEngineInternal()
        _state.update { it.copy(activeAlert = null) }
    }

    fun pauseMonitoringForSampleRecording() {
        val current = _state.value.listeningState
        if (current is ListeningState.Listening || current is ListeningState.Preparing) {
            wasListeningBeforeExternalRecord = true
            stopEngineInternal()
            stopServiceIfRunning()
        } else {
            wasListeningBeforeExternalRecord = false
        }
    }

    fun resumeMonitoringAfterSampleRecording() {
        if (wasListeningBeforeExternalRecord) {
            wasListeningBeforeExternalRecord = false
            startMonitoringWithService()
        }
    }

    fun startLiveCustomSoundTest(soundId: Long) {
        activeTestSoundId = soundId
        customSoundMatcher.resetBuffer()
        _state.update {
            it.copy(
                liveCustomTest = LiveCustomTestStatus(
                    soundId = soundId,
                    currentSimilarity = 0f,
                    peakSimilarity = 0f,
                    matched = false
                )
            )
        }
        val current = _state.value.listeningState
        if (current !is ListeningState.Listening && current !is ListeningState.Preparing) {
            startedEngineSpecificallyForTest = true
            startEngineInternal()
        } else {
            startedEngineSpecificallyForTest = false
        }
    }

    fun stopLiveCustomSoundTest() {
        activeTestSoundId = null
        _state.update { it.copy(liveCustomTest = null) }
        if (startedEngineSpecificallyForTest) {
            startedEngineSpecificallyForTest = false
            stopEngineInternal()
        }
    }

    fun showAlertPreview(alert: ActiveAlert) {
        _state.update { it.copy(activeAlert = alert) }
    }

    fun snoozeSound(soundKey: String, nowMillis: Long = System.currentTimeMillis()) {
        if (soundKey.isNotBlank()) {
            snoozedUntilBySoundKey[soundKey] = nowMillis + SoundAlertConfig.SNOOZE_DURATION_MILLIS
        }
        dismissActiveAlert()
    }

    fun isSoundSnoozed(soundKey: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val until = snoozedUntilBySoundKey[soundKey] ?: return false
        if (nowMillis >= until) {
            snoozedUntilBySoundKey.remove(soundKey)
            return false
        }
        return true
    }

    internal fun startEngineInternal() {
        val current = _state.value.listeningState
        if (current is ListeningState.Listening || current is ListeningState.Preparing) {
            return
        }

        customSoundMatcher.resetBuffer()
        _state.update {
            it.copy(
                listeningState = ListeningState.Preparing,
                liveTopPrediction = null
            )
        }

        scope.launch {
            when (val modelResult = modelManager.ensureModelReady()) {
                is ModelLoadState.Ready -> {
                    val started = classifierEngine.start(modelResult.source)
                    if (started) {
                        _state.update {
                            it.copy(listeningState = ListeningState.Listening)
                        }
                    } else {
                        scope.launch { preferencesRepository.setMonitoringActive(false) }
                        stopServiceIfRunning()
                    }
                }
                is ModelLoadState.Error -> {
                    scope.launch { preferencesRepository.setMonitoringActive(false) }
                    stopServiceIfRunning()
                    _state.update {
                        it.copy(
                            listeningState = ListeningState.Error(
                                title = modelResult.title,
                                message = modelResult.message,
                                resolutionHint = modelResult.resolutionHint
                            ),
                            audioLevel = 0f,
                            liveTopPrediction = null
                        )
                    }
                }
                else -> Unit
            }
        }
    }

    internal fun stopEngineInternal() {
        classifierEngine.stop()
        customSoundMatcher.resetBuffer()
        _state.update {
            it.copy(
                listeningState = ListeningState.Idle,
                audioLevel = 0f,
                liveTopPrediction = null
            )
        }
    }

    fun dismissActiveAlert() {
        alertManager.stopAllAlertEffects()
        _state.update { it.copy(activeAlert = null) }
    }

    private fun stopServiceIfRunning() {
        try {
            context.stopService(Intent(context, SoundMonitoringService::class.java))
        } catch (_: Exception) {
        }
    }

    private fun handleYamnetPredictions(
        predictions: List<ClassificationPrediction>,
        timestampMillis: Long
    ) {
        val topOverall = predictions.firstOrNull()
        _state.update { it.copy(liveTopPrediction = topOverall) }

        val prefs = latestPreferences
        if (prefs.enabledCategoryIds.isEmpty()) return

        val matched = predictions
            .asSequence()
            .filter { it.score >= prefs.confidenceThreshold }
            .mapNotNull { prediction ->
                val category = SoundCategory.matchYamnetLabel(
                    label = prediction.label,
                    enabledCategoryIds = prefs.enabledCategoryIds
                )
                if (category != null) Pair(category, prediction) else null
            }
            .firstOrNull() ?: return

        val (category, prediction) = matched
        if (isSoundSnoozed(category.id, timestampMillis)) return

        val cooldownMs = prefs.alertCooldownSeconds.coerceIn(5, 30) * 1000L
        val lastFired = lastAlertTimestampByCategory[category.id] ?: 0L
        if (timestampMillis - lastFired < cooldownMs) {
            return
        }
        lastAlertTimestampByCategory[category.id] = timestampMillis

        val soundConfig = prefs.configForCategory(category)
        val isUrgent = soundConfig.priority == AlertPriority.URGENT || category.isHighPriority

        if (prefs.visualAlertOverlayEnabled) {
            _state.update {
                it.copy(
                    activeAlert = ActiveAlert(
                        soundKey = category.id,
                        category = category,
                        customSoundName = null,
                        isCustom = false,
                        isHighPriority = isUrgent,
                        snoozeEnabled = soundConfig.snoozeEnabled,
                        confidence = prediction.score,
                        timestampMillis = timestampMillis
                    )
                )
            }
        }

        alertManager.triggerConfiguredAlert(
            ConfiguredAlertRequest(
                soundKey = category.id,
                category = category,
                customSoundId = null,
                soundName = category.displayName,
                alertMessage = category.displayName,
                timestampMillis = timestampMillis,
                confidence = prediction.score,
                config = soundConfig,
                preferences = prefs,
                isAppInForeground = isAppInForeground,
                isPreview = false
            )
        )

        scope.launch(Dispatchers.IO) {
            historyRepository.recordDetection(
                DetectionRecord(
                    categoryId = category.id,
                    soundName = category.displayName,
                    yamnetLabel = prediction.label,
                    confidence = prediction.score,
                    timestampMillis = timestampMillis
                )
            )
        }
    }

    private fun handleCustomSoundChunk(
        pcmChunk: ShortArray,
        count: Int,
        timestampMillis: Long
    ) {
        val testId = activeTestSoundId
        val evaluation = customSoundMatcher.processChunk(
            pcmChunk = pcmChunk,
            count = count,
            timestampMillis = timestampMillis,
            testSoundId = testId
        )

        if (testId != null) {
            val liveScore = evaluation.liveScoresById[testId] ?: 0f
            _state.update { current ->
                val existing = current.liveCustomTest
                if (existing != null && existing.soundId == testId) {
                    val newPeak = maxOf(existing.peakSimilarity, liveScore)
                    val matchedNow = existing.matched ||
                        (evaluation.triggeredMatch?.sound?.id == testId)
                    current.copy(
                        liveCustomTest = existing.copy(
                            currentSimilarity = liveScore,
                            peakSimilarity = newPeak,
                            matched = matchedNow
                        )
                    )
                } else {
                    current
                }
            }
        }

        val triggered: CustomSoundMatch = evaluation.triggeredMatch ?: return
        val sound = triggered.sound
        val soundKey = CustomSoundEntity.categoryIdFor(sound.id)
        if (isSoundSnoozed(soundKey, triggered.timestampMillis)) return

        val prefs = latestPreferences
        val soundConfig = sound.toAlertConfig()

        if (prefs.visualAlertOverlayEnabled) {
            _state.update {
                it.copy(
                    activeAlert = ActiveAlert(
                        soundKey = soundKey,
                        category = null,
                        customSoundName = sound.name,
                        isCustom = true,
                        isHighPriority = soundConfig.priority == AlertPriority.URGENT,
                        snoozeEnabled = soundConfig.snoozeEnabled,
                        confidence = triggered.similarityScore,
                        timestampMillis = triggered.timestampMillis
                    )
                )
            }
        }

        alertManager.triggerConfiguredAlert(
            ConfiguredAlertRequest(
                soundKey = soundKey,
                category = null,
                customSoundId = sound.id,
                soundName = sound.name,
                alertMessage = sound.name,
                timestampMillis = triggered.timestampMillis,
                confidence = triggered.similarityScore,
                config = soundConfig,
                preferences = prefs,
                isAppInForeground = isAppInForeground,
                isPreview = false
            )
        )

        scope.launch(Dispatchers.IO) {
            historyRepository.recordDetection(
                DetectionRecord(
                    categoryId = soundKey,
                    soundName = sound.name,
                    yamnetLabel = "Custom",
                    confidence = triggered.similarityScore,
                    timestampMillis = triggered.timestampMillis
                )
            )
        }
    }
}
