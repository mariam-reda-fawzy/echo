package com.example

import com.example.audio.custom.AcousticSignature
import com.example.audio.custom.AudioFeatureExtractor
import com.example.audio.custom.CustomSoundMatcher
import com.example.data.local.CustomSoundEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class CustomSoundFeatureTest {

    private fun generateTone(freqHz: Double, durationSec: Double = 1.0, amplitude: Double = 0.6): ShortArray {
        val sampleRate = 16_000
        val count = (sampleRate * durationSec).toInt()
        return ShortArray(count) { i ->
            val sample = amplitude * sin(2.0 * PI * freqHz * i / sampleRate)
            (sample * Short.MAX_VALUE).toInt().toShort()
        }
    }

    @Test
    fun `extractSignature produces high similarity for same sound and low for distinct frequency`() {
        val chimeA = generateTone(freqHz = 2200.0, durationSec = 1.0, amplitude = 0.6)
        val chimeALouder = generateTone(freqHz = 2200.0, durationSec = 1.0, amplitude = 0.25)
        val lowHum = generateTone(freqHz = 260.0, durationSec = 1.0, amplitude = 0.6)

        val sigA = AudioFeatureExtractor.extractSignature(chimeA)
        val sigALouder = AudioFeatureExtractor.extractSignature(chimeALouder)
        val sigLow = AudioFeatureExtractor.extractSignature(lowHum)

        assertNotNull(sigA)
        assertNotNull(sigALouder)
        assertNotNull(sigLow)

        val sameScore = AudioFeatureExtractor.similarity(sigA!!, sigALouder!!)
        val differentScore = AudioFeatureExtractor.similarity(sigA, sigLow!!)

        assertTrue("Expected same-sound similarity >= 0.90, got $sameScore", sameScore >= 0.90f)
        assertTrue("Expected distinct-sound similarity < 0.60, got $differentScore", differentScore < 0.60f)
    }

    @Test
    fun `signature serialization roundtrip preserves similarity`() {
        val tone = generateTone(freqHz = 1400.0, durationSec = 0.8)
        val original = AudioFeatureExtractor.extractSignature(tone)!!
        val restored = AcousticSignature.deserialize(original.serialize())

        assertNotNull(restored)
        assertEquals(1.0f, AudioFeatureExtractor.similarity(original, restored!!), 0.01f)
    }

    @Test
    fun `matcher triggers on match and respects cooldown`() {
        val tone = generateTone(freqHz = 2600.0, durationSec = 1.0)
        val sigCsv = AudioFeatureExtractor.extractSignature(tone)!!.serialize()

        val customSound = CustomSoundEntity(
            id = 42L,
            name = "Microwave Beep",
            filePath = "/tmp/beep.wav",
            durationMs = 1000L,
            sourceType = CustomSoundEntity.SOURCE_RECORDED,
            isEnabled = true,
            vibrationEnabled = true,
            notificationEnabled = true,
            confidenceThreshold = 0.80f,
            cooldownSeconds = 10,
            featureSignatureCsv = sigCsv,
            isReady = true
        )

        val matcher = CustomSoundMatcher()
        matcher.updateCustomSounds(listOf(customSound))

        val firstEval = matcher.processChunk(tone, tone.size, timestampMillis = 10_000L)
        assertNotNull("Expected initial match to trigger", firstEval.triggeredMatch)
        assertEquals(42L, firstEval.triggeredMatch!!.sound.id)

        // Within 10-second cooldown window -> must not re-trigger
        val cooldownEval = matcher.processChunk(tone, tone.size, timestampMillis = 14_000L)
        assertNull("Expected cooldown to suppress duplicate notification", cooldownEval.triggeredMatch)

        // After 10-second cooldown -> should trigger again
        val afterCooldownEval = matcher.processChunk(tone, tone.size, timestampMillis = 21_000L)
        assertNotNull("Expected match after cooldown elapsed", afterCooldownEval.triggeredMatch)
    }
}
