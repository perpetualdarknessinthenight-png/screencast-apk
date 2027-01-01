package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppMode
import com.example.model.ConnectionState
import com.example.model.DeviceInfo
import com.example.model.NavTab
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnecting
import com.example.ui.theme.StatusHosting
import com.example.ui.theme.StatusReconnecting

@Composable
fun StudioHeader(
    connectionState: ConnectionState,
    measuredPingMs: Long?,
    isSocketActive: Boolean,
    isSystemCastActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val badgeColor by animateColorAsState(
        targetValue = when (connectionState) {
            ConnectionState.CONNECTED -> StatusConnected
            ConnectionState.CONNECTING -> StatusConnecting
            ConnectionState.RECONNECTING, ConnectionState.ERROR -> StatusReconnecting
            ConnectionState.SEARCHING, ConnectionState.HOSTING -> StatusHosting
            ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(250),
        label = "status_badge_color"
    )

    val badgeText = when {
        connectionState == ConnectionState.CONNECTED && isSocketActive && measuredPingMs != null -> "${measuredPingMs} ms"
        connectionState == ConnectionState.CONNECTED && isSocketActive -> "TCP EN VIVO"
        connectionState == ConnectionState.CONNECTED && isSystemCastActive -> "CAST OS"
        connectionState == ConnectionState.CONNECTED -> "CONECTADO"
        connectionState == ConnectionState.CONNECTING -> "ENLAZANDO"
        connectionState == ConnectionState.RECONNECTING -> "RECONECT."
        connectionState == ConnectionState.HOSTING -> "HOST ACTIVO"
        connectionState == ConnectionState.SEARCHING -> "ESCANEANDO"
        connectionState == ConnectionState.ERROR -> "ERROR"
        else -> "EN ESPERA"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Cast,
                    contentDescription = stringResource(R.string.app_name),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.brand_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            color = badgeColor.copy(alpha = 0.14f),
            shape = CircleShape,
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                )
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AppModeSegmentedBar(
    currentMode: AppMode,
    onModeSelected: (AppMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ModeSegmentItem(
                label = stringResource(R.string.mode_sender),
                icon = Icons.Default.Cast,
                selected = currentMode == AppMode.SENDER,
                tag = "mode_sender_button",
                modifier = Modifier.weight(1f),
                onClick = { onModeSelected(AppMode.SENDER) }
            )
            ModeSegmentItem(
                label = stringResource(R.string.mode_receiver),
                icon = Icons.Default.Tv,
                selected = currentMode == AppMode.RECEIVER,
                tag = "mode_receiver_button",
                modifier = Modifier.weight(1f),
                onClick = { onModeSelected(AppMode.RECEIVER) }
            )
        }
    }
}

@Composable
private fun ModeSegmentItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(220),
        label = "segment_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "segment_fg"
    )

    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StudioBottomNavBar(
    currentTab: NavTab,
    onTabSelected: (NavTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = Modifier.border(
            width = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        NavTab.entries.forEach { tab ->
            val selected = tab == currentTab
            val (labelRes, selectedIcon, unselectedIcon, tag) = when (tab) {
                NavTab.HOME -> NavItemSpec(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home")
                NavTab.REMOTE -> NavItemSpec(R.string.nav_remote, Icons.Filled.TouchApp, Icons.Outlined.TouchApp, "nav_remote")
                NavTab.SETTINGS -> NavItemSpec(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) selectedIcon else unselectedIcon,
                        contentDescription = stringResource(labelRes)
                    )
                },
                label = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag(tag)
            )
        }
    }
}

@Composable
fun StudioNavigationRail(
    currentTab: NavTab,
    onTabSelected: (NavTab) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.border(
            width = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        NavTab.entries.forEach { tab ->
            val selected = tab == currentTab
            val (labelRes, selectedIcon, unselectedIcon, tag) = when (tab) {
                NavTab.HOME -> NavItemSpec(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "rail_home")
                NavTab.REMOTE -> NavItemSpec(R.string.nav_remote, Icons.Filled.TouchApp, Icons.Outlined.TouchApp, "rail_remote")
                NavTab.SETTINGS -> NavItemSpec(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "rail_settings")
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) selectedIcon else unselectedIcon,
                        contentDescription = stringResource(labelRes)
                    )
                },
                label = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                modifier = Modifier.testTag(tag)
            )
        }
    }
}

private data class NavItemSpec(
    val labelRes: Int,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val tag: String
)

@Composable
fun ManualConnectDialog(
    onDismiss: () -> Unit,
    onConnect: (ip: String, port: String, name: String) -> Boolean
) {
    var ip by remember { mutableStateOf("") }
    var port by remember { mutableStateOf(DeviceInfo.DEFAULT_PORT.toString()) }
    var name by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.manual_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = ip,
                    onValueChange = {
                        ip = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.manual_dialog_ip_label)) },
                    placeholder = { Text("192.168.1.50") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = showError,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_ip_input")
                )
                OutlinedTextField(
                    value = port,
                    onValueChange = {
                        port = it.filter { ch -> ch.isDigit() }.take(5)
                        showError = false
                    },
                    label = { Text(stringResource(R.string.manual_dialog_port_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = showError,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_port_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.manual_dialog_name_label)) },
                    placeholder = { Text("PC Escritorio") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_name_input")
                )
                if (showError) {
                    Text(
                        text = stringResource(R.string.manual_dialog_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ok = onConnect(ip, port, name)
                    if (!ok) showError = true
                },
                modifier = Modifier.testTag("manual_connect_confirm_button")
            ) {
                Text(stringResource(R.string.action_connect))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("manual_connect_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun PcHostInfoDialog(
    onDismiss: () -> Unit,
    onConnectManual: () -> Unit,
    onCopyFirewallCommand: () -> Unit
) {
    val firewallCmd =
        "New-NetFirewallRule -DisplayName \"StreamSync PC Host\" -Direction Inbound -Protocol TCP -LocalPort 45454 -Action Allow -Profile Private"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Host para PC (Windows .exe)",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "El proyecto incluye un receptor ligero para Windows en la carpeta pc-host/ que funciona junto con Proyección inalámbrica (Cast OS).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "1. Ejecuta pc-host/build_exe.bat en Windows 10/11",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "2. Abre StreamSyncHost.exe (puerto TCP 45454)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "3. Conecta video por Cast OS y control por IP manual",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = firewallCmd,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                TextButton(
                    onClick = onCopyFirewallCommand,
                    modifier = Modifier.testTag("pc_host_copy_firewall_button")
                ) {
                    Text("Copiar regla de Firewall (PowerShell)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConnectManual,
                modifier = Modifier.testTag("pc_host_connect_manual_button")
            ) {
                Text("Conectar por IP")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("pc_host_close_button")
            ) {
                Text("Cerrar")
            }
        }
    )
}

