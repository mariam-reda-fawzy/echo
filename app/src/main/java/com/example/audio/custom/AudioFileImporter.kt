package com.example.audio.custom

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

sealed class AudioImportResult {
    data class Success(
        val file: File,
        val durationMs: Long,
        val signatureCsv: String,
        val suggestedName: String
    ) : AudioImportResult()

    data class Error(val message: String) : AudioImportResult()
}

/**
 * Decodes user-selected audio files from Storage Access Framework URIs (zero storage permissions)
 * into 16 kHz mono 16-bit PCM WAV files in app-private internal storage and extracts acoustic features.
 */
class AudioFileImporter(
    private val context: Context,
    private val wavStorage: WavAudioStorage
) {

    suspend fun importFromUri(uri: Uri): AudioImportResult = withContext(Dispatchers.IO) {
        val suggestedName = queryDisplayName(uri)
            ?.substringBeforeLast('.')
            ?.trim()
            .orEmpty()

        val decoded = try {
            decodeAudioUriTo16kMono(uri)
        } catch (e: Exception) {
            return@withContext AudioImportResult.Error(
                "Could not decode this audio file (${e.localizedMessage ?: "unsupported format"}). Try a WAV, MP3, M4A, or OGG clip."
            )
        }

        if (decoded.size < MIN_SAMPLES) {
            return@withContext AudioImportResult.Error(
                "The selected audio clip is too short. Please choose a clip at least 0.5 seconds long."
            )
        }

        val trimmed = AudioFeatureExtractor.trimSilence(decoded)
        val signature = AudioFeatureExtractor.extractSignature(trimmed)
            ?: return@withContext AudioImportResult.Error(
                "No recognizable sound energy was found in this audio file. Try a clearer recording."
            )

        return@withContext try {
            val savedFile = wavStorage.writePcm16MonoWav(trimmed, TARGET_SAMPLE_RATE)
            val durationMs = (trimmed.size * 1000L) / TARGET_SAMPLE_RATE
            AudioImportResult.Success(
                file = savedFile,
                durationMs = durationMs,
                signatureCsv = signature.serialize(),
                suggestedName = suggestedName
            )
        } catch (e: Exception) {
            AudioImportResult.Error("Failed to save imported audio locally: ${e.localizedMessage ?: "storage error"}")
        }
    }

    private fun decodeAudioUriTo16kMono(uri: Uri): ShortArray {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)

            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = format
                    break
                }
            }

            if (audioTrackIndex == -1 || trackFormat == null) {
                throw IllegalArgumentException("No audio track found")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalArgumentException("Missing MIME type")

            var sampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                TARGET_SAMPLE_RATE
            }
            var channelCount = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                1
            }

            val codec = MediaCodec.createDecoderByType(mime)
            val pcmOutput = ByteArrayOutputStream()
            val maxSourceBytes = sampleRate * channelCount * 2 * MAX_IMPORT_SECONDS

            try {
                codec.configure(trackFormat, null, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false

                while (!sawOutputEos && pcmOutput.size() < maxSourceBytes) {
                    if (!sawInputEos) {
                        val inIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inIndex >= 0) {
                            val inputBuf = codec.getInputBuffer(inIndex)
                            if (inputBuf != null) {
                                val sampleSize = extractor.readSampleData(inputBuf, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(
                                        inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    sawInputEos = true
                                } else {
                                    codec.queueInputBuffer(
                                        inIndex, 0, sampleSize, extractor.sampleTime, 0
                                    )
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIndex = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                    when {
                        outIndex >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIndex)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val chunk = ByteArray(bufferInfo.size)
                                outBuf.get(chunk)
                                pcmOutput.write(chunk)
                            }
                            codec.releaseOutputBuffer(outIndex, false)
                            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                                sawOutputEos = true
                            }
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val newFormat = codec.outputFormat
                            if (newFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = newFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (newFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channelCount = newFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                        }
                    }
                }
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
            }

            val rawBytes = pcmOutput.toByteArray()
            val monoSamples = downmixPcm16ToMono(rawBytes, channelCount.coerceAtLeast(1))
            val resampled = resampleLinear(monoSamples, sampleRate.coerceAtLeast(8_000), TARGET_SAMPLE_RATE)
            return if (resampled.size > MAX_TARGET_SAMPLES) {
                resampled.copyOf(MAX_TARGET_SAMPLES)
            } else {
                resampled
            }
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun downmixPcm16ToMono(bytes: ByteArray, channels: Int): ShortArray {
        val totalShorts = bytes.size / 2
        val frames = totalShorts / channels
        if (frames <= 0) return ShortArray(0)

        val bb = ByteBuffer.wrap(bytes, 0, frames * channels * 2).order(ByteOrder.LITTLE_ENDIAN)
        val mono = ShortArray(frames)
        if (channels == 1) {
            for (i in 0 until frames) {
                mono[i] = bb.short
            }
        } else {
            for (f in 0 until frames) {
                var sum = 0
                for (c in 0 until channels) {
                    sum += bb.short.toInt()
                }
                mono[f] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return mono
    }

    private fun resampleLinear(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        if (input.isEmpty() || srcRate == dstRate) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLength = (input.size / ratio).toInt().coerceAtLeast(1)
        val output = ShortArray(outLength)
        for (i in 0 until outLength) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceAtMost(input.lastIndex)
            val frac = srcPos - idx0
            val interpolated = input[idx0] * (1.0 - frac) + input[idx1] * frac
            output[i] = interpolated.toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return output
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        cursor.getString(0)
                    } else {
                        null
                    }
                }
        }.getOrNull()
    }

    companion object {
        private const val TARGET_SAMPLE_RATE = 16_000
        private const val MIN_SAMPLES = TARGET_SAMPLE_RATE / 2 // 0.5s
        private const val MAX_IMPORT_SECONDS = 10
        private const val MAX_TARGET_SAMPLES = TARGET_SAMPLE_RATE * MAX_IMPORT_SECONDS
        private const val CODEC_TIMEOUT_US = 10_000L
    }
}
