package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.alert.AlertManager
import com.example.audio.SoundMonitoringController
import com.example.audio.YamnetModelManager
import com.example.audio.custom.AudioFileImporter
import com.example.audio.custom.CustomSoundRecorder
import com.example.audio.custom.WavAudioStorage
import com.example.data.local.SoundAwareDatabase
import com.example.data.repository.CustomSoundRepository
import com.example.data.repository.DetectionHistoryRepository
import com.example.data.repository.UserPreferencesRepository

class SoundAwareApplication : Application() {

    private var startedMainActivityCount = 0

    val database: SoundAwareDatabase by lazy {
        SoundAwareDatabase.getInstance(this)
    }

    val historyRepository: DetectionHistoryRepository by lazy {
        DetectionHistoryRepository(database.detectionHistoryDao())
    }

    val customSoundRepository: CustomSoundRepository by lazy {
        CustomSoundRepository(database.customSoundDao())
    }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(this)
    }

    val alertManager: AlertManager by lazy {
        AlertManager(this)
    }

    val modelManager: YamnetModelManager by lazy {
        YamnetModelManager(this)
    }

    val wavAudioStorage: WavAudioStorage by lazy {
        WavAudioStorage(this)
    }

    val customSoundRecorder: CustomSoundRecorder by lazy {
        CustomSoundRecorder(wavAudioStorage)
    }

    val audioFileImporter: AudioFileImporter by lazy {
        AudioFileImporter(this, wavAudioStorage)
    }

    val monitoringController: SoundMonitoringController by lazy {
        SoundMonitoringController(
            context = this,
            modelManager = modelManager,
            historyRepository = historyRepository,
            preferencesRepository = preferencesRepository,
            customSoundRepository = customSoundRepository,
            alertManager = alertManager
        )
    }

    override fun onCreate() {
        super.onCreate()
        alertManager.ensureNotificationChannels()
        monitoringController.warmupModel()

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) {
                if (activity is MainActivity) {
                    startedMainActivityCount++
                    monitoringController.setAppInForeground(startedMainActivityCount > 0)
                }
            }
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) {
                if (activity is MainActivity) {
                    startedMainActivityCount = (startedMainActivityCount - 1).coerceAtLeast(0)
                    monitoringController.setAppInForeground(startedMainActivityCount > 0)
                }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) {
                if (activity is MainActivity && startedMainActivityCount == 0) {
                    monitoringController.setAppInForeground(false)
                }
            }
        })
    }
}
