package com.example.audio.custom

import com.example.data.local.CustomSoundEntity
import java.util.concurrent.ConcurrentHashMap

data class CustomSoundMatch(
    val sound: CustomSoundEntity,
    val similarityScore: Float,
    val timestampMillis: Long
)

data class CustomMatchEvaluation(
    val triggeredMatch: CustomSoundMatch?,
    val liveScoresById: Map<Long, Float>
)

private data class CompiledCustomSound(
    val entity: CustomSoundEntity,
    val signature: AcousticSignature
)

/**
 * Evaluates live 16 kHz PCM audio windows against saved custom sound acoustic signatures
 * using a rolling ring buffer, configurable per-sound thresholds, and per-sound cooldowns.
 */
class CustomSoundMatcher {

    private val ringBuffer = ShortArray(WINDOW_SAMPLES)
    private var writePos = 0
    private var samplesFilled = 0
    private val bufferLock = Any()

    @Volatile
    private var compiledSounds: List<CompiledCustomSound> = emptyList()

    private val lastAlertTimestampById = ConcurrentHashMap<Long, Long>()

    fun updateCustomSounds(sounds: List<CustomSoundEntity>) {
        compiledSounds = sounds.mapNotNull { entity ->
            val signature = AcousticSignature.deserialize(entity.featureSignatureCsv)
            if (signature != null) CompiledCustomSound(entity, signature) else null
        }
    }

    fun resetBuffer() {
        synchronized(bufferLock) {
            ringBuffer.fill(0)
            writePos = 0
            samplesFilled = 0
        }
    }

    /**
     * Appends live PCM samples from the shared microphone stream and evaluates similarity
     * against all loaded custom sounds.
     *
     * @param testSoundId Optional sound ID currently being tested by the user; always included in live scores even if disabled.
     */
    fun processChunk(
        pcmChunk: ShortArray,
        count: Int,
        timestampMillis: Long,
        testSoundId: Long? = null
    ): CustomMatchEvaluation {
        if (count <= 0) return CustomMatchEvaluation(null, emptyMap())

        val sounds = compiledSounds
        if (sounds.isEmpty()) return CustomMatchEvaluation(null, emptyMap())

        val fullWindow: ShortArray
        val shortWindow: ShortArray
        synchronized(bufferLock) {
            for (i in 0 until count) {
                ringBuffer[writePos] = pcmChunk[i]
                writePos = (writePos + 1) % WINDOW_SAMPLES
            }
            samplesFilled = minOf(WINDOW_SAMPLES, samplesFilled + count)
            if (samplesFilled < SHORT_WINDOW_SAMPLES) {
                return CustomMatchEvaluation(null, emptyMap())
            }
            fullWindow = readOrderedSamples(samplesFilled)
            shortWindow = if (fullWindow.size > SHORT_WINDOW_SAMPLES) {
                fullWindow.copyOfRange(fullWindow.size - SHORT_WINDOW_SAMPLES, fullWindow.size)
            } else {
                fullWindow
            }
        }

        val fullSig = AudioFeatureExtractor.extractSignature(fullWindow)
        val shortSig = if (shortWindow !== fullWindow) {
            AudioFeatureExtractor.extractSignature(shortWindow)
        } else {
            fullSig
        }

        if (fullSig == null && shortSig == null) {
            return CustomMatchEvaluation(null, emptyMap())
        }

        val liveScores = HashMap<Long, Float>(sounds.size)
        var bestTriggered: CustomSoundMatch? = null

        for (compiled in sounds) {
            val entity = compiled.entity
            val isTestingThis = testSoundId != null && entity.id == testSoundId
            val isActiveForDetection = entity.isEnabled && entity.isReady
            if (!isActiveForDetection && !isTestingThis) continue

            val scoreFull = fullSig?.let { AudioFeatureExtractor.similarity(it, compiled.signature) } ?: 0f
            val scoreShort = shortSig?.let { AudioFeatureExtractor.similarity(it, compiled.signature) } ?: 0f
            val bestScore = maxOf(scoreFull, scoreShort)
            liveScores[entity.id] = bestScore

            if (isActiveForDetection && bestScore >= entity.confidenceThreshold) {
                val cooldownMs = entity.cooldownSeconds * 1000L
                val lastFired = lastAlertTimestampById[entity.id] ?: 0L
                if (timestampMillis - lastFired >= cooldownMs) {
                    if (bestTriggered == null || bestScore > bestTriggered.similarityScore) {
                        bestTriggered = CustomSoundMatch(
                            sound = entity,
                            similarityScore = bestScore,
                            timestampMillis = timestampMillis
                        )
                    }
                }
            }
        }

        if (bestTriggered != null) {
            lastAlertTimestampById[bestTriggered.sound.id] = timestampMillis
        }

        return CustomMatchEvaluation(
            triggeredMatch = bestTriggered,
            liveScoresById = liveScores
        )
    }

    private fun readOrderedSamples(length: Int): ShortArray {
        val output = ShortArray(length)
        val startPos = (writePos - length + WINDOW_SAMPLES) % WINDOW_SAMPLES
        val firstPart = minOf(length, WINDOW_SAMPLES - startPos)
        System.arraycopy(ringBuffer, startPos, output, 0, firstPart)
        if (firstPart < length) {
            System.arraycopy(ringBuffer, 0, output, firstPart, length - firstPart)
        }
        return output
    }

    companion object {
        // 1.0 second rolling window at 16 kHz
        private const val WINDOW_SAMPLES = 16_000
        // 0.5 second sub-window so brief chimes/beeps aren't diluted by silence
        private const val SHORT_WINDOW_SAMPLES = 8_000
    }
}
