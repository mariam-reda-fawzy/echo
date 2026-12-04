package com.example.audio.custom

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Compact acoustic signature extracted from 16 kHz mono PCM audio using MFCCs,
 * a loudness-normalized Mel-band spectral profile, and spectral descriptors.
 */
data class AcousticSignature(
    val mfccMean: FloatArray,      // 13 floats (L2 normalized)
    val mfccStd: FloatArray,       // 13 floats (L2 normalized)
    val melProfile: FloatArray,    // 16 floats (zero-mean unit-norm spectral shape)
    val spectralStats: FloatArray  // 7 floats (centroid, bandwidth, flatness, zcr, low/mid/high ratios)
) {
    fun serialize(): String {
        val all = FloatArray(TOTAL_DIM)
        var idx = 0
        mfccMean.copyInto(all, idx); idx += MFCC_COUNT
        mfccStd.copyInto(all, idx); idx += MFCC_COUNT
        melProfile.copyInto(all, idx); idx += MEL_PROFILE_BINS
        spectralStats.copyInto(all, idx)
        return all.joinToString(",") { "%.5f".format(java.util.Locale.US, it) }
    }

    companion object {
        const val MFCC_COUNT = 13
        const val MEL_PROFILE_BINS = 16
        const val SPECTRAL_STATS_COUNT = 7
        const val TOTAL_DIM = MFCC_COUNT + MFCC_COUNT + MEL_PROFILE_BINS + SPECTRAL_STATS_COUNT

        fun deserialize(csv: String): AcousticSignature? {
            if (csv.isBlank()) return null
            val parts = csv.split(",")
            if (parts.size != TOTAL_DIM) return null
            val values = FloatArray(TOTAL_DIM)
            for (i in 0 until TOTAL_DIM) {
                values[i] = parts[i].toFloatOrNull() ?: return null
                if (!values[i].isFinite()) return null
            }
            var idx = 0
            val mfccMean = values.copyOfRange(idx, idx + MFCC_COUNT); idx += MFCC_COUNT
            val mfccStd = values.copyOfRange(idx, idx + MFCC_COUNT); idx += MFCC_COUNT
            val melProfile = values.copyOfRange(idx, idx + MEL_PROFILE_BINS); idx += MEL_PROFILE_BINS
            val spectralStats = values.copyOfRange(idx, idx + SPECTRAL_STATS_COUNT)
            return AcousticSignature(mfccMean, mfccStd, melProfile, spectralStats)
        }
    }
}

/**
 * Pure-Kotlin on-device DSP feature extractor & similarity scorer for custom sound recognition.
 * Extracts MFCCs (C1..C13), Mel-band spectral shape, and spectral descriptors from 16 kHz mono audio.
 */
object AudioFeatureExtractor {

    private const val SAMPLE_RATE = 16_000
    private const val FRAME_SIZE = 512
    private const val HOP_SIZE = 256
    private const val NUM_SPECTRUM_BINS = FRAME_SIZE / 2 + 1 // 257
    private const val NUM_MEL_FILTERS = 24
    private const val MIN_ACTIVE_FRAME_RMS = 0.012f
    private const val PRE_EMPHASIS = 0.97f

    private val hannWindow: FloatArray by lazy {
        FloatArray(FRAME_SIZE) { n ->
            (0.5 - 0.5 * cos(2.0 * PI * n / (FRAME_SIZE - 1))).toFloat()
        }
    }

    private val melFilterbank: Array<FloatArray> by lazy {
        buildMelFilterbank(
            sampleRate = SAMPLE_RATE,
            fftSize = FRAME_SIZE,
            numFilters = NUM_MEL_FILTERS,
            minFreqHz = 80f,
            maxFreqHz = 7_600f
        )
    }

    // DCT-II basis for C1..C13 (skipping C0 so features are robust to loudness variations)
    private val dctMatrix: Array<FloatArray> by lazy {
        val scale = sqrt(2.0 / NUM_MEL_FILTERS).toFloat()
        Array(AcousticSignature.MFCC_COUNT) { k ->
            val coeffIndex = k + 1 // C1..C13
            FloatArray(NUM_MEL_FILTERS) { m ->
                (scale * cos(PI * coeffIndex * (m + 0.5) / NUM_MEL_FILTERS)).toFloat()
            }
        }
    }

    /**
     * Extracts an [AcousticSignature] from 16 kHz mono PCM samples.
     * Returns null if the signal is too short or essentially silent.
     */
    fun extractSignature(samples: ShortArray): AcousticSignature? {
        if (samples.size < FRAME_SIZE) return null

        // Convert to normalized floats in [-1, 1]
        val signal = FloatArray(samples.size) { i -> samples[i] / 32768f }

        // Compute overall RMS and adaptive frame activity gate
        val frameStarts = mutableListOf<Int>()
        val frameRmsList = mutableListOf<Float>()
        var maxRms = 0f

        var start = 0
        while (start + FRAME_SIZE <= signal.size) {
            var energy = 0f
            for (i in 0 until FRAME_SIZE) {
                val v = signal[start + i]
                energy += v * v
            }
            val rms = sqrt(energy / FRAME_SIZE)
            frameStarts.add(start)
            frameRmsList.add(rms)
            if (rms > maxRms) maxRms = rms
            start += HOP_SIZE
        }

        if (maxRms < MIN_ACTIVE_FRAME_RMS) return null

        // Keep frames carrying real acoustic content (ignoring leading/trailing silence)
        val activeThreshold = max(MIN_ACTIVE_FRAME_RMS, maxRms * 0.18f)
        val mfccSum = FloatArray(AcousticSignature.MFCC_COUNT)
        val mfccSqSum = FloatArray(AcousticSignature.MFCC_COUNT)
        val melSum = FloatArray(NUM_MEL_FILTERS)
        val specSum = FloatArray(AcousticSignature.SPECTRAL_STATS_COUNT)

        val fftReal = FloatArray(FRAME_SIZE)
        val fftImag = FloatArray(FRAME_SIZE)
        val powerSpec = FloatArray(NUM_SPECTRUM_BINS)
        val logMel = FloatArray(NUM_MEL_FILTERS)

        var activeFrames = 0

        for (frameIdx in frameStarts.indices) {
            if (frameRmsList[frameIdx] < activeThreshold) continue
            val offset = frameStarts[frameIdx]

            // Apply pre-emphasis + Hann window and compute zero-crossing rate
            var zeroCrossings = 0
            var prevRaw = signal[offset]
            for (i in 0 until FRAME_SIZE) {
                val cur = signal[offset + i]
                if (i > 0 && ((cur >= 0f && prevRaw < 0f) || (cur < 0f && prevRaw >= 0f))) {
                    zeroCrossings++
                }
                val preEmph = if (i == 0) cur else cur - PRE_EMPHASIS * prevRaw
                prevRaw = cur
                fftReal[i] = preEmph * hannWindow[i]
                fftImag[i] = 0f
            }

            fftInPlace(fftReal, fftImag)

            // Power spectrum + spectral descriptors
            var totalPower = 1e-10f
            var weightedFreq = 0f
            var logPowerSum = 0.0
            var lowPower = 0f
            var midPower = 0f
            var highPower = 0f

            for (bin in 0 until NUM_SPECTRUM_BINS) {
                val re = fftReal[bin]
                val im = fftImag[bin]
                val p = re * re + im * im
                powerSpec[bin] = p
                totalPower += p
                val freqRatio = bin.toFloat() / (NUM_SPECTRUM_BINS - 1).toFloat()
                weightedFreq += freqRatio * p
                logPowerSum += ln(p.toDouble() + 1e-12)

                val freqHz = bin * (SAMPLE_RATE.toFloat() / FRAME_SIZE)
                when {
                    freqHz < 1_000f -> lowPower += p
                    freqHz < 3_500f -> midPower += p
                    else -> highPower += p
                }
            }

            val centroid = (weightedFreq / totalPower).coerceIn(0f, 1f)
            var spreadSum = 0f
            for (bin in 0 until NUM_SPECTRUM_BINS) {
                val freqRatio = bin.toFloat() / (NUM_SPECTRUM_BINS - 1).toFloat()
                val diff = freqRatio - centroid
                spreadSum += diff * diff * powerSpec[bin]
            }
            val bandwidth = sqrt(spreadSum / totalPower).coerceIn(0f, 1f)
            val geometricMean = exp(logPowerSum / NUM_SPECTRUM_BINS).toFloat()
            val arithmeticMean = totalPower / NUM_SPECTRUM_BINS
            val flatness = (geometricMean / max(arithmeticMean, 1e-10f)).coerceIn(0f, 1f)
            val zcr = (zeroCrossings.toFloat() / FRAME_SIZE).coerceIn(0f, 1f)

            specSum[0] += centroid
            specSum[1] += bandwidth
            specSum[2] += flatness
            specSum[3] += zcr
            specSum[4] += (lowPower / totalPower).coerceIn(0f, 1f)
            specSum[5] += (midPower / totalPower).coerceIn(0f, 1f)
            specSum[6] += (highPower / totalPower).coerceIn(0f, 1f)

            // Mel filterbank energies
            for (m in 0 until NUM_MEL_FILTERS) {
                val filter = melFilterbank[m]
                var bandEnergy = 1e-9f
                for (bin in 0 until NUM_SPECTRUM_BINS) {
                    val w = filter[bin]
                    if (w > 0f) bandEnergy += powerSpec[bin] * w
                }
                val lm = ln(bandEnergy)
                logMel[m] = lm
                melSum[m] += lm
            }

            // DCT -> MFCC C1..C13
            for (k in 0 until AcousticSignature.MFCC_COUNT) {
                val basis = dctMatrix[k]
                var coeff = 0f
                for (m in 0 until NUM_MEL_FILTERS) {
                    coeff += logMel[m] * basis[m]
                }
                mfccSum[k] += coeff
                mfccSqSum[k] += coeff * coeff
            }

            activeFrames++
        }

        if (activeFrames < 3) return null

        val invCount = 1f / activeFrames
        val mfccMean = FloatArray(AcousticSignature.MFCC_COUNT) { k -> mfccSum[k] * invCount }
        val mfccStd = FloatArray(AcousticSignature.MFCC_COUNT) { k ->
            val variance = (mfccSqSum[k] * invCount) - (mfccMean[k] * mfccMean[k])
            sqrt(max(variance, 0f))
        }

        // Pool 24 Mel bands down to 16 bins & normalize to zero-mean unit-norm (loudness invariant)
        val melProfile = FloatArray(AcousticSignature.MEL_PROFILE_BINS) { i ->
            val startM = (i * NUM_MEL_FILTERS) / AcousticSignature.MEL_PROFILE_BINS
            val endM = max(startM + 1, ((i + 1) * NUM_MEL_FILTERS) / AcousticSignature.MEL_PROFILE_BINS)
            var sum = 0f
            for (m in startM until min(endM, NUM_MEL_FILTERS)) {
                sum += melSum[m] * invCount
            }
            sum / (endM - startM)
        }

        val spectralStats = FloatArray(AcousticSignature.SPECTRAL_STATS_COUNT) { i ->
            specSum[i] * invCount
        }

        return AcousticSignature(
            mfccMean = l2Normalize(mfccMean),
            mfccStd = l2Normalize(mfccStd),
            melProfile = zeroMeanUnitNorm(melProfile),
            spectralStats = spectralStats
        )
    }

    /**
     * Computes a bounded [0.0, 1.0] acoustic similarity score between two [AcousticSignature]s.
     */
    fun similarity(a: AcousticSignature, b: AcousticSignature): Float {
        val mfccCos = max(0f, dotProduct(a.mfccMean, b.mfccMean))
        val melCos = max(0f, dotProduct(a.melProfile, b.melProfile))

        // Euclidean distance decay for spectral stats & MFCC variance so unrelated profiles stay low
        val specDist = l2Distance(a.spectralStats, b.spectralStats)
        val specSim = exp(-2.4f * specDist)

        val stdCos = max(0f, dotProduct(a.mfccStd, b.mfccStd))

        val combined = (0.50f * mfccCos) +
            (0.25f * melCos) +
            (0.15f * specSim) +
            (0.10f * stdCos)

        return combined.coerceIn(0f, 1f)
    }

    /**
     * Trims leading and trailing low-energy silence from a recorded sample while preserving a tiny margin.
     */
    fun trimSilence(samples: ShortArray): ShortArray {
        if (samples.size < FRAME_SIZE * 2) return samples
        var peak = 0
        for (s in samples) {
            val a = kotlin.math.abs(s.toInt())
            if (a > peak) peak = a
        }
        if (peak < 350) return samples
        val gate = max(300, (peak * 0.08f).toInt())

        var first = 0
        while (first < samples.size && kotlin.math.abs(samples[first].toInt()) < gate) {
            first++
        }
        var last = samples.lastIndex
        while (last > first && kotlin.math.abs(samples[last].toInt()) < gate) {
            last--
        }

        val margin = SAMPLE_RATE / 10 // 100ms padding
        val start = max(0, first - margin)
        val end = min(samples.size, last + margin)
        if (end - start < FRAME_SIZE * 2) return samples
        return samples.copyOfRange(start, end)
    }

    private fun dotProduct(a: FloatArray, b: FloatArray): Float {
        var sum = 0f
        for (i in a.indices) sum += a[i] * b[i]
        return sum
    }

    private fun l2Distance(a: FloatArray, b: FloatArray): Float {
        var sum = 0f
        for (i in a.indices) {
            val d = a[i] - b[i]
            sum += d * d
        }
        return sqrt(sum)
    }

    private fun l2Normalize(vec: FloatArray): FloatArray {
        var normSq = 0f
        for (v in vec) normSq += v * v
        val norm = sqrt(normSq)
        if (norm < 1e-8f) return FloatArray(vec.size)
        return FloatArray(vec.size) { i -> vec[i] / norm }
    }

    private fun zeroMeanUnitNorm(vec: FloatArray): FloatArray {
        var mean = 0f
        for (v in vec) mean += v
        mean /= vec.size
        val centered = FloatArray(vec.size) { i -> vec[i] - mean }
        return l2Normalize(centered)
    }

    private fun hzToMel(hz: Float): Float = (2595.0 * kotlin.math.log10(1.0 + hz / 700.0)).toFloat()

    private fun melToHz(mel: Float): Float = (700.0 * (Math.pow(10.0, mel / 2595.0) - 1.0)).toFloat()

    private fun buildMelFilterbank(
        sampleRate: Int,
        fftSize: Int,
        numFilters: Int,
        minFreqHz: Float,
        maxFreqHz: Float
    ): Array<FloatArray> {
        val minMel = hzToMel(minFreqHz)
        val maxMel = hzToMel(maxFreqHz)
        val melPoints = FloatArray(numFilters + 2) { i ->
            minMel + (maxMel - minMel) * i / (numFilters + 1)
        }
        val binIndices = IntArray(numFilters + 2) { i ->
            val hz = melToHz(melPoints[i])
            ((fftSize + 1) * hz / sampleRate).toInt().coerceIn(0, fftSize / 2)
        }

        val numBins = fftSize / 2 + 1
        return Array(numFilters) { m ->
            val filter = FloatArray(numBins)
            val left = binIndices[m]
            val center = binIndices[m + 1]
            val right = binIndices[m + 2]

            if (center > left) {
                for (bin in left..center) {
                    filter[bin] = (bin - left).toFloat() / (center - left).toFloat()
                }
            }
            if (right > center) {
                for (bin in center..right) {
                    filter[bin] = (right - bin).toFloat() / (right - center).toFloat()
                }
            }
            filter
        }
    }

    /**
     * In-place radix-2 Cooley-Tukey FFT for power-of-two array sizes (512).
     */
    private fun fftInPlace(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val angle = -2.0 * PI / len
            val wLenRe = cos(angle).toFloat()
            val wLenIm = sin(angle).toFloat()
            val halfLen = len shr 1
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                for (k in 0 until halfLen) {
                    val uRe = real[i + k]
                    val uIm = imag[i + k]
                    val vRe = real[i + k + halfLen] * wRe - imag[i + k + halfLen] * wIm
                    val vIm = real[i + k + halfLen] * wIm + imag[i + k + halfLen] * wRe
                    real[i + k] = uRe + vRe
                    imag[i + k] = uIm + vIm
                    real[i + k + halfLen] = uRe - vRe
                    imag[i + k + halfLen] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    val nextWIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                    wIm = nextWIm
                }
                i += len
            }
            len = len shl 1
        }
    }
}
