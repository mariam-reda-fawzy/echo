package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.SoundAwareApplication
import com.example.alert.AlertManager
import kotlinx.coroutines.runBlocking

class SoundMonitoringService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as SoundAwareApplication

        when (intent?.action) {
            ACTION_STOP_MONITORING -> {
                app.monitoringController.handleServiceStopCommand()
                releaseWakeLock()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_MONITORING -> {
                if (!hasMicrophonePermission()) {
                    app.monitoringController.handleServiceStopCommand()
                    releaseWakeLock()
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }

                promoteToForeground(app)
                acquireWakeLock()
                app.monitoringController.startEngineInternal()
                return START_STICKY
            }

            null -> {
                // System restarted a sticky service (e.g., after low memory or task swipe)
                val shouldKeepListening = runCatching {
                    runBlocking { app.preferencesRepository.isMonitoringActiveOnce() }
                }.getOrDefault(false)

                if (!shouldKeepListening || !hasMicrophonePermission()) {
                    app.monitoringController.stopEngineInternal()
                    releaseWakeLock()
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }

                promoteToForeground(app)
                acquireWakeLock()
                app.monitoringController.startEngineInternal()
                return START_STICKY
            }
        }

        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep background monitoring alive even if the user removes Echo from Recent Apps
        val app = application as SoundAwareApplication
        val shouldKeepListening = runCatching {
            runBlocking { app.preferencesRepository.isMonitoringActiveOnce() }
        }.getOrDefault(false)

        if (shouldKeepListening && hasMicrophonePermission()) {
            promoteToForeground(app)
            acquireWakeLock()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        releaseWakeLock()
        val app = application as SoundAwareApplication
        app.monitoringController.stopEngineInternal()
        super.onDestroy()
    }

    private fun hasMicrophonePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun promoteToForeground(app: SoundAwareApplication) {
        val notification = app.alertManager.buildMonitoringNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceCompat.startForeground(
                    this,
                    AlertManager.MONITORING_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(AlertManager.MONITORING_NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            // Continue safely on environments that restrict foreground promotion (e.g., Robolectric)
        }
    }

    private fun stopForegroundCompat() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock() {
        runCatching {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val existing = wakeLock
            if (existing != null && existing.isHeld) return
            val lock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                WAKELOCK_TAG
            ).apply {
                setReferenceCounted(false)
                acquire()
            }
            wakeLock = lock
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            val existing = wakeLock
            if (existing != null && existing.isHeld) {
                existing.release()
            }
        }
        wakeLock = null
    }

    companion object {
        const val ACTION_START_MONITORING = "com.example.action.START_SOUND_MONITORING"
        const val ACTION_STOP_MONITORING = "com.example.action.STOP_SOUND_MONITORING"
        private const val WAKELOCK_TAG = "Echo:SoundMonitoringWakeLock"
    }
}
