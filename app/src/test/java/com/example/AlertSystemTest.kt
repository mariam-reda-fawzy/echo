package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alert.AlertCapabilities
import com.example.alert.AlertManager
import com.example.alert.AlertSessionAction
import com.example.alert.AlertSessionBus
import com.example.alert.ConfiguredAlertRequest
import com.example.alert.FullScreenAlertActivity
import com.example.alert.FullScreenAlertPayload
import com.example.data.local.CustomSoundEntity
import com.example.data.local.SoundAwareDatabase
import com.example.data.repository.UserPreferences
import com.example.data.repository.UserPreferencesRepository
import com.example.model.AlertPriority
import com.example.model.AlertStyle
import com.example.model.CombinedAlertOptions
import com.example.model.FlashSpeed
import com.example.model.SoundAlertConfig
import com.example.model.SoundCategory
import com.example.ui.theme.ThemeMode
import com.example.util.AppLanguage
import com.example.util.LocaleHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AlertSystemTest {

    @Test
    fun `soundAlertConfig serialization and deserialization preserves all properties`() {
        val original = SoundAlertConfig(
            alertStyle = AlertStyle.COMBINED,
            vibrationEnabled = true,
            flashlightEnabled = true,
            notificationEnabled = false,
            fullScreenEnabled = true,
            alertDurationSeconds = 30,
            snoozeEnabled = false,
            priority = AlertPriority.URGENT
        )

        val serialized = original.serialize()
        val restored = SoundAlertConfig.deserialize(serialized)

        assertNotNull(restored)
        assertEquals(original, restored)
    }

    @Test
    fun `smart category defaults configure Smoke Alarm, Doorbell, Baby Crying, and Calling appropriately`() {
        val smoke = SoundAlertConfig.defaultForCategory(SoundCategory.SMOKE_ALARM)
        assertEquals(AlertStyle.COMBINED, smoke.alertStyle)
        assertTrue(smoke.effectiveFlashlight())
        assertTrue(smoke.effectiveFullScreen())
        assertTrue(smoke.vibrationEnabled)
        assertEquals(AlertPriority.URGENT, smoke.priority)

        val doorbell = SoundAlertConfig.defaultForCategory(SoundCategory.DOORBELL)
        assertEquals(AlertStyle.STANDARD_NOTIFICATION, doorbell.alertStyle)
        assertTrue(doorbell.effectiveStandardNotification())
        assertFalse(doorbell.effectiveFlashlight())
        assertFalse(doorbell.effectiveFullScreen())

        val baby = SoundAlertConfig.defaultForCategory(SoundCategory.BABY_CRYING)
        assertEquals(AlertStyle.FULL_SCREEN_ALERT, baby.alertStyle)
        assertTrue(baby.effectiveFullScreen())

        val calling = SoundAlertConfig.defaultForCategory(SoundCategory.CALLING_SHOUTING)
        assertEquals(AlertStyle.FLASHING_LIGHT, calling.alertStyle)
        assertTrue(calling.effectiveFlashlight())
    }

    @Test
    fun `flash speeds stay strictly below photosensitive thresholds and flash duration is clamped`() {
        FlashSpeed.entries.forEach { speed ->
            val periodMs = speed.onMs + speed.offMs
            val hz = 1000.0 / periodMs.toDouble()
            assertTrue("FlashSpeed ${speed.name} exceeded safe 3 Hz bound: $hz Hz", hz <= 2.6)
        }

        val untilDismissed = SoundAlertConfig(alertStyle = AlertStyle.FLASHING_LIGHT, alertDurationSeconds = 0)
        assertEquals(15, untilDismissed.effectiveFlashDurationSeconds(15))

        val cappedFlash = SoundAlertConfig(alertStyle = AlertStyle.FLASHING_LIGHT, alertDurationSeconds = 60)
        assertEquals(
            SoundAlertConfig.MAX_FLASH_DURATION_SECONDS,
            cappedFlash.effectiveFlashDurationSeconds(15)
        )
    }

    @Test
    fun `customSoundEntity maps alert customization fields into SoundAlertConfig`() {
        val entity = CustomSoundEntity(
            name = "Front Gate Buzzer",
            filePath = "/tmp/gate.wav",
            durationMs = 1500L,
            sourceType = CustomSoundEntity.SOURCE_IMPORTED,
            vibrationEnabled = false,
            notificationEnabled = true,
            alertStyle = AlertStyle.COMBINED.name,
            flashlightEnabled = true,
            fullScreenEnabled = true,
            alertDurationSeconds = 30,
            snoozeEnabled = true,
            alertPriority = AlertPriority.URGENT.name,
            featureSignatureCsv = "0.1,0.2,0.3"
        )

        val config = entity.toAlertConfig()
        assertEquals(AlertStyle.COMBINED, config.alertStyle)
        assertFalse(config.vibrationEnabled)
        assertTrue(config.flashlightEnabled)
        assertTrue(config.notificationEnabled)
        assertTrue(config.fullScreenEnabled)
        assertEquals(30, config.alertDurationSeconds)
        assertTrue(config.snoozeEnabled)
        assertEquals(AlertPriority.URGENT, config.priority)
    }

    @Test
    fun `room database persists custom sound alert fields cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SoundAwareDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val insertedId = db.customSoundDao().insert(
                CustomSoundEntity(
                    name = "Kettle Whistle",
                    filePath = "/tmp/kettle.wav",
                    durationMs = 2000L,
                    sourceType = CustomSoundEntity.SOURCE_RECORDED,
                    alertStyle = AlertStyle.FULL_SCREEN_ALERT.name,
                    flashlightEnabled = false,
                    fullScreenEnabled = true,
                    alertDurationSeconds = 15,
                    snoozeEnabled = false,
                    alertPriority = AlertPriority.HIGH.name,
                    featureSignatureCsv = "0.1,0.2,0.3"
                )
            )
            val fetched = db.customSoundDao().getById(insertedId)
            assertNotNull(fetched)
            assertEquals(AlertStyle.FULL_SCREEN_ALERT.name, fetched!!.alertStyle)
            assertTrue(fetched.fullScreenEnabled)
            assertFalse(fetched.snoozeEnabled)
            assertEquals(15, fetched.alertDurationSeconds)
        } finally {
            db.close()
        }
    }

    @Test
    fun `alertManager posts standard notification and publishes full-screen payload when consented`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val manager = AlertManager(context)
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = Shadows.shadowOf(notificationManager)

        val standardPrefs = UserPreferences(
            notificationsEnabled = true,
            vibrationEnabled = false,
            defaultAlertStyle = AlertStyle.STANDARD_NOTIFICATION,
            flashlightConsentGranted = false,
            fullScreenConsentGranted = false
        )

        val doorbellRequest = ConfiguredAlertRequest(
            soundKey = SoundCategory.DOORBELL.id,
            category = SoundCategory.DOORBELL,
            customSoundId = null,
            soundName = "Doorbell",
            alertMessage = "Doorbell detected!",
            timestampMillis = 1_700_000_000_000L,
            confidence = 0.92f,
            config = SoundAlertConfig.defaultForCategory(SoundCategory.DOORBELL),
            preferences = standardPrefs,
            isAppInForeground = false,
            isPreview = true
        )

        // Without POST_NOTIFICATIONS on Android 13+, AlertManager safely skips notification without crashing
        manager.triggerConfiguredAlert(doorbellRequest)
        assertTrue(shadowNotificationManager.allNotifications.isEmpty())

        // Grant POST_NOTIFICATIONS and verify Standard Notification posts cleanly
        Shadows.shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        manager.triggerConfiguredAlert(doorbellRequest)

        assertTrue(
            "Expected standard notification to be posted when POST_NOTIFICATIONS is granted",
            shadowNotificationManager.allNotifications.isNotEmpty()
        )
        assertFalse(
            "Flashlight must never activate without consent",
            manager.isFlashlightActive.value
        )

        // Full-screen alert with explicit consent publishes session payload
        val fsPrefs = standardPrefs.copy(
            fullScreenConsentGranted = true,
            fullScreenAlertEnabled = true,
            combinedOptions = CombinedAlertOptions(
                fullScreen = true,
                flashlight = false,
                vibration = false,
                standardNotification = true
            )
        )

        manager.triggerConfiguredAlert(
            ConfiguredAlertRequest(
                soundKey = SoundCategory.BABY_CRYING.id,
                category = SoundCategory.BABY_CRYING,
                customSoundId = null,
                soundName = "Baby Crying",
                alertMessage = "Baby crying detected!",
                timestampMillis = 1_700_000_005_000L,
                confidence = 0.95f,
                config = SoundAlertConfig.defaultForCategory(SoundCategory.BABY_CRYING),
                preferences = fsPrefs,
                isAppInForeground = false,
                isPreview = true
            )
        )

        val activeFs = AlertSessionBus.activeFullScreenAlert.value
        assertNotNull(activeFs)
        assertEquals(SoundCategory.BABY_CRYING.id, activeFs!!.soundKey)

        // Dismiss clears session payload
        AlertSessionBus.emitAction(
            AlertSessionAction.Dismiss(
                soundKey = activeFs.soundKey,
                notificationId = activeFs.notificationId
            )
        )
        assertNull(AlertSessionBus.activeFullScreenAlert.value)
        manager.stopAllAlertEffects()
    }

    @Test
    fun `fullScreenAlertActivity intent preserves all alert payload extras`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val payload = FullScreenAlertPayload(
            alertId = 99L,
            soundKey = SoundCategory.SMOKE_ALARM.id,
            notificationId = 2001,
            category = SoundCategory.SMOKE_ALARM,
            customSoundName = null,
            soundName = "Smoke Alarm",
            alertMessage = "Smoke alarm detected!",
            timestampMillis = 1_700_000_010_000L,
            priority = AlertPriority.URGENT,
            durationSeconds = 30,
            snoozeEnabled = true,
            isFlashlightActive = true,
            isPreview = true
        )

        val intent = FullScreenAlertActivity.createIntent(context, payload)
        assertEquals(SoundCategory.SMOKE_ALARM.id, intent.getStringExtra("extra_sound_key"))
        assertEquals(2001, intent.getIntExtra("extra_notification_id", -1))
        assertEquals("URGENT", intent.getStringExtra("extra_priority"))
        assertEquals(30, intent.getIntExtra("extra_duration_seconds", -1))
        assertTrue(intent.getBooleanExtra("extra_snooze_enabled", false))
        assertTrue(intent.getBooleanExtra("extra_is_flashlight_active", false))
    }

    @Test
    fun `english and arabic localized alert strings and capability check resolve cleanly`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = LocaleHelper.createLocalizedContext(baseContext, AppLanguage.ENGLISH)
        val arContext = LocaleHelper.createLocalizedContext(baseContext, AppLanguage.ARABIC)

        assertEquals(
            "Doorbell detected!",
            enContext.getString(SoundCategory.DOORBELL.detectedBannerMessageRes)
        )
        assertTrue(
            "Expected non-empty Arabic translation for smoke alarm banner",
            arContext.getString(SoundCategory.SMOKE_ALARM.detectedBannerMessageRes).isNotBlank()
        )
        assertEquals(
            Configuration.SCREENLAYOUT_LAYOUTDIR_RTL,
            arContext.resources.configuration.layoutDirection.let {
                if (arContext.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) {
                    Configuration.SCREENLAYOUT_LAYOUTDIR_RTL
                } else {
                    0
                }
            }
        )

        AlertStyle.entries.forEach { style ->
            assertTrue(enContext.getString(style.titleRes).isNotBlank())
            assertTrue(arContext.getString(style.titleRes).isNotBlank())
        }

        val capabilities = AlertCapabilities.inspect(baseContext)
        // Ensures capabilities query does not crash on emulator/Robolectric
        assertNotNull(capabilities)
    }

    @Test
    fun `themeMode maps cleanly, persists in preferences, and has EN and AR strings`() = runBlocking {
        assertEquals(ThemeMode.SYSTEM, UserPreferences().themeMode)
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromName("LIGHT"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromName("DARK"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName("UNKNOWN"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName(null))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)

        repo.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, repo.userPreferencesFlow.first().themeMode)

        repo.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, repo.userPreferencesFlow.first().themeMode)

        repo.setThemeMode(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, repo.userPreferencesFlow.first().themeMode)

        val enContext = LocaleHelper.createLocalizedContext(context, AppLanguage.ENGLISH)
        val arContext = LocaleHelper.createLocalizedContext(context, AppLanguage.ARABIC)

        listOf(
            R.string.settings_appearance_title,
            R.string.settings_appearance_desc,
            R.string.theme_mode_light,
            R.string.theme_mode_dark,
            R.string.theme_mode_system
        ).forEach { resId ->
            assertTrue(enContext.getString(resId).isNotBlank())
            assertTrue(arContext.getString(resId).isNotBlank())
        }
    }
}
