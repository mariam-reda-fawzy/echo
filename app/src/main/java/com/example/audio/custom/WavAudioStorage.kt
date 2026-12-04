package com.example.audio.custom

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/**
 * Stores and plays back 16 kHz mono 16-bit PCM WAV samples exclusively in app-private internal storage.
 */
class WavAudioStorage(private val context: Context) {

    private val storageDir: File
        get() = File(context.filesDir, DIRECTORY_NAME).apply {
            if (!exists()) mkdirs()
        }

    fun writePcm16MonoWav(
        samples: ShortArray,
        sampleRate: Int = TARGET_SAMPLE_RATE
    ): File {
        val outputFile = File(storageDir, "custom_sound_${UUID.randomUUID()}.wav")
        val dataSize = samples.size * 2
        val byteRate = sampleRate * 2 // mono, 16-bit

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM fmt chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        val pcmBytes = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in samples) {
            pcmBytes.putShort(sample)
        }

        FileOutputStream(outputFile).use { fos ->
            fos.write(header)
            fos.write(pcmBytes.array())
            fos.flush()
        }
        return outputFile
    }

    fun readPcm16MonoWav(file: File): ShortArray {
        if (!file.exists() || file.length() <= 44L) return ShortArray(0)
        val raw = BufferedInputStream(FileInputStream(file)).use { it.readBytes() }
        if (raw.size <= 44) return ShortArray(0)

        // Locate "data" chunk safely in case extra metadata chunks exist
        var offset = 12
        var dataOffset = 44
        var dataSize = raw.size - 44
        while (offset + 8 <= raw.size) {
            val chunkId = String(raw, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(raw, offset + 4, 4)
                .order(ByteOrder.LITTLE_ENDIAN).int
            if (chunkId == "data") {
                dataOffset = offset + 8
                dataSize = chunkSize.coerceIn(0, raw.size - dataOffset)
                break
            }
            if (chunkSize < 0) break
            offset += 8 + chunkSize + (chunkSize and 1)
        }

        val sampleCount = dataSize / 2
        val samples = ShortArray(sampleCount)
        val bb = ByteBuffer.wrap(raw, dataOffset, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            samples[i] = bb.short
        }
        return samples
    }

    fun deleteFileIfOwned(path: String) {
        if (path.isBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(storageDir.canonicalPath)) {
                file.delete()
            }
        }
    }

    suspend fun playWavFile(file: File) = withContext(Dispatchers.IO) {
        val samples = readPcm16MonoWav(file)
        if (samples.isEmpty()) return@withContext

        val minBuf = AudioTrack.getMinBufferSize(
            TARGET_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(TARGET_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, samples.size * 2))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            audioTrack.write(samples, 0, samples.size)
            audioTrack.play()
            val durationMs = (samples.size * 1000L) / TARGET_SAMPLE_RATE + 120L
            Thread.sleep(durationMs.coerceIn(250L, 12_000L))
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: Exception) {
        } finally {
            runCatching { audioTrack.stop() }
            runCatching { audioTrack.release() }
        }
    }

    companion object {
        const val DIRECTORY_NAME = "custom_sounds"
        const val TARGET_SAMPLE_RATE = 16_000
    }
}
