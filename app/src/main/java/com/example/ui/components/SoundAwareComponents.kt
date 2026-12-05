package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.audio.ActiveAlert
import com.example.audio.ListeningState
import com.example.model.SoundCategory
import com.example.ui.theme.ActiveTeal
import com.example.ui.theme.CairoArabicFontFamily
import com.example.ui.theme.EchoObsidian
import com.example.ui.theme.EchoWaveViolet
import com.example.ui.theme.PoppinsFontFamily
import com.example.util.LocalEchoLocale
import com.example.util.LocaleHelper
import com.example.util.echoString
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ECHO_LOGO_ASPECT_RATIO = 540f / 492f

/**
 * Displays the official Echo logo untouched inside a crisp rounded obsidian badge,
 * preserving its exact aspect ratio and full visibility without cropping.
 */
@Composable
fun EchoLogoMark(
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        color = EchoObsidian,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        shadowElevation = 2.dp
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding((size * 0.12f).coerceAtLeast(4.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.echo_logo_tight),
                contentDescription = echoString(R.string.app_name),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ECHO_LOGO_ASPECT_RATIO)
            )
        }
    }
}

/**
 * Complete Echo brand lockup combining the untouched official ear + purple waves artwork
 * with the crisp "Echo" wordmark on pure #000000 black background.
 */
@Composable
fun EchoBrandLockup(
    logoWidth: Dp,
    wordmarkSize: TextUnit,
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        Image(
            painter = painterResource(id = R.drawable.echo_logo_tight),
            contentDescription = echoString(R.string.app_name),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .width(logoWidth)
                .aspectRatio(ECHO_LOGO_ASPECT_RATIO)
        )

        Text(
            text = echoString(R.string.app_name),
            fontFamily = PoppinsFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = wordmarkSize,
            lineHeight = wordmarkSize * 1.15f,
            letterSpacing = 0.4.sp,
            color = Color.White,
            maxLines = 1
        )
    }
}

/**
 * Two-stage ~3-second branded splash screen:
 * - Stage 1 (0.0s - 1.0s): Complete Echo logo (ear + purple waves + "Echo" wordmark) centered cleanly.
 * - Stage 2 (1.0s - 3.0s): Complete logo glides smoothly downward and scales subtly smaller while
 *   the official Echo slogan fades cleanly into the exact screen center before revealing Home.
 */
@Composable
fun EchoSplashScreen(
    onFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val echoLocale = LocalEchoLocale.current
    val density = LocalDensity.current

    val entranceAlpha = remember { Animatable(0f) }
    val stageTwoProgress = remember { Animatable(0f) }
    val sloganAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        entranceAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
        )
        delay(750L) // Stage 1 ends at ~1.0s

        coroutineScope {
            launch {
                stageTwoProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(200L) // Begins fading slogan around ~1.2s
                sloganAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
                )
            }
        }

        delay(1100L) // Hold centered slogan & anchored logo cleanly until ~3.0s total
        onFinished()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(EchoObsidian)
            .safeDrawingPadding()
            .testTag("echo_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        val minDim = minOf(maxWidth, maxHeight)
        val isCompactHeight = maxHeight < 430.dp
        val logoWidth = (minDim * 0.34f).coerceIn(96.dp, 184.dp)
        val wordmarkSize = if (isCompactHeight) 25.sp else 34.sp
        val bottomClearance = (maxHeight * 0.14f).coerceIn(50.dp, 92.dp)
        val targetDownwardShiftPx = with(density) {
            (maxHeight / 2f - bottomClearance).coerceAtLeast(64.dp).toPx()
        }

        val currentProgress = stageTwoProgress.value
        val logoScale = lerp(1f, 0.68f, currentProgress)
        val logoTranslationY = lerp(0f, targetDownwardShiftPx, currentProgress)
        val currentSloganAlpha = sloganAlpha.value
        val sloganTranslationY = with(density) { ((1f - currentSloganAlpha) * 8.dp.toPx()) }

        // Subtle atmospheric purple glow behind center slogan in Stage 2 (kept clear of #000000 logo area)
        if (currentSloganAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .graphicsLayer { alpha = currentSloganAlpha }
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                EchoWaveViolet.copy(alpha = 0.12f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Centered Stage 2 Official Slogan
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .graphicsLayer {
                    alpha = currentSloganAlpha
                    translationY = sloganTranslationY
                }
                .testTag("echo_splash_slogan")
        ) {
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(EchoWaveViolet.copy(alpha = 0.85f))
            )

            Text(
                text = echoString(R.string.app_slogan),
                fontFamily = if (echoLocale.language.isRtl) CairoArabicFontFamily else PoppinsFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (isCompactHeight) 20.sp else 24.sp,
                lineHeight = if (isCompactHeight) 28.sp else 34.sp,
                color = Color(0xFFF4F1FF),
                textAlign = TextAlign.Center
            )
        }

        // Stage 1 centered complete logo -> glides smoothly downward to bottom portion in Stage 2
        EchoBrandLockup(
            logoWidth = logoWidth,
            wordmarkSize = wordmarkSize,
            spacing = if (isCompactHeight) 8.dp else 12.dp,
            modifier = Modifier
                .graphicsLayer {
                    alpha = entranceAlpha.value
                    scaleX = logoScale
                    scaleY = logoScale
                    translationY = logoTranslationY
                }
                .testTag("echo_splash_logo_lockup")
        )
    }
}

@Composable
fun EchoListeningVisualizer(
    listeningState: ListeningState,
    audioLevel: Float,
    modifier: Modifier = Modifier
) {
    val isListening = listeningState is ListeningState.Listening
    val isPreparing = listeningState is ListeningState.Preparing
    val isError = listeningState is ListeningState.Error

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val errorColor = MaterialTheme.colorScheme.error
    val waveAccent = EchoWaveViolet

    val smoothedLevel by animateFloatAsState(
        targetValue = if (isListening) audioLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "echo_audio_level"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "echo_wave_pulse")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val breatheScale by infiniteTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val statusDescription = when (listeningState) {
        is ListeningState.Listening -> echoString(R.string.status_listening_desc)
        is ListeningState.Preparing -> echoString(R.string.status_initializing_desc)
        is ListeningState.Error -> echoString(R.string.status_attention_needed)
        is ListeningState.Idle -> echoString(R.string.status_idle_desc)
    }

    Box(
        modifier = modifier
            .size(188.dp)
            .semantics { contentDescription = statusDescription },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f
            val coreRadius = maxRadius * 0.50f

            if (isListening) {
                for (i in 0..2) {
                    val phase = (pulsePhase + i * 0.33f) % 1f
                    val radius = coreRadius + (maxRadius - coreRadius) * phase + (smoothedLevel * 10f)
                    val alpha = (1f - phase) * (0.28f + smoothedLevel * 0.32f)
                    drawCircle(
                        color = waveAccent.copy(alpha = alpha.coerceIn(0f, 0.6f)),
                        radius = radius.coerceAtMost(maxRadius),
                        center = center,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }

                val haloRadius = coreRadius * (1.06f + smoothedLevel * 0.28f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.24f + smoothedLevel * 0.20f),
                            ActiveTeal.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = haloRadius * 1.15f
                    ),
                    radius = haloRadius.coerceAtMost(maxRadius),
                    center = center
                )
            } else {
                val ringBase = if (isError) errorColor else primaryColor
                drawCircle(
                    color = ringBase.copy(alpha = 0.07f),
                    radius = maxRadius * 0.86f,
                    center = center
                )
                drawCircle(
                    color = ringBase.copy(alpha = 0.12f),
                    radius = maxRadius * 0.68f,
                    center = center
                )
            }
        }

        val coreSize = if (isListening) {
            (98.dp * (breatheScale + smoothedLevel * 0.05f)).coerceAtMost(112.dp)
        } else {
            98.dp
        }

        Surface(
            modifier = Modifier.size(coreSize),
            shape = CircleShape,
            color = when {
                isError -> MaterialTheme.colorScheme.errorContainer
                isListening -> primaryColor
                else -> primaryContainer
            },
            shadowElevation = if (isListening) 8.dp else 1.dp
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = if (isListening) {
                            Brush.linearGradient(listOf(primaryColor, waveAccent))
                        } else {
                            val flat = if (isError) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                primaryContainer
                            }
                            Brush.linearGradient(listOf(flat, flat))
                        }
                    )
            ) {
                when {
                    isPreparing -> CircularProgressIndicator(
                        modifier = Modifier.size(38.dp),
                        color = primaryColor,
                        strokeWidth = 3.5.dp
                    )
                    isError -> Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = errorColor,
                        modifier = Modifier.size(44.dp)
                    )
                    isListening -> Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.MicOff,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ActiveAlertBanner(
    alert: ActiveAlert?,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isFlashlightActive: Boolean = false,
    onSnooze: (() -> Unit)? = null,
    onStopFlashlight: (() -> Unit)? = null
) {
    val echoLocale = LocalEchoLocale.current

    AnimatedVisibility(
        visible = alert != null,
        enter = fadeIn(tween(220)) + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(tween(180)) + shrinkVertically(),
        modifier = modifier
    ) {
        if (alert != null) {
            val containerColor = if (alert.isHighPriority) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            }
            val contentColor = if (alert.isHighPriority) {
                MaterialTheme.colorScheme.onError
            } else {
                MaterialTheme.colorScheme.onPrimary
            }
            val alertIcon = alert.category?.icon ?: Icons.Rounded.GraphicEq
            val soundTitle = alert.category?.let { echoString(it.detectedBannerMessageRes) }
                ?: echoString(R.string.alert_custom_detected_exclamation, alert.customSoundName.orEmpty())
            val alertBody = alert.category?.let { echoString(it.alertMessageRes) }
                ?: echoString(R.string.alert_custom_message, alert.customSoundName.orEmpty())
            val timeFormatted = LocaleHelper.formatTimeOnly(alert.timestampMillis, echoLocale.language)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onExpand)
                    .testTag("active_alert_banner"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = containerColor,
                    contentColor = contentColor
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = contentColor.copy(alpha = 0.20f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = alertIcon,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (alert.isHighPriority) {
                                            Icons.Rounded.PriorityHigh
                                        } else {
                                            Icons.Rounded.NotificationsActive
                                        },
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (alert.isHighPriority) {
                                            echoString(R.string.alert_urgent_badge)
                                        } else {
                                            echoString(R.string.alert_detected_badge)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = contentColor.copy(alpha = 0.92f),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = soundTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = contentColor,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("dismiss_alert_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = echoString(R.string.action_dismiss),
                                tint = contentColor
                            )
                        }
                    }

                    Text(
                        text = alertBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor
                    )

                    if (isFlashlightActive && onStopFlashlight != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = contentColor.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onStopFlashlight)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FlashlightOn,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = echoString(R.string.flashlight_active_badge),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = contentColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = echoString(R.string.action_stop_flash),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = contentColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = contentColor.copy(alpha = 0.9f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = echoString(R.string.alert_detected_at, timeFormatted),
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor.copy(alpha = 0.92f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (alert.snoozeEnabled && onSnooze != null) {
                                OutlinedButton(
                                    onClick = onSnooze,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, contentColor.copy(alpha = 0.65f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.testTag("snooze_alert_banner_button")
                                ) {
                                    Text(
                                        text = echoString(R.string.action_snooze_5m),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = contentColor
                                    )
                                }
                            }

                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = contentColor,
                                    contentColor = containerColor
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("dismiss_alert_button")
                            ) {
                                Text(
                                    text = echoString(R.string.action_dismiss),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * High-contrast, unmistakable full-focus Sound Alert modal for maximum accessibility.
 */
@Composable
fun FullSoundAlertDialog(
    alert: ActiveAlert,
    onDismiss: () -> Unit,
    isFlashlightActive: Boolean = false,
    onSnooze: (() -> Unit)? = null,
    onStopFlashlight: (() -> Unit)? = null
) {
    val echoLocale = LocalEchoLocale.current
    val containerColor = if (alert.isHighPriority) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val contentColor = if (alert.isHighPriority) {
        MaterialTheme.colorScheme.onError
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    val alertIcon = alert.category?.icon ?: Icons.Rounded.GraphicEq
    val soundTitle = alert.category?.let { echoString(it.alertTitleRes) }
        ?: alert.customSoundName.orEmpty()
    val alertHeadline = alert.category?.let { echoString(it.detectedBannerMessageRes) }
        ?: echoString(R.string.alert_custom_detected_exclamation, alert.customSoundName.orEmpty())
    val alertBody = alert.category?.let { echoString(it.alertMessageRes) }
        ?: echoString(R.string.alert_custom_message, alert.customSoundName.orEmpty())
    val timeFormatted = LocaleHelper.formatTimeOnly(alert.timestampMillis, echoLocale.language)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("full_sound_alert_dialog"),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = containerColor,
                contentColor = contentColor
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EchoLogoMark(size = 38.dp, cornerRadius = 11.dp)

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = contentColor.copy(alpha = 0.18f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (alert.isHighPriority) {
                                    Icons.Rounded.PriorityHigh
                                } else {
                                    Icons.Rounded.NotificationsActive
                                },
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (alert.isHighPriority) {
                                    echoString(R.string.alert_urgent_badge)
                                } else {
                                    echoString(R.string.alert_detected_badge)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = contentColor
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = contentColor.copy(alpha = 0.22f),
                    modifier = Modifier.size(92.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = alertIcon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }

                Text(
                    text = soundTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = contentColor,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = alertHeadline,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = alertBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )

                if (isFlashlightActive && onStopFlashlight != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = contentColor.copy(alpha = 0.18f),
                        modifier = Modifier.clickable(onClick = onStopFlashlight)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FlashlightOff,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${echoString(R.string.flashlight_active_badge)} • ${echoString(R.string.action_stop_flash)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = contentColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = contentColor.copy(alpha = 0.15f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = echoString(R.string.alert_detected_at, timeFormatted),
                            style = MaterialTheme.typography.titleSmall,
                            color = contentColor
                        )
                        Text(
                            text = "•",
                            color = contentColor.copy(alpha = 0.7f)
                        )
                        Text(
                            text = if (alert.isCustom) {
                                echoString(R.string.badge_custom)
                            } else {
                                echoString(R.string.badge_predefined)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = contentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = contentColor,
                        contentColor = containerColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("full_alert_dismiss_button")
                ) {
                    Text(
                        text = echoString(R.string.action_dismiss),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (alert.snoozeEnabled && onSnooze != null) {
                    OutlinedButton(
                        onClick = onSnooze,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.3.dp, contentColor.copy(alpha = 0.75f)),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("full_alert_snooze_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Snooze,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = echoString(R.string.action_snooze_5m),
                            style = MaterialTheme.typography.titleSmall,
                            color = contentColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryIconBadge(
    category: SoundCategory,
    size: Dp = 46.dp,
    iconSize: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(14.dp),
        color = category.accentColor.copy(alpha = 0.13f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = category.icon,
                contentDescription = echoString(category.nameRes),
                tint = category.accentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun CustomSoundIconBadge(
    contentDescription: String,
    size: Dp = 46.dp,
    iconSize: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun SoundTypePill(
    isCustom: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (isCustom) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
    ) {
        Text(
            text = if (isCustom) {
                echoString(R.string.badge_custom)
            } else {
                echoString(R.string.badge_predefined)
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (isCustom) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
