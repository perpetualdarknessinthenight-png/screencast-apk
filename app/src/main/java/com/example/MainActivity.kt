package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.integration.StreamSyncHubBridge
import com.example.model.AppMode
import com.example.model.NavTab
import com.example.ui.components.HyperOsIslandPill
import com.example.ui.components.ManualConnectDialog
import com.example.ui.components.PcHostInfoDialog
import com.example.ui.components.RemoteCursorOverlay
import com.example.ui.components.StudioBottomNavBar
import com.example.ui.components.StudioHeader
import com.example.ui.components.StudioNavigationRail
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RemoteControlScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingTabExtra = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingTabExtra.value = intent?.getStringExtra(StreamSyncHubBridge.EXTRA_OPEN_TAB)
        enableEdgeToEdge()
        setContent {
            StreamSyncRoot(
                pendingTabFlow = pendingTabExtra,
                onTabExtraConsumed = { pendingTabExtra.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(StreamSyncHubBridge.EXTRA_OPEN_TAB)?.let { tab ->
            pendingTabExtra.value = tab
        }
    }
}

@Composable
fun StreamSyncRoot(
    pendingTabFlow: MutableStateFlow<String?> = MutableStateFlow(null),
    onTabExtraConsumed: () -> Unit = {},
    viewModel: DiscoveryViewModel = viewModel()
) {
    val context = LocalContext.current
    val darkThemeEnabled by viewModel.darkThemeEnabled.collectAsStateWithLifecycle()
    val appMode by viewModel.appMode.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val connectedDevice by viewModel.connectedDevice.collectAsStateWithLifecycle()
    val hostInfo by viewModel.hostInfo.collectAsStateWithLifecycle()
    val lastError by viewModel.lastError.collectAsStateWithLifecycle()
    val measuredPingMs by viewModel.measuredPingMs.collectAsStateWithLifecycle()
    val isSocketActive by viewModel.isSocketActive.collectAsStateWithLifecycle()
    val systemCastSnapshot by viewModel.systemCastSnapshot.collectAsStateWithLifecycle()
    val showManualDialog by viewModel.showManualDialog.collectAsStateWithLifecycle()

    val audioEnabled by viewModel.audioEnabled.collectAsStateWithLifecycle()
    val audioSyncOffsetMs by viewModel.audioSyncOffsetMs.collectAsStateWithLifecycle()
    val batterySaverEnabled by viewModel.batterySaverEnabled.collectAsStateWithLifecycle()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()
    val touchSensitivity by viewModel.touchSensitivity.collectAsStateWithLifecycle()
    val showCursorOverlay by viewModel.showCursorOverlay.collectAsStateWithLifecycle()
    val globalControlEnabled by viewModel.globalControlEnabled.collectAsStateWithLifecycle()
    val accessibilityServiceRunning by viewModel.accessibilityServiceRunning.collectAsStateWithLifecycle()
    val hyperOsIslandEnabled by viewModel.hyperOsIslandEnabled.collectAsStateWithLifecycle()
    val islandPreviewVisible by viewModel.islandPreviewVisible.collectAsStateWithLifecycle()
    val hyperOsCapabilities by viewModel.hyperOsCapabilities.collectAsStateWithLifecycle()
    val liveSession by viewModel.liveSession.collectAsStateWithLifecycle()

    val remoteLogs by viewModel.remoteLogs.collectAsStateWithLifecycle()
    val remoteCursor by viewModel.remoteCursor.collectAsStateWithLifecycle()
    val pendingTab by pendingTabFlow.collectAsStateWithLifecycle()
    var showPcHostDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshSystemCast()
        if (granted) {
            viewModel.triggerTestIsland()
            Toast.makeText(context, "Cápsula de HyperOS publicada", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Activa las notificaciones para usar la Isla", Toast.LENGTH_SHORT).show()
        }
    }

    val requestAndShowIsland = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.triggerTestIsland()
            Toast.makeText(context, "Cápsula de HyperOS actualizada", Toast.LENGTH_SHORT).show()
        }
    }

    val openNotificationSettings = {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.fromParts("package", context.packageName, null)
                }
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No se pudieron abrir los ajustes de notificaciones", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(pendingTab) {
        if (!pendingTab.isNullOrBlank()) {
            viewModel.handleDeepLinkTab(pendingTab)
            onTabExtraConsumed()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemCast()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.setAppMode(AppMode.SENDER)
    }

    // Handle back navigation on secondary tabs cleanly
    BackHandler(enabled = currentTab != NavTab.HOME) {
        viewModel.selectTab(NavTab.HOME)
    }

    val openCastSettings = {
        try {
            context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
        } catch (_: Exception) {
            try {
                context.startActivity(Intent("android.settings.WIFI_DISPLAY_SETTINGS"))
            } catch (_: Exception) {
                try {
                    context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                } catch (_: Exception) {
                    Toast.makeText(context, "Ajustes de transmisión no disponibles", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val openAccessibilitySettings = {
        try {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(context, "No se pudo abrir Accesibilidad", Toast.LENGTH_SHORT).show()
        }
    }

    val scanQrCode: () -> Unit = {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                barcode.rawValue?.let { rawValue ->
                    viewModel.connectViaQr(rawValue)
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    context,
                    "Escáner QR no disponible: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    MyApplicationTheme(darkTheme = darkThemeEnabled) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 840.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (!useRail) {
                            StudioBottomNavBar(
                                currentTab = currentTab,
                                onTabSelected = { viewModel.selectTab(it) }
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        if (useRail) {
                            StudioNavigationRail(
                                currentTab = currentTab,
                                onTabSelected = { viewModel.selectTab(it) }
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            StudioHeader(
                                connectionState = connectionState,
                                measuredPingMs = measuredPingMs,
                                isSocketActive = isSocketActive,
                                isSystemCastActive = systemCastSnapshot.isConnected
                            )

                            AnimatedVisibility(visible = islandPreviewVisible) {
                                Column {
                                    HyperOsIslandPill(
                                        session = liveSession,
                                        onOpenRemote = { viewModel.selectTab(NavTab.REMOTE) },
                                        onToggleEco = { viewModel.toggleBatterySaver(!batterySaverEnabled) },
                                        onDisconnect = { viewModel.disconnect() }
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                }
                            }

                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = {
                                    fadeIn(tween(180)) togetherWith fadeOut(tween(160))
                                },
                                modifier = Modifier.weight(1f),
                                label = "main_tab_content"
                            ) { tab ->
                                when (tab) {
                                    NavTab.HOME -> HomeScreen(
                                        appMode = appMode,
                                        connectionState = connectionState,
                                        connectedDevice = connectedDevice,
                                        devices = devices,
                                        demoDevices = viewModel.demoDevices,
                                        hostInfo = hostInfo,
                                        batterySaverEnabled = batterySaverEnabled,
                                        measuredPingMs = measuredPingMs,
                                        isSocketActive = isSocketActive,
                                        systemCastSnapshot = systemCastSnapshot,
                                        lastError = lastError,
                                        onModeSelected = { viewModel.setAppMode(it) },
                                        onDeviceClick = { device ->
                                            viewModel.connectToDevice(device, navigateToRemote = false)
                                        },
                                        onRefreshDiscovery = { viewModel.startDiscovery() },
                                        onQrScanClick = scanQrCode,
                                        onManualIpClick = { viewModel.setShowManualDialog(true) },
                                        onOpenRemote = { viewModel.selectTab(NavTab.REMOTE) },
                                        onDisconnect = { viewModel.disconnect() },
                                        onRetry = { viewModel.retryConnection() },
                                        onSimulateDrop = { viewModel.simulateConnectionDrop() },
                                        onOpenSystemCast = openCastSettings
                                    )

                                    NavTab.REMOTE -> RemoteControlScreen(
                                        connectionState = connectionState,
                                        connectedDevice = connectedDevice,
                                        isSocketActive = isSocketActive,
                                        touchSensitivity = touchSensitivity,
                                        hapticsEnabled = hapticsEnabled,
                                        remoteLogs = remoteLogs,
                                        onSendCommand = { viewModel.sendRemoteCommand(it) },
                                        onClearLogs = { viewModel.clearRemoteLogs() }
                                    )

                                    NavTab.SETTINGS -> SettingsScreen(
                                        batterySaverEnabled = batterySaverEnabled,
                                        onBatterySaverChange = { viewModel.toggleBatterySaver(it) },
                                        audioEnabled = audioEnabled,
                                        onAudioEnabledChange = { viewModel.toggleAudio(it) },
                                        audioSyncOffsetMs = audioSyncOffsetMs,
                                        onAudioSyncOffsetChange = { viewModel.updateAudioSync(it) },
                                        touchSensitivity = touchSensitivity,
                                        onTouchSensitivityChange = { viewModel.updateTouchSensitivity(it) },
                                        hapticsEnabled = hapticsEnabled,
                                        onHapticsChange = { viewModel.toggleHaptics(it) },
                                        showCursorOverlay = showCursorOverlay,
                                        onShowCursorOverlayChange = { viewModel.toggleCursorOverlay(it) },
                                        globalControlEnabled = globalControlEnabled,
                                        onGlobalControlChange = { viewModel.toggleGlobalControl(it) },
                                        accessibilityServiceRunning = accessibilityServiceRunning,
                                        onOpenAccessibilitySettings = openAccessibilitySettings,
                                        hyperOsIslandEnabled = hyperOsIslandEnabled,
                                        onHyperOsIslandChange = { enabled ->
                                            viewModel.toggleHyperOsIsland(enabled)
                                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                            ) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        },
                                        islandPreviewVisible = islandPreviewVisible,
                                        onIslandPreviewChange = { viewModel.toggleIslandPreview(it) },
                                        hyperOsCapabilities = hyperOsCapabilities,
                                        onTestHyperOsIsland = requestAndShowIsland,
                                        onOpenNotificationSettings = openNotificationSettings,
                                        onOpenPcHostDialog = { showPcHostDialog = true },
                                        darkThemeEnabled = darkThemeEnabled,
                                        onDarkThemeChange = { viewModel.toggleDarkTheme(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showCursorOverlay) {
                RemoteCursorOverlay(cursor = remoteCursor)
            }

            if (showManualDialog) {
                ManualConnectDialog(
                    onDismiss = { viewModel.setShowManualDialog(false) },
                    onConnect = { ip, port, name -> viewModel.connectManual(ip, port, name) }
                )
            }

            if (showPcHostDialog) {
                PcHostInfoDialog(
                    onDismiss = { showPcHostDialog = false },
                    onConnectManual = {
                        showPcHostDialog = false
                        viewModel.setShowManualDialog(true)
                    },
                    onCopyFirewallCommand = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val rule = "New-NetFirewallRule -DisplayName \"StreamSync PC Host\" -Direction Inbound -Protocol TCP -LocalPort 45454 -Action Allow -Profile Private"
                        cm.setPrimaryClip(ClipData.newPlainText("StreamSync Firewall Rule", rule))
                        Toast.makeText(context, "Regla de PowerShell copiada", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
}
