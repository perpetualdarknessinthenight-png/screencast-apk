package com.example.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.controls.Control
import android.service.controls.ControlsProviderService
import android.service.controls.DeviceTypes
import android.service.controls.actions.BooleanAction
import android.service.controls.actions.ControlAction
import android.service.controls.templates.ControlButton
import android.service.controls.templates.StatelessTemplate
import android.service.controls.templates.ToggleTemplate
import androidx.annotation.RequiresApi
import com.example.MainActivity
import com.example.integration.HubExternalAction
import com.example.integration.StreamSyncHubBridge
import java.util.concurrent.Flow
import java.util.function.Consumer

/**
 * Exposes ScreenCast controls to Android Device Controls and Xiaomi Smart Hub
 * (HyperOS Control Center). Allows toggling Battery Saver, Audio, disconnecting,
 * launching the Remote Pad, and opening Cast OS right from the system hub.
 */
@RequiresApi(Build.VERSION_CODES.R)
class StreamSyncControlsService : ControlsProviderService() {

    override fun createPublisherForAllAvailable(): Flow.Publisher<Control> {
        return Flow.Publisher { subscriber ->
            val allControls = buildAvailableControls()
            allControls.forEach { subscriber.onNext(it) }
            subscriber.onComplete()
        }
    }

    override fun createPublisherFor(controlIds: MutableList<String>): Flow.Publisher<Control> {
        return Flow.Publisher { subscriber ->
            controlIds.forEach { id ->
                buildStatefulControl(id)?.let { subscriber.onNext(it) }
            }
            subscriber.onComplete()
        }
    }

    override fun performControlAction(
        controlId: String,
        action: ControlAction,
        consumer: Consumer<Int>
    ) {
        val prefs = getSharedPreferences(StreamSyncHubBridge.PREFS_NAME, Context.MODE_PRIVATE)
        when (controlId) {
            ID_BATTERY_SAVER -> {
                if (action is BooleanAction) {
                    prefs.edit().putBoolean(StreamSyncHubBridge.KEY_BATTERY_SAVER, action.newState).apply()
                    StreamSyncHubBridge.emitAction(HubExternalAction.ToggleBatterySaver(action.newState))
                    consumer.accept(ControlAction.RESPONSE_OK)
                } else {
                    consumer.accept(ControlAction.RESPONSE_FAIL)
                }
            }
            ID_AUDIO -> {
                if (action is BooleanAction) {
                    prefs.edit().putBoolean(StreamSyncHubBridge.KEY_AUDIO_ENABLED, action.newState).apply()
                    StreamSyncHubBridge.emitAction(HubExternalAction.ToggleAudio(action.newState))
                    consumer.accept(ControlAction.RESPONSE_OK)
                } else {
                    consumer.accept(ControlAction.RESPONSE_FAIL)
                }
            }
            ID_SESSION -> {
                if (action is BooleanAction && !action.newState) {
                    StreamSyncHubBridge.emitAction(HubExternalAction.Disconnect)
                    consumer.accept(ControlAction.RESPONSE_OK)
                } else {
                    launchAppTab(StreamSyncHubBridge.TAB_HOME)
                    consumer.accept(ControlAction.RESPONSE_OK)
                }
            }
            ID_REMOTE_PAD -> {
                launchAppTab(StreamSyncHubBridge.TAB_REMOTE)
                consumer.accept(ControlAction.RESPONSE_OK)
            }
            ID_CAST_OS -> {
                openCastOsSettings()
                consumer.accept(ControlAction.RESPONSE_OK)
            }
            else -> consumer.accept(ControlAction.RESPONSE_UNKNOWN)
        }
    }

    private fun buildAvailableControls(): List<Control> {
        return listOf(
            Control.StatelessBuilder(ID_SESSION, appPendingIntent(StreamSyncHubBridge.TAB_HOME, 100))
                .setTitle("Sesión ScreenCast")
                .setSubtitle("Cast OS / TCP")
                .setStructure(STRUCTURE_NAME)
                .setDeviceType(DeviceTypes.TYPE_TV)
                .build(),
            Control.StatelessBuilder(ID_BATTERY_SAVER, appPendingIntent(StreamSyncHubBridge.TAB_SETTINGS, 101))
                .setTitle("Modo ECO batería")
                .setSubtitle("30 fps / 4 Mbps")
                .setStructure(STRUCTURE_NAME)
                .setDeviceType(DeviceTypes.TYPE_SWITCH)
                .build(),
            Control.StatelessBuilder(ID_AUDIO, appPendingIntent(StreamSyncHubBridge.TAB_SETTINGS, 102))
                .setTitle("Audio remoto")
                .setSubtitle("Transmisión de sonido")
                .setStructure(STRUCTURE_NAME)
                .setDeviceType(DeviceTypes.TYPE_SWITCH)
                .build(),
            Control.StatelessBuilder(ID_REMOTE_PAD, appPendingIntent(StreamSyncHubBridge.TAB_REMOTE, 103))
                .setTitle("Control remoto")
                .setSubtitle("Trackpad y teclado")
                .setStructure(STRUCTURE_NAME)
                .setDeviceType(DeviceTypes.TYPE_REMOTE_CONTROL)
                .build(),
            Control.StatelessBuilder(ID_CAST_OS, castOsPendingIntent())
                .setTitle("Cast OS")
                .setSubtitle("Proyección inalámbrica")
                .setStructure(STRUCTURE_NAME)
                .setDeviceType(DeviceTypes.TYPE_TV)
                .build()
        )
    }

    private fun buildStatefulControl(id: String): Control? {
        val prefs = getSharedPreferences(StreamSyncHubBridge.PREFS_NAME, Context.MODE_PRIVATE)
        val live = StreamSyncHubBridge.session.value
        val batterySaver = prefs.getBoolean(StreamSyncHubBridge.KEY_BATTERY_SAVER, live.batterySaverEnabled)
        val audioEnabled = prefs.getBoolean(StreamSyncHubBridge.KEY_AUDIO_ENABLED, live.audioEnabled)

        return when (id) {
            ID_SESSION -> {
                val active = live.isActive
                val statusText = when {
                    active && live.isSystemCast -> "Cast OS · ${live.targetLabel}"
                    active -> "Conectado · ${live.targetLabel}"
                    else -> "En espera"
                }
                Control.StatefulBuilder(ID_SESSION, appPendingIntent(StreamSyncHubBridge.TAB_HOME, 100))
                    .setTitle("Sesión ScreenCast")
                    .setSubtitle("${live.fpsLabel} / ${live.bitrateLabel}")
                    .setStructure(STRUCTURE_NAME)
                    .setDeviceType(DeviceTypes.TYPE_TV)
                    .setStatus(Control.STATUS_OK)
                    .setStatusText(statusText)
                    .setControlTemplate(
                        ToggleTemplate(
                            ID_SESSION,
                            ControlButton(active, "Alternar sesión")
                        )
                    )
                    .build()
            }
            ID_BATTERY_SAVER -> {
                Control.StatefulBuilder(ID_BATTERY_SAVER, appPendingIntent(StreamSyncHubBridge.TAB_SETTINGS, 101))
                    .setTitle("Modo ECO batería")
                    .setSubtitle(if (batterySaver) "30 fps / 4 Mbps" else "60 fps / 10 Mbps")
                    .setStructure(STRUCTURE_NAME)
                    .setDeviceType(DeviceTypes.TYPE_SWITCH)
                    .setStatus(Control.STATUS_OK)
                    .setStatusText(if (batterySaver) "Activo" else "Desactivado")
                    .setControlTemplate(
                        ToggleTemplate(
                            ID_BATTERY_SAVER,
                            ControlButton(batterySaver, "Alternar ahorro de batería")
                        )
                    )
                    .build()
            }
            ID_AUDIO -> {
                Control.StatefulBuilder(ID_AUDIO, appPendingIntent(StreamSyncHubBridge.TAB_SETTINGS, 102))
                    .setTitle("Audio remoto")
                    .setSubtitle("Transmisión de sonido")
                    .setStructure(STRUCTURE_NAME)
                    .setDeviceType(DeviceTypes.TYPE_SWITCH)
                    .setStatus(Control.STATUS_OK)
                    .setStatusText(if (audioEnabled) "Activo" else "Silenciado")
                    .setControlTemplate(
                        ToggleTemplate(
                            ID_AUDIO,
                            ControlButton(audioEnabled, "Alternar audio")
                        )
                    )
                    .build()
            }
            ID_REMOTE_PAD -> {
                Control.StatefulBuilder(ID_REMOTE_PAD, appPendingIntent(StreamSyncHubBridge.TAB_REMOTE, 103))
                    .setTitle("Control remoto")
                    .setSubtitle("Trackpad y teclado")
                    .setStructure(STRUCTURE_NAME)
                    .setDeviceType(DeviceTypes.TYPE_REMOTE_CONTROL)
                    .setStatus(Control.STATUS_OK)
                    .setStatusText("Abrir panel")
                    .setControlTemplate(StatelessTemplate(ID_REMOTE_PAD))
                    .build()
            }
            ID_CAST_OS -> {
                Control.StatefulBuilder(ID_CAST_OS, castOsPendingIntent())
                    .setTitle("Cast OS")
                    .setSubtitle("Proyección inalámbrica")
                    .setStructure(STRUCTURE_NAME)
                    .setDeviceType(DeviceTypes.TYPE_TV)
                    .setStatus(Control.STATUS_OK)
                    .setStatusText(if (live.isSystemCast && live.isActive) live.targetLabel else "Abrir ajustes")
                    .setControlTemplate(StatelessTemplate(ID_CAST_OS))
                    .build()
            }
            else -> null
        }
    }

    private fun appPendingIntent(tab: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(StreamSyncHubBridge.EXTRA_OPEN_TAB, tab)
        }
        return PendingIntent.getActivity(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun castOsPendingIntent(): PendingIntent {
        val intent = Intent(Settings.ACTION_CAST_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            this,
            104,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun launchAppTab(tab: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(StreamSyncHubBridge.EXTRA_OPEN_TAB, tab)
        }
        startActivity(intent)
    }

    private fun openCastOsSettings() {
        try {
            startActivity(Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            try {
                startActivity(Intent("android.settings.WIFI_DISPLAY_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                launchAppTab(StreamSyncHubBridge.TAB_HOME)
            }
        }
    }

    companion object {
        private const val STRUCTURE_NAME = "Xiaomi Smart Hub"
        const val ID_SESSION = "streamsync_session"
        const val ID_BATTERY_SAVER = "streamsync_battery_saver"
        const val ID_AUDIO = "streamsync_audio"
        const val ID_REMOTE_PAD = "streamsync_remote_pad"
        const val ID_CAST_OS = "streamsync_cast_os"
    }
}
