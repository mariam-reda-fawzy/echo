package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.ActiveAlert
import com.example.audio.ListeningState
import com.example.model.SoundCategory
import com.example.ui.theme.ActiveTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SoundAwareBrandHeader(
    activeCategoryCount: Int,
    totalCategoryCount: Int,
    onBadgeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 2.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_soundaware_logo_1796408179481),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "On-Device AI Accessibility",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Surface(
            onClick = onBadgeClick,
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.testTag("active_sounds_badge")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$activeCategoryCount/$totalCategoryCount Active",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun AcousticListeningOrb(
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
    val activeAccent = ActiveTeal

    val smoothedLevel by animateFloatAsState(
        targetValue = if (isListening) audioLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "audio_level"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_phase"
    )
    val breatheScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe_scale"
    )

    val statusDescription = when (listeningState) {
        is ListeningState.Listening -> "Microphone actively listening for environmental sounds"
        is ListeningState.Preparing -> "Preparing on-device YAMNet AI model"
        is ListeningState.Error -> "Listening stopped due to an error"
        is ListeningState.Idle -> "Microphone is idle and ready to listen"
    }

    Box(
        modifier = modifier
            .size(208.dp)
            .semantics { contentDescription = statusDescription },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f
            val coreRadius = maxRadius * 0.50f

            if (isListening) {
                // Two expanding continuous acoustic rings modulated by live microphone RMS
                for (i in 0..2) {
                    val phase = (pulsePhase + i * 0.33f) % 1f
                    val radius = coreRadius + (maxRadius - coreRadius) * phase + (smoothedLevel * 12f)
                    val alpha = (1f - phase) * (0.30f + smoothedLevel * 0.35f)
                    drawCircle(
                        color = primaryColor.copy(alpha = alpha.coerceIn(0f, 0.65f)),
                        radius = radius.coerceAtMost(maxRadius),
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                }

                // Live energy halo right outside the core medallion
                val energyRadius = coreRadius * (1.06f + smoothedLevel * 0.30f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.28f + smoothedLevel * 0.22f),
                            activeAccent.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = energyRadius * 1.15f
                    ),
                    radius = energyRadius.coerceAtMost(maxRadius),
                    center = center
                )
            } else {
                // Calm concentric resting rings
                drawCircle(
                    color = (if (isError) errorColor else primaryColor).copy(alpha = 0.08f),
                    radius = maxRadius * 0.88f,
                    center = center
                )
                drawCircle(
                    color = (if (isError) errorColor else primaryColor).copy(alpha = 0.14f),
                    radius = maxRadius * 0.70f,
                    center = center
                )
            }
        }

        // Core tactile medallion
        val coreSize = if (isListening) (108.dp * (breatheScale + smoothedLevel * 0.06f)) else 108.dp
        Surface(
            modifier = Modifier.size(coreSize.coerceAtMost(122.dp)),
            shape = CircleShape,
            color = when {
                isError -> MaterialTheme.colorScheme.errorContainer
                isListening -> primaryColor
                else -> primaryContainer
            },
            shadowElevation = if (isListening) 10.dp else 2.dp
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = if (isListening) {
                            Brush.linearGradient(
                                colors = listOf(
                                    primaryColor,
                                    Color(0xFF704CE0)
                                )
                            )
                        } else {
                            Brush.linearGradient(
                                colors = listOf(
                                    if (isError) MaterialTheme.colorScheme.errorContainer else primaryContainer,
                                    if (isError) MaterialTheme.colorScheme.errorContainer else primaryContainer
                                )
                            )
                        }
                    )
            ) {
                when {
                    isPreparing -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(40.dp),
                            color = primaryColor,
                            strokeWidth = 3.5.dp
                        )
                    }
                    isError -> {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = errorColor,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                    isListening -> {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.MicNone,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveAlertBanner(
    alert: ActiveAlert?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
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

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("active_alert_banner"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = containerColor,
                    contentColor = contentColor
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = contentColor.copy(alpha = 0.20f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = alertIcon,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = alert.alertTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = contentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${formatTimeOnly(alert.timestampMillis)} • ${(alert.confidence * 100).toInt()}% match",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = contentColor.copy(alpha = 0.88f)
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("dismiss_alert_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_dismiss),
                                tint = contentColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = alert.alertMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = alert.sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = contentColor,
                                contentColor = containerColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("dismiss_alert_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_dismiss),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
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
                contentDescription = category.displayName,
                tint = category.accentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun CustomSoundIconBadge(
    contentDescription: String = "Custom sound",
    size: Dp = 46.dp,
    iconSize: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer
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

fun formatDateTime(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("MMM d, yyyy • h:mm:ss a", Locale.getDefault())
    return formatter.format(Date(timestampMillis))
}

fun formatTimeOnly(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("h:mm:ss a", Locale.getDefault())
    return formatter.format(Date(timestampMillis))
}
