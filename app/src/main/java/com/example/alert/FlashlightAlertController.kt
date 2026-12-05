package com.example.alert

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.example.model.FlashSpeed
import com.example.model.SoundAlertConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Controls safe, accessibility-friendly camera flashlight pulsing for sound alerts.
 * - Verifies device torch support safely without crashing on unsupported hardware.
 * - Uses moderate blink cadences (<= 1.7 Hz) and enforces a strict maximum duration cap.
 * - Guarantees the torch is turned OFF in all completion/cancellation paths.
 */
class FlashlightAlertController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val cameraManager: CameraManager? =
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val _isFlashing = MutableStateFlow(false)
    val isFlashing: StateFlow<Boolean> = _isFlashing.asStateFlow()

    @Volatile
    private var activeFlashJob: Job? = null

    @Volatile
    private var cachedTorchCameraId: String? = null

    fun hasTorchHardware(): Boolean = findTorchCameraId() != null

    fun startFlashing(
        durationSeconds: Int,
        speed: FlashSpeed
    ): Boolean {
        val cameraId = findTorchCameraId() ?: return false
        val safeDurationMs = durationSeconds
            .coerceIn(
                SoundAlertConfig.MIN_FLASH_DURATION_SECONDS,
                SoundAlertConfig.MAX_FLASH_DURATION_SECONDS
            ) * 1000L

        stopFlashing()

        val job = scope.launch {
            _isFlashing.value = true
            val endTimeMs = System.currentTimeMillis() + safeDurationMs
            try {
                while (isActive && System.currentTimeMillis() < endTimeMs) {
                    if (!setTorchMode(cameraId, true)) break
                    val remainingAfterOn = endTimeMs - System.currentTimeMillis()
                    if (remainingAfterOn <= 0L) break
                    delay(minOf(speed.onMs, remainingAfterOn))

                    setTorchMode(cameraId, false)
                    val remainingAfterOff = endTimeMs - System.currentTimeMillis()
                    if (remainingAfterOff <= 0L) break
                    delay(minOf(speed.offMs, remainingAfterOff))
                }
            } finally {
                withContext(NonCancellable) {
                    setTorchMode(cameraId, false)
                    _isFlashing.value = false
                }
            }
        }
        activeFlashJob = job
        return true
    }

    fun stopFlashing() {
        val previous = activeFlashJob
        activeFlashJob = null
        previous?.cancel()
        findTorchCameraId()?.let { setTorchMode(it, false) }
        _isFlashing.value = false
    }

    private fun findTorchCameraId(): String? {
        cachedTorchCameraId?.let { return it }
        val manager = cameraManager ?: return null
        val found = runCatching {
            val ids = manager.cameraIdList
            // Prefer back-facing camera with flash, fallback to any camera with flash
            ids.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: ids.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
        if (found != null) {
            cachedTorchCameraId = found
        }
        return found
    }

    private fun setTorchMode(cameraId: String, enabled: Boolean): Boolean {
        val manager = cameraManager ?: return false
        return runCatching {
            manager.setTorchMode(cameraId, enabled)
            true
        }.getOrDefault(false)
    }
}
