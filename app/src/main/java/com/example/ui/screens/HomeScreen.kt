package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.model.AppMode
import com.example.model.ConnectionState
import com.example.model.DeviceInfo
import com.example.model.DeviceType
import com.example.network.SystemCastSnapshot
import com.example.ui.components.AppModeSegmentedBar
import com.example.ui.theme.StatusBatterySaver
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnecting
import com.example.ui.theme.StatusHosting
import com.example.ui.theme.StatusReconnecting
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

@Composable
fun HomeScreen(
    appMode: AppMode,
    connectionState: ConnectionState,
    connectedDevice: DeviceInfo?,
    devices: List<DeviceInfo>,
    demoDevices: List<DeviceInfo>,
    hostInfo: DeviceInfo?,
    batterySaverEnabled: Boolean,
    measuredPingMs: Long?,
    isSocketActive: Boolean,
    systemCastSnapshot: SystemCastSnapshot,
    lastError: String?,
    onModeSelected: (AppMode) -> Unit,
    onDeviceClick: (DeviceInfo) -> Unit,
    onRefreshDiscovery: () -> Unit,
    onQrScanClick: () -> Unit,
    onManualIpClick: () -> Unit,
    onOpenRemote: () -> Unit,
    onDisconnect: () -> Unit,
    onRetry: () -> Unit,
    onSimulateDrop: () -> Unit,
    onOpenSystemCast: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AppModeSegmentedBar(
                currentMode = appMode,
                onModeSelected = onModeSelected
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ConnectionHeroCard(
                    connectionState = connectionState,
                    connectedDevice = connectedDevice,
                    batterySaverEnabled = batterySaverEnabled,
                    measuredPingMs = measuredPingMs,
                    isSocketActive = isSocketActive,
                    systemCastSnapshot = systemCastSnapshot,
                    lastError = lastError,
                    onOpenRemote = onOpenRemote,
                    onDisconnect = onDisconnect,
                    onRetry = onRetry,
                    onSimulateDrop = onSimulateDrop,
                    onOpenSystemCast = onOpenSystemCast
                )

                if (appMode == AppMode.SENDER) {
                    QuickPairActionsRow(
                        onQrScanClick = onQrScanClick,
                        onManualIpClick = onManualIpClick,
                        onRefreshClick = onRefreshDiscovery
                    )

                    NearbyDevicesListSection(
                        devices = devices,
                        castRoutes = systemCastSnapshot.discoveredRoutes,
                        demoDevices = demoDevices,
                        connectedDevice = connectedDevice,
                        connectionState = connectionState,
                        onDeviceClick = onDeviceClick,
                        onOpenSystemCast = onOpenSystemCast
                    )
                } else {
                    HostReceiverQrCard(
                        hostInfo = hostInfo,
                        connectedDevice = connectedDevice,
                        connectionState = connectionState,
                        onOpenRemote = onOpenRemote,
                        onDisconnect = onDisconnect
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ConnectionHeroCard(
    connectionState: ConnectionState,
    connectedDevice: DeviceInfo?,
    batterySaverEnabled: Boolean,
    measuredPingMs: Long?,
    isSocketActive: Boolean,
    systemCastSnapshot: SystemCastSnapshot,
    lastError: String?,
    onOpenRemote: () -> Unit,
    onDisconnect: () -> Unit,
    onRetry: () -> Unit,
    onSimulateDrop: () -> Unit,
    onOpenSystemCast: () -> Unit
) {
    val accentColor = when (connectionState) {
        ConnectionState.CONNECTED -> StatusConnected
        ConnectionState.CONNECTING -> StatusConnecting
        ConnectionState.RECONNECTING, ConnectionState.ERROR -> StatusReconnecting
        ConnectionState.SEARCHING, ConnectionState.HOSTING -> StatusHosting
        ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.outline
    }

    val statusLabel = when (connectionState) {
        ConnectionState.DISCONNECTED -> stringResource(R.string.status_disconnected)
        ConnectionState.SEARCHING -> stringResource(R.string.status_searching)
        ConnectionState.CONNECTING -> stringResource(R.string.status_connecting)
        ConnectionState.CONNECTED -> stringResource(R.string.status_connected)
        ConnectionState.RECONNECTING -> stringResource(R.string.status_reconnecting)
        ConnectionState.HOSTING -> stringResource(R.string.status_hosting)
        ConnectionState.ERROR -> stringResource(R.string.status_error)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accentColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (connectionState == ConnectionState.CONNECTING || connectionState == ConnectionState.RECONNECTING) {
                                val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_spinner))
                                LottieAnimation(
                                    composition = composition,
                                    iterations = LottieConstants.IterateForever,
                                    modifier = Modifier.size(30.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (connectionState == ConnectionState.ERROR) {
                                        Icons.Default.ErrorOutline
                                    } else {
                                        Icons.Default.WifiTethering
                                    },
                                    contentDescription = statusLabel,
                                    tint = accentColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = connectedDevice?.name ?: statusLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subText = when {
                                connectionState == ConnectionState.CONNECTED && connectedDevice != null ->
                                    when {
                                        isSocketActive -> "TCP ${connectedDevice.host}:${connectedDevice.port}"
                                        connectedDevice.isSystemCast -> systemCastSnapshot.detailsLabel
                                            ?: "Pantalla inalámbrica (Cast OS)"
                                        else -> "Vista previa · ${connectedDevice.host}"
                                    }
                                connectionState == ConnectionState.HOSTING -> "Listo para enlazar por QR o IP"
                                else -> statusLabel
                            }
                            Text(
                                text = subText,
                                style = MaterialTheme.typography.bodySmall,
                                color = accentColor,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (batterySaverEnabled) {
                        Surface(
                            color = StatusBatterySaver.copy(alpha = 0.15f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, StatusBatterySaver.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BatterySaver,
                                    contentDescription = null,
                                    tint = StatusBatterySaver,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "ECO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusBatterySaver
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = !lastError.isNullOrBlank()) {
                    Surface(
                        color = StatusReconnecting.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StatusReconnecting.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = StatusReconnecting,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = lastError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                val isCastOsActive = connectionState == ConnectionState.CONNECTED &&
                    connectedDevice?.isSystemCast == true &&
                    !isSocketActive

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        TelemetryChip(
                            label = if (isCastOsActive) "PANTALLA" else "PING",
                            value = when {
                                isCastOsActive -> connectedDevice?.resolutionLabel ?: "Activa"
                                connectionState == ConnectionState.CONNECTED && measuredPingMs != null -> "$measuredPingMs ms"
                                connectionState == ConnectionState.CONNECTED -> "LAN"
                                else -> "--"
                            },
                            highlight = connectionState == ConnectionState.CONNECTED
                        )
                    }
                    item {
                        TelemetryChip(
                            label = "FPS",
                            value = when {
                                isCastOsActive && (connectedDevice?.refreshRateHz ?: 0f) > 0f ->
                                    "${connectedDevice?.refreshRateHz?.toInt()} Hz"
                                batterySaverEnabled -> "30 fps"
                                else -> "60 fps"
                            },
                            highlight = false
                        )
                    }
                    item {
                        TelemetryChip(
                            label = "BITRATE",
                            value = if (batterySaverEnabled) "4 Mbps" else "10 Mbps",
                            highlight = false
                        )
                    }
                    item {
                        TelemetryChip(
                            label = "CANAL",
                            value = when {
                                isSocketActive -> "TCP OK"
                                isCastOsActive -> "CAST OS"
                                else -> "NSD"
                            },
                            highlight = isSocketActive || isCastOsActive
                        )
                    }
                }

                when (connectionState) {
                    ConnectionState.CONNECTED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenRemote,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("hero_open_remote_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TouchApp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.action_open_remote),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = if (isCastOsActive) onOpenSystemCast else onDisconnect,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag(if (isCastOsActive) "hero_manage_cast_os_button" else "hero_disconnect_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Icon(
                                    imageVector = if (isCastOsActive) {
                                        Icons.Default.SettingsInputAntenna
                                    } else {
                                        Icons.Default.LinkOff
                                    },
                                    contentDescription = if (isCastOsActive) {
                                        "Gestionar Cast OS"
                                    } else {
                                        stringResource(R.string.action_disconnect)
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (!isCastOsActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = onSimulateDrop,
                                    modifier = Modifier.testTag("simulate_drop_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_reconnect),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    ConnectionState.ERROR -> {
                        Button(
                            onClick = onRetry,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("hero_retry_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Reintentar conexión")
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(label: String, value: String, highlight: Boolean) {
    val bgColor = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val valueColor = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val labelColor = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                1.dp,
                if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun QuickPairActionsRow(
    onQrScanClick: () -> Unit,
    onManualIpClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FilledTonalButton(
            onClick = onQrScanClick,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("scan_qr_button")
        ) {
            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_scan_qr),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedButton(
            onClick = onManualIpClick,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("manual_ip_button")
        ) {
            Icon(Icons.Default.Lan, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_manual_ip),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedButton(
            onClick = onRefreshClick,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .size(48.dp)
                .testTag("refresh_discovery_button")
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = stringResource(R.string.action_refresh),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun NearbyDevicesListSection(
    devices: List<DeviceInfo>,
    castRoutes: List<DeviceInfo>,
    demoDevices: List<DeviceInfo>,
    connectedDevice: DeviceInfo?,
    connectionState: ConnectionState,
    onDeviceClick: (DeviceInfo) -> Unit,
    onOpenSystemCast: () -> Unit
) {
    val combinedRealDevices = remember(devices, castRoutes) {
        val merged = mutableListOf<DeviceInfo>()
        merged.addAll(castRoutes)
        devices.forEach { dev ->
            if (merged.none { it.name.equals(dev.name, ignoreCase = true) }) {
                merged.add(dev)
            }
        }
        merged
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (combinedRealDevices.isNotEmpty()) {
                    stringResource(R.string.section_nearby_devices)
                } else {
                    stringResource(R.string.section_demo_devices)
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onOpenSystemCast,
                modifier = Modifier.testTag("open_system_cast_button")
            ) {
                Icon(Icons.Default.SettingsInputAntenna, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Cast OS",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        if (combinedRealDevices.isEmpty() && connectionState == ConnectionState.SEARCHING) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_radar))
                    LottieAnimation(
                        composition = composition,
                        iterations = LottieConstants.IterateForever,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.scanning_nsd),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        val listToShow = if (combinedRealDevices.isNotEmpty()) combinedRealDevices else demoDevices
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listToShow.forEach { device ->
                val isSelected = connectionState == ConnectionState.CONNECTED && (
                    connectedDevice?.id == device.id ||
                        (device.isSystemCast && connectedDevice?.isSystemCast == true &&
                            connectedDevice.name.equals(device.name, ignoreCase = true))
                    )
                DeviceCard(
                    device = device,
                    isConnected = isSelected,
                    onClick = {
                        if (device.isSystemCast) onOpenSystemCast() else onDeviceClick(device)
                    }
                )
            }
        }
    }
}

@Composable
private fun DeviceCard(
    device: DeviceInfo,
    isConnected: Boolean,
    onClick: () -> Unit
) {
    val icon: ImageVector = when (device.deviceType) {
        DeviceType.TV -> Icons.Default.Tv
        DeviceType.PC -> Icons.Default.DesktopWindows
        DeviceType.PHONE -> Icons.Default.PhoneAndroid
        DeviceType.UNKNOWN -> Icons.Default.Cast
    }

    val borderColor = if (isConnected) StatusConnected else MaterialTheme.colorScheme.outlineVariant
    val containerColor = if (isConnected) {
        StatusConnected.copy(alpha = 0.1f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("device_card_${device.id}"),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isConnected) StatusConnected.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = device.name,
                        tint = if (isConnected) StatusConnected else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${device.protocol} · ${device.host}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isConnected) {
                Surface(
                    shape = CircleShape,
                    color = StatusConnected.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = "ACTIVO",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusConnected,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = stringResource(R.string.action_connect),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HostReceiverQrCard(
    hostInfo: DeviceInfo?,
    connectedDevice: DeviceInfo?,
    connectionState: ConnectionState,
    onOpenRemote: () -> Unit,
    onDisconnect: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.receiver_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.receiver_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (hostInfo != null) {
                val qrBitmap = remember(hostInfo.qrPayload) {
                    generateQrBitmap(hostInfo.qrPayload, 512)
                }
                if (qrBitmap != null) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(4.dp, MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.size(216.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Código QR para emparejar receptor",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                        )
                    }
                }
            } else {
                val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_radar))
                LottieAnimation(
                    composition = composition,
                    iterations = LottieConstants.IterateForever,
                    modifier = Modifier.size(160.dp)
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.receiver_device_name),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = hostInfo?.name ?: "Iniciando...",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.receiver_address),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (hostInfo != null) "${hostInfo.host}:${hostInfo.port}" else "--",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (connectionState == ConnectionState.CONNECTED && connectedDevice != null) {
                Text(
                    text = "${stringResource(R.string.receiver_client_connected)}: ${connectedDevice.host}",
                    style = MaterialTheme.typography.labelLarge,
                    color = StatusConnected
                )
            } else {
                Text(
                    text = stringResource(R.string.receiver_open_remote_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenRemote,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("receiver_open_remote_button")
                ) {
                    Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_open_remote))
                }
                if (connectionState == ConnectionState.CONNECTED) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("receiver_disconnect_button")
                    ) {
                        Icon(Icons.Default.LinkOff, contentDescription = stringResource(R.string.action_disconnect))
                    }
                }
            }
        }
    }
}

private fun generateQrBitmap(text: String, size: Int): Bitmap? {
    if (text.isBlank()) return null
    return try {
        val bitMatrix: BitMatrix = MultiFormatWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            size,
            size
        )
        val width = bitMatrix.width
        val height = bitMatrix.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(
                    x,
                    y,
                    if (bitMatrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
                )
            }
        }
        bitmap
    } catch (_: Exception) {
        null
    }
}
