package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import android.util.Log
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifierResult
import com.google.mediapipe.tasks.audio.core.RunningMode
import com.google.mediapipe.tasks.components.containers.AudioData
import com.google.mediapipe.tasks.core.BaseOptions
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

data class ClassificationPrediction(
    val label: String,
    val score: Float
)

interface SoundClassifierListener {
    fun onPredictions(predictions: List<ClassificationPrediction>, timestampMillis: Long)
    fun onAudioLevel(level: Float)
    fun onAudioChunk(pcmChunk: ShortArray, count: Int, timestampMillis: Long)
    fun onError(title: String, message: String, resolutionHint: String)
}

/**
 * Real-time on-device YAMNet sound classification engine powered by Google MediaPipe Tasks Audio
 * and Android AudioRecord (16 kHz, Mono, 16-bit PCM).
 */
class YamnetAudioClassifierEngine(
    private val context: Context,
    private val listener: SoundClassifierListener
) {
    private var audioClassifier: AudioClassifier? = null
    private var audioRecord: AudioRecord? = null
    private var audioData: AudioData? = null
    private var captureExecutor: ScheduledExecutorService? = null

    private val isRunning = AtomicBoolean(false)
    private val lastTimestampMs = AtomicLong(0L)

    @SuppressLint("MissingPermission")
    fun start(modelSource: ModelSource): Boolean {
        if (isRunning.get()) return true

        // 1. Initialize MediaPipe AudioClassifier with YAMNet
        try {
            val baseOptionsBuilder = BaseOptions.builder()
            when (modelSource) {
                is ModelSource.BundledAsset -> {
                    baseOptionsBuilder.setModelAssetPath(modelSource.assetPath)
                }
                is ModelSource.LocalFile -> {
                    baseOptionsBuilder.setModelAssetBuffer(mapFileToReadOnlyBuffer(modelSource.file))
                }
            }

            val options = AudioClassifier.AudioClassifierOptions.builder()
                .setBaseOptions(baseOptionsBuilder.build())
                .setRunningMode(RunningMode.AUDIO_STREAM)
                .setMaxResults(MAX_RESULTS)
                .setScoreThreshold(ENGINE_FLOOR_SCORE)
                .setResultListener { result ->
                    handleResult(result)
                }
                .setErrorListener { error ->
                    Log.e(TAG, "MediaPipe AudioClassifier error", error)
                    listener.onError(
                        title = "AI Classification Error",
                        message = error.localizedMessage ?: "YAMNet encountered an inference error.",
                        resolutionHint = "Stop and restart listening. If the issue persists, restart the app."
                    )
                }
                .build()

            audioClassifier = AudioClassifier.createFromOptions(context, options)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize YAMNet AudioClassifier", e)
            cleanup()
            listener.onError(
                title = "Model Initialization Failed",
                message = e.localizedMessage ?: "Could not load YAMNet into MediaPipe Tasks Audio.",
                resolutionHint = "Tap Retry Setup to re-verify the YAMNet model or restart SoundAware."
            )
            return false
        }

        // 2. Initialize Android AudioRecord configured for YAMNet (16 kHz, Mono, PCM 16-bit)
        val minBufferBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufferBytes <= 0) {
            cleanup()
            listener.onError(
                title = "Microphone Hardware Unavailable",
                message = "Your device did not report a supported 16 kHz mono audio buffer.",
                resolutionHint = "Close other apps using the microphone and try again."
            )
            return false
        }

        val targetBufferBytes = maxOf(minBufferBytes * 2, CHUNK_SAMPLES * 2 * 2)
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                targetBufferBytes
            )
        } catch (se: SecurityException) {
            cleanup()
            listener.onError(
                title = "Microphone Permission Denied",
                message = "Android blocked microphone access while starting AudioRecord.",
                resolutionHint = "Grant Microphone permission in app settings, then tap Start Listening."
            )
            return false
        } catch (e: Exception) {
            cleanup()
            listener.onError(
                title = "Audio Capture Error",
                message = e.localizedMessage ?: "Failed to initialize microphone capture.",
                resolutionHint = "Ensure no phone call or other voice app is locking the microphone."
            )
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            cleanup()
            listener.onError(
                title = "Microphone Busy or Unavailable",
                message = "AudioRecord could not initialize the microphone stream.",
                resolutionHint = "Close other apps using the microphone and tap Start Listening again."
            )
            return false
        }

        audioRecord = recorder
        val format = AudioData.AudioDataFormat.builder()
            .setNumOfChannels(NUM_CHANNELS)
            .setSampleRate(SAMPLE_RATE_HZ.toFloat())
            .build()
        audioData = AudioData.create(format, YAMNET_WINDOW_SAMPLES)

        try {
            recorder.startRecording()
        } catch (e: Exception) {
            cleanup()
            listener.onError(
                title = "Could Not Start Recording",
                message = e.localizedMessage ?: "Microphone failed to start audio capture.",
                resolutionHint = "Verify microphone access and try starting again."
            )
            return false
        }

        isRunning.set(true)
        lastTimestampMs.set(0L)

        // 3. Continuously read 16 kHz PCM frames and feed MediaPipe AUDIO_STREAM asynchronously
        val pcmChunk = ShortArray(CHUNK_SAMPLES)
        val executor = Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "SoundAware-AudioCapture").apply {
                priority = Thread.NORM_PRIORITY + 1
            }
        }
        captureExecutor = executor

        executor.scheduleWithFixedDelay(
            {
                if (!isRunning.get()) return@scheduleWithFixedDelay
                readAndClassifyChunk(pcmChunk)
            },
            0L,
            POLL_INTERVAL_MS,
            TimeUnit.MILLISECONDS
        )

        return true
    }

    private fun readAndClassifyChunk(pcmChunk: ShortArray) {
        val recorder = audioRecord ?: return
        val data = audioData ?: return
        val classifier = audioClassifier ?: return

        try {
            val readCount = recorder.read(pcmChunk, 0, pcmChunk.size)
            if (readCount > 0) {
                // Compute real normalized RMS amplitude for the live listening visualizer
                val rmsLevel = computeNormalizedRms(pcmChunk, readCount)
                listener.onAudioLevel(rmsLevel)

                // Share this exact live 16 kHz PCM chunk with custom sound feature matching (single mic session)
                listener.onAudioChunk(pcmChunk, readCount, System.currentTimeMillis())

                // Feed PCM samples into MediaPipe AudioData ring buffer
                data.load(pcmChunk, 0, readCount)

                // MediaPipe AUDIO_STREAM requires strictly monotonically increasing timestamps
                val now = SystemClock.uptimeMillis()
                val prev = lastTimestampMs.get()
                val monotonicTs = if (now > prev) now else prev + 1L
                lastTimestampMs.set(monotonicTs)

                classifier.classifyAsync(data, monotonicTs)
            } else if (readCount < 0) {
                Log.w(TAG, "AudioRecord.read returned error code: $readCount")
            }
        } catch (e: Exception) {
            if (isRunning.get()) {
                Log.e(TAG, "Error during audio capture/classification loop", e)
            }
        }
    }

    private fun handleResult(result: AudioClassifierResult) {
        if (!isRunning.get()) return
        val predictions = result.classificationResults()
            .flatMap { classificationResult ->
                classificationResult.classifications()
            }
            .flatMap { classifications ->
                classifications.categories()
            }
            .map { category ->
                val name = category.displayName().takeIf { it.isNotBlank() }
                    ?: category.categoryName()
                ClassificationPrediction(
                    label = name,
                    score = category.score()
                )
            }
            .sortedByDescending { it.score }

        if (predictions.isNotEmpty()) {
            listener.onPredictions(predictions, System.currentTimeMillis())
        }
    }

    fun stop() {
        isRunning.set(false)
        cleanup()
        listener.onAudioLevel(0f)
    }

    private fun cleanup() {
        captureExecutor?.let { exec ->
            exec.shutdownNow()
            try {
                exec.awaitTermination(300, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        captureExecutor = null

        audioRecord?.let { rec ->
            try {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
            } catch (_: Exception) {
            }
            try {
                rec.release()
            } catch (_: Exception) {
            }
        }
        audioRecord = null
        audioData = null

        audioClassifier?.let { clf ->
            try {
                clf.close()
            } catch (_: Exception) {
            }
        }
        audioClassifier = null
    }

    private fun mapFileToReadOnlyBuffer(file: File): ByteBuffer {
        FileInputStream(file).use { inputStream ->
            val channel = inputStream.channel
            return channel.map(FileChannel.MapMode.READ_ONLY, 0L, channel.size())
        }
    }

    private fun computeNormalizedRms(samples: ShortArray, count: Int): Float {
        if (count <= 0) return 0f
        var sumSquares = 0.0
        for (i in 0 until count) {
            val normalized = samples[i].toDouble() / Short.MAX_VALUE.toDouble()
            sumSquares += normalized * normalized
        }
        val rms = sqrt(sumSquares / count.toDouble()).toFloat()
        // Boost gentle ambient levels into a readable 0..1 visual range
        return (rms * 5.5f).coerceIn(0f, 1f)
    }

    companion object {
        private const val TAG = "YamnetAudioEngine"
        private const val SAMPLE_RATE_HZ = 16_000
        private const val NUM_CHANNELS = 1
        // YAMNet uses 0.975s (15,600 samples at 16 kHz) sliding windows
        private const val YAMNET_WINDOW_SAMPLES = 15_600
        // Read 0.35s chunks (~5,600 samples) for responsive overlapping inference
        private const val CHUNK_SAMPLES = 5_600
        private const val POLL_INTERVAL_MS = 100L
        private const val MAX_RESULTS = 8
        private const val ENGINE_FLOOR_SCORE = 0.05f
    }
}
