package com.example.audio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class ModelSource {
    data class BundledAsset(val assetPath: String) : ModelSource()
    data class LocalFile(val file: File) : ModelSource()
}

sealed class ModelLoadState {
    data object Idle : ModelLoadState()
    data object Checking : ModelLoadState()
    data class Downloading(val progress: Float) : ModelLoadState()
    data class Ready(val source: ModelSource) : ModelLoadState()
    data class Error(
        val title: String,
        val message: String,
        val resolutionHint: String
    ) : ModelLoadState()
}

class YamnetModelManager(private val context: Context) {

    private val _modelState = MutableStateFlow<ModelLoadState>(ModelLoadState.Idle)
    val modelState: StateFlow<ModelLoadState> = _modelState.asStateFlow()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    suspend fun ensureModelReady(): ModelLoadState = withContext(Dispatchers.IO) {
        val current = _modelState.value
        if (current is ModelLoadState.Ready) {
            return@withContext current
        }

        _modelState.value = ModelLoadState.Checking

        // 1. Prefer pre-bundled offline asset in app/src/main/assets/yamnet.tflite
        if (hasBundledAsset()) {
            val ready = ModelLoadState.Ready(ModelSource.BundledAsset(ASSET_FILE_NAME))
            _modelState.value = ready
            return@withContext ready
        }

        // 2. Check cached local copy in internal storage
        val cachedFile = cachedModelFile()
        if (isValidTfliteFile(cachedFile)) {
            val ready = ModelLoadState.Ready(ModelSource.LocalFile(cachedFile))
            _modelState.value = ready
            return@withContext ready
        }

        // 3. Download official MediaPipe YAMNet model once and cache locally
        downloadModelToCache(cachedFile)
    }

    private fun hasBundledAsset(): Boolean {
        return try {
            context.assets.open(ASSET_FILE_NAME).use { input ->
                val header = ByteArray(8)
                val read = input.read(header)
                read >= 8 && isTfliteMagic(header)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun cachedModelFile(): File {
        val dir = File(context.filesDir, "models")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, ASSET_FILE_NAME)
    }

    private fun isValidTfliteFile(file: File): Boolean {
        if (!file.exists() || file.length() < MIN_MODEL_BYTES) return false
        return try {
            file.inputStream().use { input ->
                val header = ByteArray(8)
                val read = input.read(header)
                read >= 8 && isTfliteMagic(header)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun isTfliteMagic(header: ByteArray): Boolean {
        // FlatBuffer TFLite models carry ASCII "TFL3" at bytes 4..7
        return header.size >= 8 &&
            header[4] == 'T'.code.toByte() &&
            header[5] == 'F'.code.toByte() &&
            header[6] == 'L'.code.toByte() &&
            header[7] == '3'.code.toByte()
    }

    private fun downloadModelToCache(targetFile: File): ModelLoadState {
        val tempFile = File(targetFile.parentFile, "$ASSET_FILE_NAME.download")
        return try {
            _modelState.value = ModelLoadState.Downloading(0f)
            val request = Request.Builder()
                .url(YAMNET_MODEL_URL)
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Server returned HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty response from model server")
                val totalBytes = body.contentLength()

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var copied = 0L
                        while (true) {
                            val bytesRead = input.read(buffer)
                            if (bytesRead == -1) break
                            output.write(buffer, 0, bytesRead)
                            copied += bytesRead
                            if (totalBytes > 0L) {
                                val progress = (copied.toFloat() / totalBytes.toFloat())
                                    .coerceIn(0f, 1f)
                                _modelState.value = ModelLoadState.Downloading(progress)
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (!isValidTfliteFile(tempFile)) {
                tempFile.delete()
                throw IOException("Downloaded file failed TFLite model integrity check.")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            val ready = ModelLoadState.Ready(ModelSource.LocalFile(targetFile))
            _modelState.value = ready
            ready
        } catch (e: Exception) {
            tempFile.delete()
            val error = ModelLoadState.Error(
                title = "YAMNet Model Unavailable",
                message = "Could not download or initialize the on-device YAMNet audio model (${e.localizedMessage ?: "network error"}).",
                resolutionHint = "Connect to Wi-Fi or mobile data once so SoundAware can fetch the 3.9 MB YAMNet model, then tap Retry Setup. Once downloaded, recognition works 100% offline."
            )
            _modelState.value = error
            error
        }
    }

    companion object {
        const val ASSET_FILE_NAME = "yamnet.tflite"
        private const val MIN_MODEL_BYTES = 1_000_000L
        const val YAMNET_MODEL_URL =
            "https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/1/yamnet.tflite"
    }
}
