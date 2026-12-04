package com.example.service

import android.Manifest
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.SoundAwareApplication
import com.example.alert.AlertManager

class SoundMonitoringService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as SoundAwareApplication

        when (intent?.action) {
            ACTION_STOP_MONITORING -> {
                app.monitoringController.stopEngineInternal()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_MONITORING, null -> {
                val hasMicPermission = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

                if (!hasMicPermission) {
                    app.monitoringController.stopEngineInternal()
                    stopSelf()
                    return START_NOT_STICKY
                }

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
                    // Continue safely if system rejects foreground promotion
                }

                app.monitoringController.startEngineInternal()
                return START_STICKY
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        val app = application as SoundAwareApplication
        app.monitoringController.stopEngineInternal()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_MONITORING = "com.example.action.START_SOUND_MONITORING"
        const val ACTION_STOP_MONITORING = "com.example.action.STOP_SOUND_MONITORING"
    }
}
