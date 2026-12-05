package com.example.alert

import com.example.model.AlertPriority
import com.example.model.SoundCategory
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class FullScreenAlertPayload(
    val alertId: Long,
    val soundKey: String,
    val notificationId: Int,
    val category: SoundCategory?,
    val customSoundName: String?,
    val soundName: String,
    val alertMessage: String,
    val timestampMillis: Long,
    val priority: AlertPriority,
    val durationSeconds: Int,
    val snoozeEnabled: Boolean,
    val isFlashlightActive: Boolean,
    val isPreview: Boolean
)

sealed class AlertSessionAction {
    data class Dismiss(val soundKey: String, val notificationId: Int) : AlertSessionAction()
    data class Snooze(val soundKey: String, val notificationId: Int, val snoozeMillis: Long) : AlertSessionAction()
}

/**
 * Shared in-process bus keeping notifications, FullScreenAlertActivity,
 * AlertManager (flashlight/vibration), and ViewModel UI state synchronized.
 */
object AlertSessionBus {
    private val _activeFullScreenAlert = MutableStateFlow<FullScreenAlertPayload?>(null)
    val activeFullScreenAlert: StateFlow<FullScreenAlertPayload?> = _activeFullScreenAlert.asStateFlow()

    private val _actions = MutableSharedFlow<AlertSessionAction>(extraBufferCapacity = 8)
    val actions: SharedFlow<AlertSessionAction> = _actions.asSharedFlow()

    fun publishFullScreenAlert(payload: FullScreenAlertPayload) {
        _activeFullScreenAlert.value = payload
    }

    fun clearFullScreenAlert() {
        _activeFullScreenAlert.value = null
    }

    fun emitAction(action: AlertSessionAction) {
        if (action is AlertSessionAction.Dismiss || action is AlertSessionAction.Snooze) {
            _activeFullScreenAlert.value = null
        }
        _actions.tryEmit(action)
    }
}
