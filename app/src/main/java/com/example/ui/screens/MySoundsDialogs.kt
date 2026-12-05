package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.LiveCustomTestStatus
import com.example.data.local.CustomSoundEntity
import com.example.ui.theme.echoStatusColors
import com.example.util.echoString
import kotlin.math.roundToInt

@Composable
fun TestCustomSoundDialog(
    sound: CustomSoundEntity,
    liveTestStatus: LiveCustomTestStatus?,
    isPlayingSample: Boolean,
    onStartLiveTest: () -> Unit,
    onStopLiveTest: () -> Unit,
    onPlaySample: () -> Unit,
    onTriggerAlertPreview: () -> Unit,
    onDismiss: () -> Unit
) {
    DisposableEffect(sound.id) {
        onStartLiveTest()
        onDispose {
            onStopLiveTest()
        }
    }

    val currentPct = ((liveTestStatus?.currentSimilarity ?: 0f) * 100f).roundToInt()
    val peakPct = ((liveTestStatus?.peakSimilarity ?: 0f) * 100f).roundToInt()
    val thresholdPct = (sound.confidenceThreshold * 100f).roundToInt()
    val matched = (liveTestStatus?.matched == true) ||
        ((liveTestStatus?.peakSimilarity ?: 0f) >= sound.confidenceThreshold)

    val animatedScore by animateFloatAsState(
        targetValue = (liveTestStatus?.currentSimilarity ?: 0f).coerceIn(0f, 1f),
        label = "live_similarity"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = echoString(R.string.test_sound_title, sound.name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = echoString(R.string.test_sound_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val statusColors = echoStatusColors()
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (matched) statusColors.successContainer else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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
                                    imageVector = if (matched) Icons.Rounded.CheckCircle else Icons.Rounded.Hearing,
                                    contentDescription = null,
                                    tint = if (matched) statusColors.success else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (matched) {
                                        echoString(R.string.test_sound_matched)
                                    } else {
                                        echoString(R.string.test_sound_listening)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (matched) statusColors.success else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "$currentPct%",
                                style = MaterialTheme.typography.titleLarge,
                                color = if (matched) statusColors.success else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LinearProgressIndicator(
                            progress = { animatedScore },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (matched) statusColors.success else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surface
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = echoString(R.string.test_sound_best_match, peakPct),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = echoString(R.string.test_sound_target, thresholdPct),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onPlaySample,
                        enabled = !isPlayingSample,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_dialog_play_sample")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPlayingSample) {
                                echoString(R.string.action_playing)
                            } else {
                                echoString(R.string.action_play_saved_sound)
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = onTriggerAlertPreview,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_dialog_trigger_alert")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(echoString(R.string.action_preview_alert))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("close_test_custom_sound_button")
            ) {
                Text(echoString(R.string.action_done))
            }
        }
    )
}
