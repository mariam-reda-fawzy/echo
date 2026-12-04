package com.example.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.alert.AlertManager
import com.example.audio.custom.CustomSoundMatch
import com.example.audio.custom.CustomSoundMatcher
import com.example.data.local.CustomSoundEntity
import com.example.data.local.DetectionRecord
import com.example.data.repository.CustomSoundRepository
import com.example.data.repository.DetectionHistoryRepository
import com.example.data.repository.UserPreferences
import com.example.data.repository.UserPreferencesRepository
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
import java.util.Locale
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
    val category: SoundCategory?,
    val alertTitle: String,
    val alertMessage: String,
    val sourceLabel: String,
    val isHighPriority: Boolean,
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
    val liveCustomTest: LiveCustomTestStatus? = null
)

/**
 * Coordinates the single shared microphone stream for both YAMNet predefined recognition
 * and on-device DSP custom sound matching, avoiding duplicate AudioRecord sessions.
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

    private val lastAlertTimestampByCategory = ConcurrentHashMap<String, Long>()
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
    }

    fun warmupModel() {
        scope.launch {
            modelManager.ensureModelReady()
        }
    }

    fun startMonitoringWithService() {
        startedEngineSpecificallyForTest = false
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
        stopEngineInternal()
        stopServiceIfRunning()
    }

    /**
     * Temporarily releases the monitoring microphone before recording a new custom sound sample
     * so there are never two concurrent AudioRecord instances.
     */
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

    /**
     * Tests a saved custom sound using the shared live microphone stream.
     * Reuses the active stream if already listening, or starts it temporarily without creating a duplicate session.
     */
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
                        stopServiceIfRunning()
                    }
                }
                is ModelLoadState.Error -> {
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

        val lastFired = lastAlertTimestampByCategory[category.id] ?: 0L
        if (timestampMillis - lastFired < ALERT_COOLDOWN_MS) {
            return
        }
        lastAlertTimestampByCategory[category.id] = timestampMillis

        _state.update {
            it.copy(
                activeAlert = ActiveAlert(
                    category = category,
                    alertTitle = category.alertTitle,
                    alertMessage = category.alertMessage,
                    sourceLabel = "YAMNet: ${prediction.label}",
                    isHighPriority = category.isHighPriority,
                    confidence = prediction.score,
                    timestampMillis = timestampMillis
                )
            )
        }

        alertManager.triggerAlert(
            category = category,
            confidence = prediction.score,
            timestampMillis = timestampMillis,
            notificationsEnabled = prefs.notificationsEnabled,
            vibrationEnabled = prefs.vibrationEnabled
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

        // 1. Update active in-app alert banner immediately
        _state.update {
            it.copy(
                activeAlert = ActiveAlert(
                    category = null,
                    alertTitle = "${sound.name.uppercase(Locale.getDefault())} DETECTED",
                    alertMessage = "Your custom sound \"${sound.name}\" has been recognized.",
                    sourceLabel = "Custom Sound Match",
                    isHighPriority = false,
                    confidence = triggered.similarityScore,
                    timestampMillis = triggered.timestampMillis
                )
            )
        }

        // 2. Immediately show Android notification and trigger vibration per this custom sound's settings
        alertManager.triggerCustomSoundAlert(
            customSoundId = sound.id,
            soundName = sound.name,
            confidence = triggered.similarityScore,
            timestampMillis = triggered.timestampMillis,
            notificationsEnabled = sound.notificationEnabled,
            vibrationEnabled = sound.vibrationEnabled
        )

        // 3. Persist custom sound detection in Room detection history
        scope.launch(Dispatchers.IO) {
            historyRepository.recordDetection(
                DetectionRecord(
                    categoryId = CustomSoundEntity.categoryIdFor(sound.id),
                    soundName = sound.name,
                    yamnetLabel = "Custom Sound Match",
                    confidence = triggered.similarityScore,
                    timestampMillis = triggered.timestampMillis
                )
            )
        }
    }

    companion object {
        const val ALERT_COOLDOWN_MS = 10_000L
    }
}
