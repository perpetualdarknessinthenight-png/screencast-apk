package com.example.integration

import com.example.model.ConnectionState
import com.example.model.DeviceInfo
import com.example.model.RemoteCommand
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class HubExternalAction {
    data class ToggleBatterySaver(val enabled: Boolean) : HubExternalAction()
    data class ToggleAudio(val enabled: Boolean) : HubExternalAction()
    data object Disconnect : HubExternalAction()
    data object OpenRemote : HubExternalAction()
    data class SendMedia(val action: String) : HubExternalAction()
}

data class LiveSessionSummary(
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val deviceName: String? = null,
    val isSystemCast: Boolean = false,
    val isSocketActive: Boolean = false,
    val batterySaverEnabled: Boolean = false,
    val audioEnabled: Boolean = true,
    val pingMs: Long? = null,
    val resolutionLabel: String? = null,
    val refreshRateHz: Float? = null
) {
    val isActive: Boolean
        get() = connectionState == ConnectionState.CONNECTED ||
            connectionState == ConnectionState.HOSTING ||
            connectionState == ConnectionState.CONNECTING ||
            connectionState == ConnectionState.RECONNECTING

    val targetLabel: String
        get() = deviceName?.takeIf { it.isNotBlank() } ?: "ScreenCast"

    val fpsLabel: String
        get() = when {
            isSystemCast && (refreshRateHz ?: 0f) > 0f -> "${refreshRateHz?.toInt()} Hz"
            batterySaverEnabled -> "30 fps"
            else -> "60 fps"
        }

    val bitrateLabel: String
        get() = if (batterySaverEnabled) "4 Mbps" else "10 Mbps"
}

/**
 * Lightweight singleton bridge connecting ViewModel state with background Android
 * system surfaces (Xiaomi Smart Hub ControlsProviderService, HyperOS Super Island
 * notifications, and MediaSession callbacks).
 */
object StreamSyncHubBridge {
    private val _session = MutableStateFlow(LiveSessionSummary())
    val session: StateFlow<LiveSessionSummary> = _session.asStateFlow()

    private val _actions = MutableSharedFlow<HubExternalAction>(extraBufferCapacity = 16)
    val actions: SharedFlow<HubExternalAction> = _actions.asSharedFlow()

    fun publishSession(
        connectionState: ConnectionState,
        device: DeviceInfo?,
        isSocketActive: Boolean,
        batterySaverEnabled: Boolean,
        audioEnabled: Boolean,
        pingMs: Long?
    ) {
        _session.value = LiveSessionSummary(
            connectionState = connectionState,
            deviceName = device?.name,
            isSystemCast = device?.isSystemCast == true,
            isSocketActive = isSocketActive,
            batterySaverEnabled = batterySaverEnabled,
            audioEnabled = audioEnabled,
            pingMs = pingMs,
            resolutionLabel = device?.resolutionLabel,
            refreshRateHz = device?.refreshRateHz
        )
    }

    fun emitAction(action: HubExternalAction) {
        _actions.tryEmit(action)
    }

    fun toRemoteCommand(mediaAction: String): RemoteCommand =
        RemoteCommand.MediaAction(mediaAction)

    const val PREFS_NAME = "streamsync_prefs"
    const val KEY_BATTERY_SAVER = "battery_saver"
    const val KEY_AUDIO_ENABLED = "audio_enabled"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val TAB_REMOTE = "REMOTE"
    const val TAB_HOME = "HOME"
    const val TAB_SETTINGS = "SETTINGS"
}
