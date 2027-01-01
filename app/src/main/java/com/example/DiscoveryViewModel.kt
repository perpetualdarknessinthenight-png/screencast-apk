package com.example

import android.app.Application
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.integration.HubExternalAction
import com.example.integration.HyperOsCapabilities
import com.example.integration.HyperOsIslandHelper
import com.example.integration.LiveSessionSummary
import com.example.integration.StreamSyncHubBridge
import com.example.model.AppMode
import com.example.model.CommandDirection
import com.example.model.ConnectionState
import com.example.model.DeviceInfo
import com.example.model.DeviceType
import com.example.model.NavTab
import com.example.model.RemoteCommand
import com.example.model.RemoteCursorState
import com.example.model.RemoteEventLog
import com.example.network.RemoteControlTransport
import com.example.network.SystemAudioStreamer
import com.example.network.SystemCastMonitor
import com.example.network.SystemCastSnapshot
import com.example.service.StreamSyncAccessibilityService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DiscoveryViewModel(application: Application) : AndroidViewModel(application) {
    private val nsdManager = application.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val _appMode = MutableStateFlow(AppMode.SENDER)
    val appMode: StateFlow<AppMode> = _appMode.asStateFlow()

    private val _currentTab = MutableStateFlow(NavTab.HOME)
    val currentTab: StateFlow<NavTab> = _currentTab.asStateFlow()

    private val _devices = MutableStateFlow<List<DeviceInfo>>(emptyList())
    val devices: StateFlow<List<DeviceInfo>> = _devices.asStateFlow()

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _connectedDevice = MutableStateFlow<DeviceInfo?>(null)
    val connectedDevice: StateFlow<DeviceInfo?> = _connectedDevice.asStateFlow()

    private val _hostInfo = MutableStateFlow<DeviceInfo?>(null)
    val hostInfo: StateFlow<DeviceInfo?> = _hostInfo.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _measuredPingMs = MutableStateFlow<Long?>(null)
    val measuredPingMs: StateFlow<Long?> = _measuredPingMs.asStateFlow()

    private val _showManualDialog = MutableStateFlow(false)
    val showManualDialog: StateFlow<Boolean> = _showManualDialog.asStateFlow()

    // Transmission & app preferences (persisted locally with SharedPreferences)
    private val _audioEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUDIO_ENABLED, true))
    val audioEnabled: StateFlow<Boolean> = _audioEnabled.asStateFlow()

    private val _audioSyncOffsetMs = MutableStateFlow(prefs.getFloat(KEY_AUDIO_OFFSET, 0f))
    val audioSyncOffsetMs: StateFlow<Float> = _audioSyncOffsetMs.asStateFlow()

    private val _batterySaverEnabled = MutableStateFlow(prefs.getBoolean(KEY_BATTERY_SAVER, false))
    val batterySaverEnabled: StateFlow<Boolean> = _batterySaverEnabled.asStateFlow()

    private val _darkThemeEnabled = MutableStateFlow(prefs.getBoolean(KEY_DARK_THEME, true))
    val darkThemeEnabled: StateFlow<Boolean> = _darkThemeEnabled.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(prefs.getBoolean(KEY_HAPTICS, true))
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _touchSensitivity = MutableStateFlow(prefs.getFloat(KEY_SENSITIVITY, 1.2f))
    val touchSensitivity: StateFlow<Float> = _touchSensitivity.asStateFlow()

    private val _showCursorOverlay = MutableStateFlow(prefs.getBoolean(KEY_SHOW_CURSOR, true))
    val showCursorOverlay: StateFlow<Boolean> = _showCursorOverlay.asStateFlow()

    private val _globalControlEnabled = MutableStateFlow(prefs.getBoolean(KEY_GLOBAL_CONTROL, true))
    val globalControlEnabled: StateFlow<Boolean> = _globalControlEnabled.asStateFlow()

    private val _hyperOsIslandEnabled = MutableStateFlow(prefs.getBoolean(KEY_HYPEROS_ISLAND, true))
    val hyperOsIslandEnabled: StateFlow<Boolean> = _hyperOsIslandEnabled.asStateFlow()

    private val _islandPreviewVisible = MutableStateFlow(prefs.getBoolean(KEY_ISLAND_PREVIEW, false))
    val islandPreviewVisible: StateFlow<Boolean> = _islandPreviewVisible.asStateFlow()

    private val hyperOsIslandHelper = HyperOsIslandHelper(application)

    private val _hyperOsCapabilities = MutableStateFlow(hyperOsIslandHelper.detectCapabilities())
    val hyperOsCapabilities: StateFlow<HyperOsCapabilities> = _hyperOsCapabilities.asStateFlow()

    val liveSession: StateFlow<LiveSessionSummary> = StreamSyncHubBridge.session

    val accessibilityServiceRunning: StateFlow<Boolean> = StreamSyncAccessibilityService.isServiceRunning

    // Remote control state
    private val _remoteLogs = MutableStateFlow<List<RemoteEventLog>>(emptyList())
    val remoteLogs: StateFlow<List<RemoteEventLog>> = _remoteLogs.asStateFlow()

    private val _remoteCursor = MutableStateFlow(RemoteCursorState())
    val remoteCursor: StateFlow<RemoteCursorState> = _remoteCursor.asStateFlow()

    private val _isSocketActive = MutableStateFlow(false)
    val isSocketActive: StateFlow<Boolean> = _isSocketActive.asStateFlow()

    private val audioStreamer = SystemAudioStreamer(application)

    private val systemCastMonitor = SystemCastMonitor(application)
    val systemCastSnapshot: StateFlow<SystemCastSnapshot> = systemCastMonitor.snapshot

    private var lastSystemCastName: String? = null
    private var reconnectJob: Job? = null
    private var connectJob: Job? = null
    private var cursorHideJob: Job? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private val discoveryListeners = mutableListOf<NsdManager.DiscoveryListener>()

    init {
        systemCastMonitor.start()
        viewModelScope.launch {
            systemCastMonitor.snapshot.collect { snap ->
                handleSystemCastSnapshot(snap)
            }
        }
        viewModelScope.launch {
            StreamSyncHubBridge.actions.collect { action ->
                handleHubExternalAction(action)
            }
        }
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(
                _connectionState,
                _connectedDevice,
                _isSocketActive,
                _batterySaverEnabled,
                _audioEnabled
            ) { state, dev, socketOk, eco, audio ->
                StreamSyncHubBridge.publishSession(
                    connectionState = state,
                    device = dev,
                    isSocketActive = socketOk,
                    batterySaverEnabled = eco,
                    audioEnabled = audio,
                    pingMs = _measuredPingMs.value
                )
                StreamSyncHubBridge.session.value
            }.collect { summary ->
                if (_hyperOsIslandEnabled.value) {
                    hyperOsIslandHelper.updateIsland(summary, forcePreview = false)
                } else {
                    hyperOsIslandHelper.dismiss()
                }
            }
        }
    }

    private fun handleHubExternalAction(action: HubExternalAction) {
        when (action) {
            is HubExternalAction.ToggleBatterySaver -> toggleBatterySaver(action.enabled)
            is HubExternalAction.ToggleAudio -> toggleAudio(action.enabled)
            HubExternalAction.Disconnect -> disconnect()
            HubExternalAction.OpenRemote -> _currentTab.value = NavTab.REMOTE
            is HubExternalAction.SendMedia -> sendRemoteCommand(StreamSyncHubBridge.toRemoteCommand(action.action))
        }
    }

    fun refreshSystemCast() {
        systemCastMonitor.refreshNow()
        _hyperOsCapabilities.value = hyperOsIslandHelper.detectCapabilities()
    }

    fun toggleHyperOsIsland(enabled: Boolean) {
        _hyperOsIslandEnabled.value = enabled
        prefs.edit().putBoolean(KEY_HYPEROS_ISLAND, enabled).apply()
        if (enabled) {
            hyperOsIslandHelper.updateIsland(StreamSyncHubBridge.session.value, forcePreview = false)
        } else {
            hyperOsIslandHelper.dismiss()
        }
    }

    fun toggleIslandPreview(visible: Boolean) {
        _islandPreviewVisible.value = visible
        prefs.edit().putBoolean(KEY_ISLAND_PREVIEW, visible).apply()
    }

    fun triggerTestIsland() {
        _hyperOsCapabilities.value = hyperOsIslandHelper.detectCapabilities()
        hyperOsIslandHelper.updateIsland(StreamSyncHubBridge.session.value, forcePreview = true)
    }

    fun handleDeepLinkTab(tabName: String?) {
        when (tabName) {
            StreamSyncHubBridge.TAB_REMOTE -> _currentTab.value = NavTab.REMOTE
            StreamSyncHubBridge.TAB_SETTINGS -> _currentTab.value = NavTab.SETTINGS
            StreamSyncHubBridge.TAB_HOME -> _currentTab.value = NavTab.HOME
        }
    }

    private fun handleSystemCastSnapshot(snap: SystemCastSnapshot) {
        val active = snap.activeDevice
        if (snap.isConnected && active != null) {
            if (_appMode.value == AppMode.SENDER && !_isSocketActive.value) {
                val changed = lastSystemCastName != active.name
                lastSystemCastName = active.name
                _lastError.value = null
                _connectedDevice.value = active
                _connectionState.value = ConnectionState.CONNECTED
                if (changed) {
                    appendLog(
                        summary = "Cast OS detectado: ${active.name}",
                        type = "CAST_OS",
                        direction = CommandDirection.INBOUND,
                        deliveredOverSocket = false
                    )
                }
            }
        } else if (lastSystemCastName != null) {
            val prevName = lastSystemCastName
            lastSystemCastName = null
            if (_connectedDevice.value?.isSystemCast == true && !_isSocketActive.value) {
                _connectedDevice.value = null
                _connectionState.value = ConnectionState.DISCONNECTED
                appendLog(
                    summary = "Cast OS desconectado: $prevName",
                    type = "CAST_OS",
                    direction = CommandDirection.INBOUND,
                    deliveredOverSocket = false
                )
            }
        }
    }

    private val transport = RemoteControlTransport(
        scope = viewModelScope,
        onCommandReceived = { cmd -> handleIncomingCommand(cmd) },
        onClientConnected = { clientAddress ->
            _isSocketActive.value = true
            _lastError.value = null
            _connectedDevice.value = DeviceInfo(
                name = "Cliente enlazado",
                host = clientAddress,
                port = _hostInfo.value?.port ?: DeviceInfo.DEFAULT_PORT,
                protocol = "StreamSync TCP",
                deviceType = DeviceType.PHONE,
                isDiscovered = true
            )
            _connectionState.value = ConnectionState.CONNECTED
            appendLog(
                summary = "Conectado: $clientAddress",
                type = "SESSION",
                direction = CommandDirection.INBOUND,
                deliveredOverSocket = true
            )
        },
        onConnectionLost = { reason ->
            _isSocketActive.value = false
            if (_connectionState.value == ConnectionState.CONNECTED) {
                if (_appMode.value == AppMode.RECEIVER) {
                    _connectedDevice.value = null
                    _connectionState.value = ConnectionState.HOSTING
                } else {
                    _lastError.value = reason
                    _connectionState.value = ConnectionState.RECONNECTING
                    startAutoReconnect()
                }
            }
        },
        onLatencyMeasured = { rttMs ->
            _measuredPingMs.value = rttMs
        }
    )

    private val serviceTypes = listOf(
        "_streamsync._tcp.",
        "_googlecast._tcp.",
        "_airplay._tcp."
    )

    val demoDevices: List<DeviceInfo> = listOf(
        DeviceInfo(
            id = "demo-tv",
            name = "Smart TV Sala",
            host = "192.168.1.40",
            port = DeviceInfo.DEFAULT_PORT,
            protocol = "StreamSync · 5 GHz",
            deviceType = DeviceType.TV,
            isDiscovered = false,
            isSimulated = true
        ),
        DeviceInfo(
            id = "demo-pc",
            name = "PC Escritorio",
            host = "192.168.1.105",
            port = DeviceInfo.DEFAULT_PORT,
            protocol = "StreamSync · LAN",
            deviceType = DeviceType.PC,
            isDiscovered = false,
            isSimulated = true
        ),
        DeviceInfo(
            id = "demo-phone",
            name = "Teléfono Móvil",
            host = "192.168.1.78",
            port = DeviceInfo.DEFAULT_PORT,
            protocol = "StreamSync · Wi-Fi",
            deviceType = DeviceType.PHONE,
            isDiscovered = false,
            isSimulated = true
        )
    )

    fun selectTab(tab: NavTab) {
        _currentTab.value = tab
    }

    fun setAppMode(mode: AppMode) {
        if (_appMode.value == mode && (
                (mode == AppMode.SENDER && _connectionState.value != ConnectionState.HOSTING) ||
                (mode == AppMode.RECEIVER && _hostInfo.value != null)
            )
        ) {
            return
        }
        _appMode.value = mode
        _lastError.value = null
        reconnectJob?.cancel()
        connectJob?.cancel()

        if (mode == AppMode.SENDER) {
            stopHosting()
            _connectedDevice.value = null
            _isSocketActive.value = false
            _measuredPingMs.value = null
            systemCastMonitor.refreshNow()
            if (systemCastSnapshot.value.isConnected) {
                handleSystemCastSnapshot(systemCastSnapshot.value)
            } else {
                startDiscovery()
            }
        } else {
            stopDiscovery()
            _connectedDevice.value = null
            _isSocketActive.value = false
            startHosting()
        }
    }

    fun toggleAudio(enabled: Boolean) {
        _audioEnabled.value = enabled
        prefs.edit().putBoolean(KEY_AUDIO_ENABLED, enabled).apply()
        val dev = _connectedDevice.value
        if (enabled && _isSocketActive.value && dev != null && !dev.isSimulated) {
            audioStreamer.startStreaming(dev.host, dev.port)
        } else if (!enabled) {
            audioStreamer.stopStreaming()
        }
    }

    fun updateAudioSync(offset: Float) {
        _audioSyncOffsetMs.value = offset
        prefs.edit().putFloat(KEY_AUDIO_OFFSET, offset).apply()
    }

    fun toggleBatterySaver(enabled: Boolean) {
        _batterySaverEnabled.value = enabled
        prefs.edit().putBoolean(KEY_BATTERY_SAVER, enabled).apply()
    }

    fun toggleDarkTheme(enabled: Boolean) {
        _darkThemeEnabled.value = enabled
        prefs.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
    }

    fun toggleHaptics(enabled: Boolean) {
        _hapticsEnabled.value = enabled
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
    }

    fun updateTouchSensitivity(value: Float) {
        val clamped = value.coerceIn(0.5f, 2.5f)
        _touchSensitivity.value = clamped
        prefs.edit().putFloat(KEY_SENSITIVITY, clamped).apply()
    }

    fun toggleCursorOverlay(enabled: Boolean) {
        _showCursorOverlay.value = enabled
        prefs.edit().putBoolean(KEY_SHOW_CURSOR, enabled).apply()
    }

    fun toggleGlobalControl(enabled: Boolean) {
        _globalControlEnabled.value = enabled
        prefs.edit().putBoolean(KEY_GLOBAL_CONTROL, enabled).apply()
    }

    fun setShowManualDialog(visible: Boolean) {
        _showManualDialog.value = visible
    }

    fun clearRemoteLogs() {
        _remoteLogs.value = emptyList()
    }

    fun connectViaQr(qrContent: String) {
        val parts = qrContent.trim().split(":")
        if (parts.size >= 3 && parts[0].equals("StreamSync", ignoreCase = true)) {
            val name = parts[1].ifBlank { "Smart TV" }
            val host = parts[2].trim()
            val port = parts.getOrNull(3)?.toIntOrNull()?.takeIf { it in 1..65535 }
                ?: DeviceInfo.DEFAULT_PORT
            val device = DeviceInfo(
                name = name,
                host = host,
                port = port,
                protocol = "Emparejado QR",
                deviceType = inferDeviceType(name),
                isDiscovered = true
            )
            connectToDevice(device)
        } else {
            _lastError.value = "Código QR no compatible con StreamSync."
            _connectionState.value = ConnectionState.ERROR
        }
    }

    fun connectManual(host: String, portText: String, optionalName: String): Boolean {
        val trimmedHost = host.trim()
        val parsedPort = portText.trim().toIntOrNull()
        if (!RemoteControlTransport.isValidIpv4(trimmedHost) || parsedPort == null || parsedPort !in 1..65535) {
            return false
        }
        val label = optionalName.trim().ifEmpty { "Equipo $trimmedHost" }
        _showManualDialog.value = false
        connectToDevice(
            DeviceInfo(
                name = label,
                host = trimmedHost,
                port = parsedPort,
                protocol = "Conexión directa TCP",
                deviceType = inferDeviceType(label),
                isDiscovered = true
            )
        )
        return true
    }

    fun connectToDevice(device: DeviceInfo, navigateToRemote: Boolean = false) {
        reconnectJob?.cancel()
        connectJob?.cancel()
        stopDiscovery()
        _lastError.value = null
        _connectedDevice.value = device
        _connectionState.value = ConnectionState.CONNECTING

        connectJob = viewModelScope.launch {
            if (device.isSimulated) {
                delay(900L)
                _isSocketActive.value = false
                _measuredPingMs.value = 12L
                _connectionState.value = ConnectionState.CONNECTED
                appendLog(
                    summary = "Vista previa: ${device.name}",
                    type = "PREVIEW",
                    direction = CommandDirection.OUTBOUND,
                    deliveredOverSocket = false
                )
                if (navigateToRemote) _currentTab.value = NavTab.REMOTE
                return@launch
            }

            val result = transport.connectClient(device.host, device.port, timeoutMs = 3000)
            if (result.isSuccess) {
                _isSocketActive.value = true
                _connectionState.value = ConnectionState.CONNECTED
                _measuredPingMs.value = null
                transport.send(RemoteCommand.Ping(System.currentTimeMillis()))
                if (_audioEnabled.value) {
                    audioStreamer.startStreaming(device.host, device.port)
                }
                appendLog(
                    summary = "Socket TCP activo: ${device.host}:${device.port}",
                    type = "SESSION",
                    direction = CommandDirection.OUTBOUND,
                    deliveredOverSocket = true
                )
                if (navigateToRemote) _currentTab.value = NavTab.REMOTE
            } else {
                _isSocketActive.value = false
                _lastError.value = "No se pudo conectar a ${device.host}:${device.port}. Verifica que el receptor esté activo en la misma red Wi-Fi."
                _connectionState.value = ConnectionState.ERROR
            }
        }
    }

    fun disconnect() {
        reconnectJob?.cancel()
        connectJob?.cancel()
        transport.disconnectClient()
        audioStreamer.stopStreaming()
        _isSocketActive.value = false
        _measuredPingMs.value = null
        _lastError.value = null
        _connectedDevice.value = null
        if (_appMode.value == AppMode.RECEIVER && _hostInfo.value != null) {
            _connectionState.value = ConnectionState.HOSTING
        } else {
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    fun retryConnection() {
        val target = _connectedDevice.value
        if (target != null) {
            connectToDevice(target)
        } else if (_appMode.value == AppMode.SENDER) {
            startDiscovery()
        } else {
            startHosting()
        }
    }

    fun simulateConnectionDrop() {
        if (_connectionState.value == ConnectionState.CONNECTED) {
            transport.disconnectClient()
            _isSocketActive.value = false
            _connectionState.value = ConnectionState.RECONNECTING
            _lastError.value = "Se interrumpió el enlace. Reintentando..."
            startAutoReconnect()
        }
    }

    private fun startAutoReconnect() {
        reconnectJob?.cancel()
        reconnectJob = viewModelScope.launch {
            var currentDelay = 1000L
            val maxDelay = 6000L
            var attempt = 1
            val maxAttempts = 3
            val target = _connectedDevice.value

            while (attempt <= maxAttempts && _connectionState.value == ConnectionState.RECONNECTING) {
                Log.d("StreamSync", "Reconnect attempt $attempt, waiting ${currentDelay}ms")
                delay(currentDelay)

                if (target != null && !target.isSimulated) {
                    val result = transport.connectClient(target.host, target.port, timeoutMs = 2000)
                    if (result.isSuccess) {
                        _isSocketActive.value = true
                        _lastError.value = null
                        _connectionState.value = ConnectionState.CONNECTED
                        return@launch
                    }
                } else if (target != null && target.isSimulated && attempt == 2) {
                    _lastError.value = null
                    _connectionState.value = ConnectionState.CONNECTED
                    return@launch
                }

                currentDelay = (currentDelay * 2).coerceAtMost(maxDelay)
                attempt++
            }

            if (_connectionState.value == ConnectionState.RECONNECTING) {
                _lastError.value = "No se logró restablecer la conexión automáticamente."
                _connectionState.value = ConnectionState.ERROR
            }
        }
    }

    fun sendRemoteCommand(command: RemoteCommand) {
        val sentOverSocket = transport.send(command)
        if (command !is RemoteCommand.TouchMove) {
            appendLog(
                summary = command.displaySummary(),
                type = command.type,
                direction = CommandDirection.OUTBOUND,
                deliveredOverSocket = sentOverSocket
            )
        }
        // Always update local cursor preview state so the user gets immediate visual feedback
        if (!sentOverSocket && _showCursorOverlay.value) {
            applyCursorVisual(command, fromInbound = false)
        }
    }

    private fun handleIncomingCommand(command: RemoteCommand) {
        var executedGlobally = false
        if (command is RemoteCommand.MediaAction) {
            executedGlobally = StreamSyncAccessibilityService.dispatchMediaAction(
                getApplication(),
                command.action
            )
        } else if (_globalControlEnabled.value) {
            executedGlobally = StreamSyncAccessibilityService.instance?.executeCommand(command) == true
        }

        if (command !is RemoteCommand.TouchMove) {
            val suffix = if (executedGlobally) " · Global" else ""
            appendLog(
                summary = command.displaySummary() + suffix,
                type = command.type,
                direction = CommandDirection.INBOUND,
                deliveredOverSocket = true
            )
        }
        applyCursorVisual(command, fromInbound = true)
    }

    private fun applyCursorVisual(command: RemoteCommand, fromInbound: Boolean) {
        val show = _showCursorOverlay.value && fromInbound
        when (command) {
            is RemoteCommand.TouchMove -> {
                _remoteCursor.update {
                    it.copy(
                        x = command.nx,
                        y = command.ny,
                        visible = show || it.visible
                    )
                }
            }
            is RemoteCommand.Tap -> {
                _remoteCursor.update {
                    it.copy(
                        x = command.nx,
                        y = command.ny,
                        lastActionLabel = when {
                            command.isRightClick -> "Clic derecho"
                            command.isDoubleTap -> "Doble toque"
                            else -> "Toque"
                        },
                        rippleCounter = it.rippleCounter + 1,
                        isRightClick = command.isRightClick,
                        visible = show
                    )
                }
            }
            is RemoteCommand.TextInput -> {
                _remoteCursor.update {
                    it.copy(
                        lastActionLabel = "Texto: ${command.text.take(18)}",
                        visible = show
                    )
                }
            }
            is RemoteCommand.KeyPress -> {
                _remoteCursor.update {
                    it.copy(
                        lastActionLabel = "Tecla: ${command.key}",
                        visible = show
                    )
                }
            }
            is RemoteCommand.NavAction -> {
                _remoteCursor.update {
                    it.copy(
                        lastActionLabel = "Nav: ${command.action}",
                        visible = show
                    )
                }
            }
            is RemoteCommand.MediaAction -> {
                _remoteCursor.update {
                    it.copy(
                        lastActionLabel = "Media: ${command.action}",
                        visible = show
                    )
                }
            }
            is RemoteCommand.Scroll -> {
                _remoteCursor.update {
                    it.copy(
                        lastActionLabel = if (command.deltaY >= 0f) "Scroll ↓" else "Scroll ↑",
                        visible = show
                    )
                }
            }
            else -> Unit
        }

        if (show) {
            cursorHideJob?.cancel()
            cursorHideJob = viewModelScope.launch {
                delay(2800L)
                _remoteCursor.update { it.copy(visible = false) }
            }
        }
    }

    private fun appendLog(
        summary: String,
        type: String,
        direction: CommandDirection,
        deliveredOverSocket: Boolean
    ) {
        val entry = RemoteEventLog(
            summary = summary,
            type = type,
            direction = direction,
            timestampLabel = timeFormat.format(Date()),
            deliveredOverSocket = deliveredOverSocket
        )
        _remoteLogs.update { current -> (listOf(entry) + current).take(24) }
    }

    fun startDiscovery() {
        stopDiscovery()
        _devices.value = emptyList()
        _lastError.value = null
        systemCastMonitor.refreshNow()
        if (!systemCastSnapshot.value.isConnected && !_isSocketActive.value) {
            _connectionState.value = ConnectionState.SEARCHING
        }

        serviceTypes.forEach { type ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    Log.d("NSD", "Discovery started for $regType")
                }

                override fun onServiceFound(service: NsdServiceInfo) {
                    @Suppress("DEPRECATION")
                    nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                            Log.w("NSD", "Resolve failed: $errorCode")
                        }

                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val hostIp = serviceInfo.host?.hostAddress ?: return
                            val port = if (serviceInfo.port > 0) serviceInfo.port else DeviceInfo.DEFAULT_PORT
                            val name = serviceInfo.serviceName ?: hostIp
                            val newDevice = DeviceInfo(
                                id = "$name-$hostIp-$port",
                                name = name,
                                host = hostIp,
                                port = port,
                                protocol = when {
                                    type.contains("streamsync") -> "StreamSync TCP"
                                    type.contains("googlecast") -> "Google Cast"
                                    type.contains("airplay") -> "AirPlay"
                                    else -> "Red local"
                                },
                                deviceType = inferDeviceType(name),
                                isDiscovered = true
                            )
                            _devices.update { current ->
                                if (current.none { it.host == newDevice.host && it.name == newDevice.name }) {
                                    current + newDevice
                                } else current
                            }
                        }
                    })
                }

                override fun onServiceLost(service: NsdServiceInfo) {
                    _devices.update { current -> current.filterNot { it.name == service.serviceName } }
                }

                override fun onDiscoveryStopped(serviceType: String) {}

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    try {
                        nsdManager.stopServiceDiscovery(this)
                    } catch (_: Exception) {
                    }
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    try {
                        nsdManager.stopServiceDiscovery(this)
                    } catch (_: Exception) {
                    }
                }
            }

            discoveryListeners.add(listener)
            try {
                nsdManager.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
            } catch (e: Exception) {
                Log.e("NSD", "Error starting discovery for $type", e)
            }
        }
    }

    fun stopDiscovery() {
        discoveryListeners.forEach { listener ->
            try {
                nsdManager.stopServiceDiscovery(listener)
            } catch (_: Exception) {
            }
        }
        discoveryListeners.clear()
        if (_connectionState.value == ConnectionState.SEARCHING) {
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    fun startHosting() {
        stopDiscovery()
        stopHosting()
        _connectionState.value = ConnectionState.HOSTING

        val port = transport.startServer(DeviceInfo.DEFAULT_PORT)
        val localIp = RemoteControlTransport.getLocalIpv4Address()
        val serviceName = "StreamSync-${Build.MODEL.replace(" ", "")}"

        _hostInfo.value = DeviceInfo(
            id = "host-$serviceName-$port",
            name = serviceName,
            host = localIp,
            port = port,
            protocol = "StreamSync TCP",
            deviceType = DeviceType.TV,
            isDiscovered = true
        )

        val serviceInfo = NsdServiceInfo().apply {
            this.serviceName = serviceName
            this.serviceType = "_streamsync._tcp."
            this.port = port
        }

        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                Log.d("NSD", "Service registered: ${info.serviceName}")
                _hostInfo.value = _hostInfo.value?.copy(name = info.serviceName)
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.w("NSD", "Registration failed: $errorCode")
            }

            override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }

        try {
            nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
        } catch (e: Exception) {
            Log.w("NSD", "Error registering service: ${e.message}")
        }
    }

    fun stopHosting() {
        registrationListener?.let {
            try {
                nsdManager.unregisterService(it)
            } catch (_: Exception) {
            }
        }
        registrationListener = null
        transport.stopAll()
        _hostInfo.value = null
    }

    private fun inferDeviceType(name: String): DeviceType {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.contains("pc") || lower.contains("windows") || lower.contains("mac") ||
                lower.contains("linux") || lower.contains("desktop") || lower.contains("laptop") -> DeviceType.PC
            lower.contains("phone") || lower.contains("pixel") || lower.contains("samsung") ||
                lower.contains("android") || lower.contains("iphone") || lower.contains("móvil") -> DeviceType.PHONE
            lower.contains("tv") || lower.contains("box") || lower.contains("cast") -> DeviceType.TV
            else -> DeviceType.UNKNOWN
        }
    }

    override fun onCleared() {
        super.onCleared()
        reconnectJob?.cancel()
        connectJob?.cancel()
        cursorHideJob?.cancel()
        audioStreamer.stopStreaming()
        hyperOsIslandHelper.release()
        systemCastMonitor.stop()
        stopDiscovery()
        stopHosting()
    }

    companion object {
        private const val PREFS_NAME = "streamsync_prefs"
        private const val KEY_AUDIO_ENABLED = "audio_enabled"
        private const val KEY_AUDIO_OFFSET = "audio_offset_ms"
        private const val KEY_BATTERY_SAVER = "battery_saver"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_SENSITIVITY = "touch_sensitivity"
        private const val KEY_SHOW_CURSOR = "show_cursor_overlay"
        private const val KEY_GLOBAL_CONTROL = "global_control_enabled"
        private const val KEY_HYPEROS_ISLAND = "hyperos_island_enabled"
        private const val KEY_ISLAND_PREVIEW = "island_preview_visible"
    }
}
