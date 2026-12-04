package com.example

import android.app.Application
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
    }
}
