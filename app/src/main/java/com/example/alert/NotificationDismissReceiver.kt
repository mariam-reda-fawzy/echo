package com.example.alert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.SoundAwareApplication
import com.example.model.SoundAlertConfig

class NotificationDismissReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val soundKey = intent.getStringExtra(EXTRA_SOUND_KEY).orEmpty()
        val app = context.applicationContext as? SoundAwareApplication

        when (intent.action) {
            ACTION_DISMISS_ALERT -> {
                if (notificationId != -1) {
                    NotificationManagerCompat.from(context).cancel(notificationId)
                }
                app?.alertManager?.stopAllAlertEffects(if (notificationId != -1) notificationId else null)
                AlertSessionBus.emitAction(
                    AlertSessionAction.Dismiss(soundKey = soundKey, notificationId = notificationId)
                )
            }

            ACTION_SNOOZE_ALERT -> {
                if (notificationId != -1) {
                    NotificationManagerCompat.from(context).cancel(notificationId)
                }
                app?.alertManager?.stopAllAlertEffects(if (notificationId != -1) notificationId else null)
                AlertSessionBus.emitAction(
                    AlertSessionAction.Snooze(
                        soundKey = soundKey,
                        notificationId = notificationId,
                        snoozeMillis = SoundAlertConfig.SNOOZE_DURATION_MILLIS
                    )
                )
            }
        }
    }

    companion object {
        const val ACTION_DISMISS_ALERT = "com.example.action.DISMISS_SOUND_ALERT"
        const val ACTION_SNOOZE_ALERT = "com.example.action.SNOOZE_SOUND_ALERT"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_SOUND_KEY = "extra_sound_key"
    }
}
