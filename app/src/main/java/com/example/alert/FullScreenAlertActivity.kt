package com.example.alert

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.SoundAwareApplication
import com.example.model.AlertPriority
import com.example.model.SoundAlertConfig
import com.example.model.SoundCategory
import com.example.ui.components.EchoLogoMark
import com.example.ui.theme.AlertRed
import com.example.ui.theme.EchoObsidian
import com.example.ui.theme.EchoPrimary
import com.example.ui.theme.EchoWaveViolet
import com.example.ui.theme.SoundAwareTheme
import com.example.util.AppLanguage
import com.example.util.EchoLocaleContext
import com.example.util.LocalEchoLocale
import com.example.util.LocaleHelper
import com.example.util.echoString
import kotlinx.coroutines.delay

/**
 * Alarm-style full-screen alert screen shown when an important monitored sound is detected
 * (when permitted by Android lock-screen / full-screen notification rules) or during an alert preview.
 */
class FullScreenAlertActivity : ComponentActivity() {

    private var initialPayload: FullScreenAlertPayload? = null
    private var wakeupLock: PowerManager.WakeLock? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenBehavior()

        initialPayload = parseIntentPayload(intent)
        val app = application as SoundAwareApplication

        setContent {
            val prefs by app.preferencesRepository.userPreferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.repository.UserPreferences()
            )
            val busPayload by AlertSessionBus.activeFullScreenAlert.collectAsStateWithLifecycle()
            val isFlashActive by app.alertManager.isFlashlightActive.collectAsStateWithLifecycle()

            val activePayload = busPayload ?: initialPayload
            val baseContext = LocalContext.current
            val language = prefs.language
            val echoLocaleContext = remember(baseContext, language) {
                EchoLocaleContext(
                    language = language,
                    localizedContext = LocaleHelper.createLocalizedContext(baseContext, language)
                )
            }
            val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            // Close immediately when alert is dismissed/snoozed from notification or monitoring stop
            LaunchedEffect(Unit) {
                AlertSessionBus.actions.collect { action ->
                    if (action is AlertSessionAction.Dismiss || action is AlertSessionAction.Snooze) {
                        initialPayload = null
                        finishAndRemoveTaskSafe()
                    }
                }
            }

            // Respect configured finite alert duration if > 0 (0 = keep visible until dismissed)
            val current = activePayload

            // Stop alert effects and return to previous app cleanly on system Back
            BackHandler(enabled = current != null) {
                current?.let { handleDismiss(app, it) }
            }

            if (current != null && current.durationSeconds > 0) {
                LaunchedEffect(current.alertId, current.durationSeconds) {
                    delay(current.durationSeconds * 1000L)
                    handleDismiss(app, current)
                }
            }

            SoundAwareTheme(isArabic = language == AppLanguage.ARABIC, darkTheme = true) {
                CompositionLocalProvider(
                    LocalEchoLocale provides echoLocaleContext,
                    LocalLayoutDirection provides layoutDirection
                ) {
                    if (current != null) {
                        FullScreenAlertScreen(
                            payload = current,
                            isFlashlightActive = isFlashActive,
                            onDismiss = { handleDismiss(app, current) },
                            onSnooze = { handleSnooze(app, current) }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(EchoObsidian)
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureLockScreenBehavior()
        initialPayload = parseIntentPayload(intent)
        initialPayload?.let { AlertSessionBus.publishFullScreenAlert(it) }
    }

    override fun onDestroy() {
        releaseWakeupLock()
        super.onDestroy()
    }

    private fun handleDismiss(app: SoundAwareApplication, payload: FullScreenAlertPayload) {
        initialPayload = null
        app.alertManager.stopAllAlertEffects(payload.notificationId)
        AlertSessionBus.emitAction(
            AlertSessionAction.Dismiss(
                soundKey = payload.soundKey,
                notificationId = payload.notificationId
            )
        )
        finishAndRemoveTaskSafe()
    }

    private fun handleSnooze(app: SoundAwareApplication, payload: FullScreenAlertPayload) {
        initialPayload = null
        app.alertManager.stopAllAlertEffects(payload.notificationId)
        AlertSessionBus.emitAction(
            AlertSessionAction.Snooze(
                soundKey = payload.soundKey,
                notificationId = payload.notificationId,
                snoozeMillis = SoundAlertConfig.SNOOZE_DURATION_MILLIS
            )
        )
        finishAndRemoveTaskSafe()
    }

    private fun finishAndRemoveTaskSafe() {
        releaseWakeupLock()
        runCatching { finishAndRemoveTask() }.onFailure { finish() }
    }

    @SuppressLint("WakelockTimeout")
    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Belt-and-suspenders screen wakeup for OEM devices when screen is currently off
        runCatching {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (!powerManager.isInteractive) {
                releaseWakeupLock()
                @Suppress("DEPRECATION")
                wakeupLock = powerManager.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "Echo:FullScreenAlertWakeup"
                ).apply {
                    setReferenceCounted(false)
                    acquire(3_000L)
                }
            }
        }
    }

    private fun releaseWakeupLock() {
        runCatching {
            val lock = wakeupLock
            if (lock != null && lock.isHeld) {
                lock.release()
            }
        }
        wakeupLock = null
    }

    private fun parseIntentPayload(intent: Intent?): FullScreenAlertPayload? {
        if (intent == null) return null
        val soundKey = intent.getStringExtra(EXTRA_SOUND_KEY) ?: return null
        val categoryId = intent.getStringExtra(EXTRA_CATEGORY_ID)
        val category = categoryId?.let { SoundCategory.fromId(it) }
        return FullScreenAlertPayload(
            alertId = intent.getLongExtra(EXTRA_ALERT_ID, System.currentTimeMillis()),
            soundKey = soundKey,
            notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 2000),
            category = category,
            customSoundName = intent.getStringExtra(EXTRA_CUSTOM_SOUND_NAME),
            soundName = intent.getStringExtra(EXTRA_SOUND_NAME).orEmpty(),
            alertMessage = intent.getStringExtra(EXTRA_ALERT_MESSAGE).orEmpty(),
            timestampMillis = intent.getLongExtra(EXTRA_TIMESTAMP_MILLIS, System.currentTimeMillis()),
            priority = AlertPriority.fromName(intent.getStringExtra(EXTRA_PRIORITY)),
            durationSeconds = intent.getIntExtra(EXTRA_DURATION_SECONDS, 0),
            snoozeEnabled = intent.getBooleanExtra(EXTRA_SNOOZE_ENABLED, true),
            isFlashlightActive = intent.getBooleanExtra(EXTRA_IS_FLASHLIGHT_ACTIVE, false),
            isPreview = intent.getBooleanExtra(EXTRA_IS_PREVIEW, false)
        )
    }

    companion object {
        private const val EXTRA_ALERT_ID = "extra_alert_id"
        private const val EXTRA_SOUND_KEY = "extra_sound_key"
        private const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        private const val EXTRA_CATEGORY_ID = "extra_category_id"
        private const val EXTRA_CUSTOM_SOUND_NAME = "extra_custom_sound_name"
        private const val EXTRA_SOUND_NAME = "extra_sound_name"
        private const val EXTRA_ALERT_MESSAGE = "extra_alert_message"
        private const val EXTRA_TIMESTAMP_MILLIS = "extra_timestamp_millis"
        private const val EXTRA_PRIORITY = "extra_priority"
        private const val EXTRA_DURATION_SECONDS = "extra_duration_seconds"
        private const val EXTRA_SNOOZE_ENABLED = "extra_snooze_enabled"
        private const val EXTRA_IS_FLASHLIGHT_ACTIVE = "extra_is_flashlight_active"
        private const val EXTRA_IS_PREVIEW = "extra_is_preview"

        fun createIntent(context: Context, payload: FullScreenAlertPayload): Intent {
            return Intent(context, FullScreenAlertActivity::class.java).apply {
                putExtra(EXTRA_ALERT_ID, payload.alertId)
                putExtra(EXTRA_SOUND_KEY, payload.soundKey)
                putExtra(EXTRA_NOTIFICATION_ID, payload.notificationId)
                putExtra(EXTRA_CATEGORY_ID, payload.category?.id)
                putExtra(EXTRA_CUSTOM_SOUND_NAME, payload.customSoundName)
                putExtra(EXTRA_SOUND_NAME, payload.soundName)
                putExtra(EXTRA_ALERT_MESSAGE, payload.alertMessage)
                putExtra(EXTRA_TIMESTAMP_MILLIS, payload.timestampMillis)
                putExtra(EXTRA_PRIORITY, payload.priority.name)
                putExtra(EXTRA_DURATION_SECONDS, payload.durationSeconds)
                putExtra(EXTRA_SNOOZE_ENABLED, payload.snoozeEnabled)
                putExtra(EXTRA_IS_FLASHLIGHT_ACTIVE, payload.isFlashlightActive)
                putExtra(EXTRA_IS_PREVIEW, payload.isPreview)
            }
        }
    }
}

@Composable
fun FullScreenAlertScreen(
    payload: FullScreenAlertPayload,
    isFlashlightActive: Boolean,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    modifier: Modifier = Modifier
) {
    val echoLocale = LocalEchoLocale.current
    val isUrgent = payload.priority == AlertPriority.URGENT
    val accentColor = if (isUrgent) AlertRed else EchoWaveViolet
    val iconVector = payload.category?.icon ?: Icons.Rounded.GraphicEq

    val localizedTitle = payload.category?.let { echoString(it.alertTitleRes) }
        ?: payload.soundName
    val localizedMessage = payload.category?.let { echoString(it.detectedBannerMessageRes) }
        ?: payload.alertMessage.ifBlank {
            echoString(R.string.alert_custom_detected_exclamation, payload.soundName)
        }
    val formattedTime = LocaleHelper.formatTimeOnly(payload.timestampMillis, echoLocale.language)

    val pulseTransition = rememberInfiniteTransition(label = "fullscreen_alert_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        EchoObsidian,
                        if (isUrgent) Color(0xFF1F0A10) else Color(0xFF130F26),
                        EchoObsidian
                    )
                )
            )
            .safeDrawingPadding()
            .testTag("fullscreen_alert_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Official untouched Echo logo + priority badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EchoLogoMark(size = 44.dp, cornerRadius = 13.dp)
                    Column {
                        Text(
                            text = echoString(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        if (payload.isPreview) {
                            Text(
                                text = echoString(R.string.alert_preview_mode_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = EchoWaveViolet
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isUrgent) {
                                Icons.Rounded.PriorityHigh
                            } else {
                                Icons.Rounded.NotificationsActive
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isUrgent) {
                                echoString(R.string.alert_urgent_badge)
                            } else {
                                echoString(R.string.alert_detected_badge)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Center hero: Large recognizable sound icon, giant sound title, clear message & timestamp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(168.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .scale(pulseScale)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = 0.42f),
                                        accentColor.copy(alpha = 0.10f),
                                        Color.Transparent
                                    )
                                ),
                                shape = CircleShape
                            )
                    )
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.24f),
                        border = BorderStroke(2.dp, accentColor),
                        modifier = Modifier.size(120.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = iconVector,
                                contentDescription = localizedTitle,
                                tint = Color.White,
                                modifier = Modifier.size(62.dp)
                            )
                        }
                    }
                }

                Text(
                    text = localizedTitle,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = MaterialTheme.typography.displaySmall.fontSize * 1.15f
                    ),
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("fullscreen_alert_title")
                )

                Text(
                    text = localizedMessage,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White.copy(alpha = 0.90f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("fullscreen_alert_message")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = EchoWaveViolet,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = echoString(R.string.alert_detected_at, formattedTime),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                        }
                    }

                    if (isFlashlightActive || payload.isFlashlightActive) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = EchoWaveViolet.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, EchoWaveViolet.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FlashlightOn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = echoString(R.string.flashlight_active_badge),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Bottom action controls: Prominent Dismiss + optional Snooze
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(vertical = 18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isUrgent) AlertRed else EchoPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fullscreen_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = echoString(R.string.action_dismiss),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (payload.snoozeEnabled) {
                    OutlinedButton(
                        onClick = onSnooze,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fullscreen_snooze_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Snooze,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = echoString(R.string.action_snooze_5m),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
