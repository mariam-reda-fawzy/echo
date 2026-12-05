package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.alert.AlertCapabilities
import com.example.alert.AlertManager
import com.example.alert.AlertSessionBus
import com.example.alert.ConfiguredAlertRequest
import com.example.alert.FullScreenAlertActivity
import com.example.alert.NotificationDismissReceiver
import com.example.audio.ListeningState
import com.example.data.repository.UserPreferences
import com.example.model.AlertStyle
import com.example.model.SoundAlertConfig
import com.example.model.SoundCategory
import com.example.service.SoundMonitoringService
import com.example.util.AppLanguage
import com.example.util.LocaleHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackgroundAlertSystemTest {

    private lateinit var app: SoundAwareApplication
    private lateinit var notificationManager: NotificationManager

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext<Application>() as SoundAwareApplication
        notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS
        )
        ShadowSettings.setCanDrawOverlays(false)
        AlertSessionBus.clearFullScreenAlert()
        Shadows.shadowOf(app).clearNextStartedActivities()
    }

    @Test
    fun `scenario 1 - open and listening launches independent full-screen alert activity`() {
        val manager = AlertManager(app)
        val request = buildSmokeAlarmRequest(isAppInForeground = true)

        manager.triggerConfiguredAlert(request)

        val nextActivity = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull("Expected FullScreenAlertActivity to launch in foreground", nextActivity)
        assertEquals(FullScreenAlertActivity::class.java.name, nextActivity!!.component?.className)
        assertNotNull(AlertSessionBus.activeFullScreenAlert.value)
        manager.stopAllAlertEffects()
    }

    @Test
    @Config(sdk = [33])
    fun `scenario 2A - background while another app is open posts fullScreenIntent alarm notification without MainActivity`() {
        val manager = AlertManager(app)
        val shadowNm = Shadows.shadowOf(notificationManager)

        val request = buildSmokeAlarmRequest(isAppInForeground = false)
        manager.triggerConfiguredAlert(request)

        val posted = shadowNm.allNotifications.lastOrNull()
        assertNotNull("Expected alarm notification when Echo is in background", posted)
        assertEquals(Notification.CATEGORY_ALARM, posted!!.category)
        assertNotNull(
            "Expected fullScreenIntent attached on background alarm notification when permitted",
            posted.fullScreenIntent
        )
        assertTrue(
            "Expected Dismiss and Snooze actions on background alarm notification",
            posted.actions.size >= 2
        )
        assertEquals(
            "MainActivity should not be started by background alert",
            null,
            Shadows.shadowOf(app).nextStartedActivity
        )

        // Dismiss via NotificationDismissReceiver without opening Echo
        val dismissIntent = Intent(app, NotificationDismissReceiver::class.java).apply {
            action = NotificationDismissReceiver.ACTION_DISMISS_ALERT
            putExtra(NotificationDismissReceiver.EXTRA_SOUND_KEY, SoundCategory.SMOKE_ALARM.id)
            putExtra(NotificationDismissReceiver.EXTRA_NOTIFICATION_ID, 2000 + SoundCategory.SMOKE_ALARM.ordinal)
        }
        NotificationDismissReceiver().onReceive(app, dismissIntent)
        assertNull(AlertSessionBus.activeFullScreenAlert.value)
        manager.stopAllAlertEffects()
    }

    @Test
    @Config(sdk = [34])
    fun `scenario 2C - unlocked active app with Display over other apps granted immediately launches FullScreenAlertActivity without MainActivity`() {
        ShadowSettings.setCanDrawOverlays(true)
        val manager = AlertManager(app)

        val request = buildSmokeAlarmRequest(isAppInForeground = false)
        manager.triggerConfiguredAlert(request)

        val launched = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(
            "Expected FullScreenAlertActivity to interrupt unlocked active app when Display over other apps is granted",
            launched
        )
        assertEquals(FullScreenAlertActivity::class.java.name, launched!!.component?.className)
        assertTrue((launched.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertTrue((launched.flags and Intent.FLAG_ACTIVITY_NO_USER_ACTION) != 0)
        assertTrue(AlertCapabilities.inspect(app).canDisplayOverOtherApps)
        manager.stopAllAlertEffects()
    }

    @Test
    @Config(sdk = [34])
    fun `urgent alert channel enables high importance and vibration so heads-up peeking works on unlocked screens`() {
        val manager = AlertManager(app)
        manager.ensureNotificationChannels()
        val channel = notificationManager.getNotificationChannel(AlertManager.CHANNEL_ALERTS_URGENT_ID)
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel!!.importance)
        assertTrue(
            "Urgent alert channel must enable vibration so OEMs/Android do not suppress heads-up banners in silent mode",
            channel.shouldVibrate()
        )
    }

    @Test
    @Config(sdk = [34])
    fun `scenario 2B - Android 14+ without full-screen or overlay permission falls back to priority heads-up alarm notification`() {
        ShadowSettings.setCanDrawOverlays(false)
        val manager = AlertManager(app)
        val shadowNm = Shadows.shadowOf(notificationManager)

        val request = buildSmokeAlarmRequest(isAppInForeground = false)
        manager.triggerConfiguredAlert(request)

        val fallbackPosted = shadowNm.allNotifications.lastOrNull()
        assertNotNull("Expected fallback heads-up notification when full-screen permission is denied", fallbackPosted)
        assertEquals(Notification.CATEGORY_ALARM, fallbackPosted!!.category)
        assertNull(
            "fullScreenIntent must not be attached when OS denies USE_FULL_SCREEN_INTENT",
            fallbackPosted.fullScreenIntent
        )
        assertNotNull("Fallback notification must still open FullScreenAlertActivity on tap", fallbackPosted.contentIntent)
        manager.stopAllAlertEffects()
    }

    @Test
    @Config(sdk = [33])
    fun `scenario 3 and 4 - screen off and lock-screen configuration wakes screen and isolates FullScreenAlertActivity task`() {
        val component = android.content.ComponentName(app, FullScreenAlertActivity::class.java)
        val activityInfo = app.packageManager.getActivityInfo(component, PackageManager.GET_META_DATA)

        assertEquals(ActivityInfo.LAUNCH_SINGLE_INSTANCE, activityInfo.launchMode)
        assertTrue((activityInfo.flags and ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS) != 0)

        // Manifest attributes showWhenLocked & turnScreenOn are declared and activity launches independently
        val shadowNm = Shadows.shadowOf(notificationManager)
        val manager = AlertManager(app)
        val request = buildSmokeAlarmRequest(isAppInForeground = false)
        manager.triggerConfiguredAlert(request)

        val posted = shadowNm.allNotifications.lastOrNull()
        assertNotNull(posted)
        assertNotNull("fullScreenIntent must be set for lock-screen / screen-off wakeup", posted!!.fullScreenIntent)
        assertEquals(NotificationCompat.VISIBILITY_PUBLIC, posted.visibility)

        // Launching FullScreenAlertActivity independently from intent works without MainActivity
        val payload = AlertSessionBus.activeFullScreenAlert.value!!
        val controller = Robolectric.buildActivity(
            FullScreenAlertActivity::class.java,
            FullScreenAlertActivity.createIntent(app, payload)
        ).create().start().resume()
        assertFalse(controller.get().isFinishing)
        controller.pause().destroy()
        manager.stopAllAlertEffects()
    }

    @Test
    fun `scenario 5 - removing Echo from recent apps preserves active background monitoring service`(): Unit = runBlocking {
        app.preferencesRepository.setMonitoringActive(true)
        val serviceController = Robolectric.buildService(SoundMonitoringService::class.java)
        val service = serviceController.create().get()

        val startResult = service.onStartCommand(
            Intent(app, SoundMonitoringService::class.java).apply {
                action = SoundMonitoringService.ACTION_START_MONITORING
            },
            0,
            1
        )
        assertEquals(Service.START_STICKY, startResult)

        // Simulate swiping Echo away from Recents
        service.onTaskRemoved(Intent(Intent.ACTION_MAIN))
        assertTrue(
            "Persisted monitoring flag must stay true when task is removed",
            app.preferencesRepository.isMonitoringActiveOnce()
        )

        // Simulate OS sticky restart with null intent after task removal
        val stickyRestartResult = service.onStartCommand(null, 0, 2)
        assertEquals(Service.START_STICKY, stickyRestartResult)

        // Clean up
        service.onStartCommand(
            Intent(app, SoundMonitoringService::class.java).apply {
                action = SoundMonitoringService.ACTION_STOP_MONITORING
            },
            0,
            3
        )
        serviceController.destroy()
    }

    @Test
    fun `scenario 6 - stopping Echo monitoring service stops engine and prevents sticky restart`(): Unit = runBlocking {
        app.preferencesRepository.setMonitoringActive(true)
        val serviceController = Robolectric.buildService(SoundMonitoringService::class.java)
        val service = serviceController.create().get()

        val stopResult = service.onStartCommand(
            Intent(app, SoundMonitoringService::class.java).apply {
                action = SoundMonitoringService.ACTION_STOP_MONITORING
            },
            0,
            1
        )
        assertEquals(Service.START_NOT_STICKY, stopResult)
        assertFalse(
            "Persisted monitoring flag must be false after explicit Stop Listening",
            app.preferencesRepository.isMonitoringActiveOnce()
        )
        assertEquals(ListeningState.Idle, app.monitoringController.state.value.listeningState)

        // Null intent restart after explicit stop must not resume monitoring
        val restartAttempt = service.onStartCommand(null, 0, 2)
        assertEquals(Service.START_NOT_STICKY, restartAttempt)
        serviceController.destroy()
    }

    @Test
    fun `background restriction strings and OEM detection resolve in English and Arabic`() {
        assertTrue(AlertCapabilities.isAggressiveOemManufacturer("Samsung"))
        assertTrue(AlertCapabilities.isAggressiveOemManufacturer("Xiaomi"))
        assertFalse(AlertCapabilities.isAggressiveOemManufacturer("Google"))

        val enContext = LocaleHelper.createLocalizedContext(app, AppLanguage.ENGLISH)
        val arContext = LocaleHelper.createLocalizedContext(app, AppLanguage.ARABIC)

        listOf(
            R.string.settings_background_reliability_title,
            R.string.settings_background_reliability_desc,
            R.string.status_battery_unrestricted,
            R.string.status_battery_optimized,
            R.string.status_overlay_ready,
            R.string.status_overlay_needed,
            R.string.status_overlay_blocked_title,
            R.string.status_overlay_blocked_body,
            R.string.action_allow_overlay_apps,
            R.string.action_open_battery_settings,
            R.string.action_open_app_info,
            R.string.device_restriction_android_note,
            R.string.home_background_active_banner,
            R.string.home_setup_checklist_title,
            R.string.home_setup_checklist_body
        ).forEach { resId ->
            assertTrue(enContext.getString(resId).isNotBlank())
            assertTrue(arContext.getString(resId).isNotBlank())
        }
        assertTrue(enContext.getString(R.string.device_restriction_oem_note, "Samsung").contains("Samsung"))
        assertTrue(arContext.getString(R.string.device_restriction_oem_note, "Samsung").contains("Samsung"))
    }

    private fun buildSmokeAlarmRequest(isAppInForeground: Boolean): ConfiguredAlertRequest {
        return ConfiguredAlertRequest(
            soundKey = SoundCategory.SMOKE_ALARM.id,
            category = SoundCategory.SMOKE_ALARM,
            customSoundId = null,
            soundName = "Smoke Alarm",
            alertMessage = "Smoke alarm detected!",
            timestampMillis = System.currentTimeMillis(),
            confidence = 0.96f,
            config = SoundAlertConfig.defaultForCategory(SoundCategory.SMOKE_ALARM),
            preferences = UserPreferences(
                notificationsEnabled = true,
                vibrationEnabled = false,
                defaultAlertStyle = AlertStyle.COMBINED,
                fullScreenAlertEnabled = true,
                fullScreenConsentGranted = true
            ),
            isAppInForeground = isAppInForeground,
            isPreview = false
        )
    }
}
