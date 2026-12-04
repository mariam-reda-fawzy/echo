package com.example.audio.custom

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

sealed class SampleRecordingState {
    data object Idle : SampleRecordingState()
    data class Recording(
        val elapsedMs: Long,
        val maxDurationMs: Long,
        val amplitude: Float
    ) : SampleRecordingState()
    data class Processing(val message: String = "Extracting acoustic features…") : SampleRecordingState()
    data class Completed(
        val file: File,
        val durationMs: Long,
        val signatureCsv: String
    ) : SampleRecordingState()
    data class Error(val message: String) : SampleRecordingState()
}

/**
 * Captures a short 16 kHz mono custom sound sample via AudioRecord, trims silence,
 * extracts its acoustic signature, and persists a WAV in app-private internal storage.
 */
class CustomSoundRecorder(
    private val wavStorage: WavAudioStorage
) {
    private val _state = MutableStateFlow<SampleRecordingState>(SampleRecordingState.Idle)
    val state: StateFlow<SampleRecordingState> = _state.asStateFlow()

    private val isRecordingFlag = AtomicBoolean(false)
    private var recordingJob: Job? = null

    @SuppressLint("MissingPermission")
    fun startRecording(scope: CoroutineScope) {
        if (isRecordingFlag.get()) return
        recordingJob?.cancel()

        recordingJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                _state.value = SampleRecordingState.Error("Microphone hardware is unavailable for 16 kHz recording.")
                return@launch
            }

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuf * 2, CHUNK_SAMPLES * 4)
                )
            } catch (_: SecurityException) {
                _state.value = SampleRecordingState.Error("Microphone permission is required to record a sound sample.")
                return@launch
            } catch (e: Exception) {
                _state.value = SampleRecordingState.Error("Could not initialize recorder: ${e.localizedMessage ?: "unknown error"}")
                return@launch
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                _state.value = SampleRecordingState.Error("Microphone is busy or unavailable. Please try again.")
                return@launch
            }

            val collected = ShortArray(MAX_SAMPLES)
            var totalSamples = 0
            val chunk = ShortArray(CHUNK_SAMPLES)
            isRecordingFlag.set(true)

            try {
                recorder.startRecording()
                val startTime = System.currentTimeMillis()
                _state.value = SampleRecordingState.Recording(0L, MAX_DURATION_MS, 0f)

                while (isActive && isRecordingFlag.get() && totalSamples < MAX_SAMPLES) {
                    val remaining = MAX_SAMPLES - totalSamples
                    val toRead = minOf(chunk.size, remaining)
                    val read = recorder.read(chunk, 0, toRead)
                    if (read > 0) {
                        System.arraycopy(chunk, 0, collected, totalSamples, read)
                        totalSamples += read

                        val rms = computeRms(chunk, read)
                        val elapsed = (System.currentTimeMillis() - startTime)
                            .coerceAtMost(MAX_DURATION_MS)
                        _state.value = SampleRecordingState.Recording(elapsed, MAX_DURATION_MS, rms)
                    } else if (read < 0) {
                        break
                    }
                }
            } catch (e: Exception) {
                _state.value = SampleRecordingState.Error("Recording failed: ${e.localizedMessage ?: "audio error"}")
                return@launch
            } finally {
                isRecordingFlag.set(false)
                runCatching {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                }
                runCatching { recorder.release() }
            }

            if (totalSamples < MIN_SAMPLES) {
                _state.value = SampleRecordingState.Error("Recording was too short. Hold closer to the sound for at least 0.5 seconds.")
                return@launch
            }

            _state.value = SampleRecordingState.Processing()

            val rawSamples = collected.copyOf(totalSamples)
            val trimmed = AudioFeatureExtractor.trimSilence(rawSamples)
            val signature = AudioFeatureExtractor.extractSignature(trimmed)

            if (signature == null) {
                _state.value = SampleRecordingState.Error("No clear sound was detected in the recording. Move closer to the sound source and try again.")
                return@launch
            }

            try {
                val savedFile = wavStorage.writePcm16MonoWav(trimmed, SAMPLE_RATE)
                val durationMs = (trimmed.size * 1000L) / SAMPLE_RATE
                _state.value = SampleRecordingState.Completed(
                    file = savedFile,
                    durationMs = durationMs,
                    signatureCsv = signature.serialize()
                )
            } catch (e: Exception) {
                _state.value = SampleRecordingState.Error("Failed to save sample locally: ${e.localizedMessage ?: "storage error"}")
            }
        }
    }

    fun stopRecording() {
        isRecordingFlag.set(false)
    }

    fun reset() {
        isRecordingFlag.set(false)
        recordingJob?.cancel()
        recordingJob = null
        _state.value = SampleRecordingState.Idle
    }

    private fun computeRms(samples: ShortArray, count: Int): Float {
        if (count <= 0) return 0f
        var sum = 0.0
        for (i in 0 until count) {
            val v = samples[i].toDouble() / 32768.0
            sum += v * v
        }
        return (sqrt(sum / count).toFloat() * 5.5f).coerceIn(0f, 1f)
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        const val MAX_DURATION_MS = 5_000L
        private const val MAX_SAMPLES = (SAMPLE_RATE * MAX_DURATION_MS / 1000L).toInt()
        private const val MIN_SAMPLES = SAMPLE_RATE / 2 // 0.5 seconds
        private const val CHUNK_SAMPLES = 1_600 // 100ms updates for smooth meter
    }
}
