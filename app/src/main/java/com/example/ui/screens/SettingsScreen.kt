package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import com.example.R
import com.example.integration.HyperOsCapabilities
import com.example.ui.theme.StatusBatterySaver
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnecting
import java.util.Locale

@Composable
fun SettingsScreen(
    batterySaverEnabled: Boolean,
    onBatterySaverChange: (Boolean) -> Unit,
    audioEnabled: Boolean,
    onAudioEnabledChange: (Boolean) -> Unit,
    audioSyncOffsetMs: Float,
    onAudioSyncOffsetChange: (Float) -> Unit,
    touchSensitivity: Float,
    onTouchSensitivityChange: (Float) -> Unit,
    hapticsEnabled: Boolean,
    onHapticsChange: (Boolean) -> Unit,
    showCursorOverlay: Boolean,
    onShowCursorOverlayChange: (Boolean) -> Unit,
    globalControlEnabled: Boolean,
    onGlobalControlChange: (Boolean) -> Unit,
    accessibilityServiceRunning: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    hyperOsIslandEnabled: Boolean,
    onHyperOsIslandChange: (Boolean) -> Unit,
    islandPreviewVisible: Boolean,
    onIslandPreviewChange: (Boolean) -> Unit,
    hyperOsCapabilities: HyperOsCapabilities,
    onTestHyperOsIsland: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenPcHostDialog: () -> Unit,
    darkThemeEnabled: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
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
                .widthIn(max = 720.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            SettingsGroup(title = stringResource(R.string.settings_section_performance)) {
                SettingsSwitchRow(
                    icon = if (batterySaverEnabled) Icons.Default.BatterySaver else Icons.Default.BatteryFull,
                    iconTint = if (batterySaverEnabled) StatusBatterySaver else MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.settings_battery_saver),
                    subtitle = if (batterySaverEnabled) {
                        stringResource(R.string.settings_battery_saver_desc_on)
                    } else {
                        stringResource(R.string.settings_battery_saver_desc_off)
                    },
                    checked = batterySaverEnabled,
                    onCheckedChange = onBatterySaverChange,
                    testTag = "battery_saver_switch"
                )
            }

            SettingsGroup(title = stringResource(R.string.settings_section_audio)) {
                SettingsSwitchRow(
                    icon = Icons.Default.VolumeUp,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.settings_audio_title),
                    subtitle = stringResource(R.string.settings_audio_desc),
                    checked = audioEnabled,
                    onCheckedChange = onAudioEnabledChange,
                    testTag = "audio_enabled_switch"
                )

                AnimatedVisibility(visible = audioEnabled) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSliderRow(
                            icon = Icons.Default.GraphicEq,
                            title = stringResource(R.string.settings_audio_offset),
                            valueLabel = "${audioSyncOffsetMs.toInt()} ms",
                            value = audioSyncOffsetMs,
                            onValueChange = onAudioSyncOffsetChange,
                            valueRange = -500f..500f,
                            steps = 19,
                            minLabel = "-500 ms",
                            maxLabel = "+500 ms",
                            testTag = "audio_sync_slider"
                        )
                    }
                }
            }

            SettingsGroup(title = stringResource(R.string.settings_section_remote)) {
                SettingsSliderRow(
                    icon = Icons.Default.Speed,
                    title = stringResource(R.string.settings_sensitivity),
                    valueLabel = String.format(Locale.US, "%.1fx", touchSensitivity),
                    value = touchSensitivity,
                    onValueChange = onTouchSensitivityChange,
                    valueRange = 0.5f..2.5f,
                    steps = 7,
                    minLabel = "0.5x",
                    maxLabel = "2.5x",
                    testTag = "sensitivity_slider"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    icon = Icons.Default.Vibration,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    title = stringResource(R.string.settings_haptics),
                    subtitle = stringResource(R.string.settings_haptics_desc),
                    checked = hapticsEnabled,
                    onCheckedChange = onHapticsChange,
                    testTag = "haptics_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    icon = Icons.Default.Mouse,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.settings_cursor_overlay),
                    subtitle = stringResource(R.string.settings_cursor_overlay_desc),
                    checked = showCursorOverlay,
                    onCheckedChange = onShowCursorOverlayChange,
                    testTag = "cursor_overlay_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    icon = Icons.Default.AccessibilityNew,
                    iconTint = if (accessibilityServiceRunning) StatusConnected else StatusConnecting,
                    title = stringResource(R.string.settings_global_control_title),
                    subtitle = if (accessibilityServiceRunning) {
                        stringResource(R.string.settings_global_control_desc_on)
                    } else {
                        stringResource(R.string.settings_global_control_desc_off)
                    },
                    checked = globalControlEnabled,
                    onCheckedChange = onGlobalControlChange,
                    testTag = "global_control_switch"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val badgeColor = if (accessibilityServiceRunning) StatusConnected else StatusConnecting
                    Surface(
                        shape = CircleShape,
                        color = badgeColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = if (accessibilityServiceRunning) {
                                stringResource(R.string.settings_accessibility_active)
                            } else {
                                stringResource(R.string.settings_accessibility_inactive)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenAccessibilitySettings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_accessibility_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessibilityNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.settings_open_accessibility),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            SettingsGroup(title = stringResource(R.string.settings_section_xiaomi)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val osColor = if (hyperOsCapabilities.isHyperOs) StatusConnected else MaterialTheme.colorScheme.primary
                    Surface(
                        shape = CircleShape,
                        color = osColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, osColor.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Smartphone,
                                contentDescription = null,
                                tint = osColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = hyperOsCapabilities.osVersionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = osColor
                            )
                        }
                    }

                    val focusColor = if (hyperOsCapabilities.hasFocusPermission && hyperOsCapabilities.notificationsAllowed) {
                        StatusConnected
                    } else {
                        StatusConnecting
                    }
                    Surface(
                        shape = CircleShape,
                        color = focusColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, focusColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = when {
                                hyperOsCapabilities.hasFocusPermission -> "Isla permitida"
                                hyperOsCapabilities.notificationsAllowed -> "Notif. OK"
                                else -> "Sin permiso"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = focusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                SettingsSwitchRow(
                    icon = Icons.Default.NotificationsActive,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.settings_hyperos_island_title),
                    subtitle = stringResource(R.string.settings_hyperos_island_desc),
                    checked = hyperOsIslandEnabled,
                    onCheckedChange = onHyperOsIslandChange,
                    testTag = "hyperos_island_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitchRow(
                    icon = Icons.Default.Widgets,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    title = stringResource(R.string.settings_island_preview_title),
                    subtitle = stringResource(R.string.settings_island_preview_desc),
                    checked = islandPreviewVisible,
                    onCheckedChange = onIslandPreviewChange,
                    testTag = "island_preview_switch"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onTestHyperOsIsland,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_hyperos_island_button")
                    ) {
                        Text(
                            text = stringResource(R.string.settings_test_island),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenNotificationSettings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_island_permissions_button")
                    ) {
                        Text(
                            text = stringResource(R.string.settings_notif_settings),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_smart_hub_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_smart_hub_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SettingsGroup(title = stringResource(R.string.settings_section_appearance)) {
                SettingsSwitchRow(
                    icon = if (darkThemeEnabled) Icons.Default.DarkMode else Icons.Default.LightMode,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.settings_dark_theme),
                    subtitle = stringResource(R.string.settings_dark_theme_desc),
                    checked = darkThemeEnabled,
                    onCheckedChange = onDarkThemeChange,
                    testTag = "dark_theme_switch"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DesktopWindows,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Host para PC (Windows)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Programa ligero .exe (TCP 45454) para control remoto",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenPcHostDialog,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_pc_host_dialog_button")
                    ) {
                        Text("Ver guía", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                content()
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SettingsSliderRow(
    icon: ImageVector,
    title: String,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    minLabel: String,
    maxLabel: String,
    testTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.testTag(testTag)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(minLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(maxLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
