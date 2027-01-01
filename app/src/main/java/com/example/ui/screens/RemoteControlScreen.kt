package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CommandDirection
import com.example.model.ConnectionState
import com.example.model.DeviceInfo
import com.example.model.RemoteCommand
import com.example.model.RemoteEventLog
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnecting
import kotlinx.coroutines.launch
import java.util.Locale

private enum class PadMode { TRACKPAD, DPAD }

@Composable
fun RemoteControlScreen(
    connectionState: ConnectionState,
    connectedDevice: DeviceInfo?,
    isSocketActive: Boolean,
    touchSensitivity: Float,
    hapticsEnabled: Boolean,
    remoteLogs: List<RemoteEventLog>,
    onSendCommand: (RemoteCommand) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var padMode by remember { mutableStateOf(PadMode.TRACKPAD) }

    val dispatch: (RemoteCommand, Boolean) -> Unit = { cmd, strongHaptic ->
        if (hapticsEnabled) {
            haptics.performHapticFeedback(
                if (strongHaptic) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
        onSendCommand(cmd)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val isWide = maxWidth >= 700.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (isWide) 1040.dp else 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                RemoteSessionBanner(
                    connectionState = connectionState,
                    connectedDevice = connectedDevice,
                    isSocketActive = isSocketActive,
                    sensitivity = touchSensitivity
                )

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1.1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PadModeSwitcher(
                                padMode = padMode,
                                onSelect = { padMode = it }
                            )
                            PadArea(
                                padMode = padMode,
                                touchSensitivity = touchSensitivity,
                                onDispatch = dispatch
                            )
                            NavigationButtonsRow(onDispatch = dispatch)
                        }

                        Column(
                            modifier = Modifier.weight(0.9f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            KeyboardControlCard(onDispatch = dispatch)
                            MediaControlsCard(onDispatch = dispatch)
                            CommandActivityCard(
                                logs = remoteLogs,
                                onClear = onClearLogs
                            )
                        }
                    }
                } else {
                    PadModeSwitcher(
                        padMode = padMode,
                        onSelect = { padMode = it }
                    )
                    PadArea(
                        padMode = padMode,
                        touchSensitivity = touchSensitivity,
                        onDispatch = dispatch
                    )
                    NavigationButtonsRow(onDispatch = dispatch)
                    KeyboardControlCard(onDispatch = dispatch)
                    MediaControlsCard(onDispatch = dispatch)
                    CommandActivityCard(
                        logs = remoteLogs,
                        onClear = onClearLogs
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun RemoteSessionBanner(
    connectionState: ConnectionState,
    connectedDevice: DeviceInfo?,
    isSocketActive: Boolean,
    sensitivity: Float
) {
    val isLive = connectionState == ConnectionState.CONNECTED
    val dotColor = when {
        isLive && isSocketActive -> StatusConnected
        isLive -> StatusConnecting
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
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
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column {
                    Text(
                        text = stringResource(R.string.remote_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (connectedDevice != null && isLive) {
                            stringResource(R.string.remote_subtitle_connected, connectedDevice.name)
                        } else {
                            stringResource(R.string.remote_subtitle_preview)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = String.format(Locale.US, "%.1fx", sensitivity),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun PadModeSwitcher(
    padMode: PadMode,
    onSelect: (PadMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PadTabButton(
                label = stringResource(R.string.remote_tab_trackpad),
                icon = Icons.Default.TouchApp,
                selected = padMode == PadMode.TRACKPAD,
                tag = "pad_mode_trackpad",
                modifier = Modifier.weight(1f),
                onClick = { onSelect(PadMode.TRACKPAD) }
            )
            PadTabButton(
                label = stringResource(R.string.remote_tab_dpad),
                icon = Icons.Default.Gamepad,
                selected = padMode == PadMode.DPAD,
                tag = "pad_mode_dpad",
                modifier = Modifier.weight(1f),
                onClick = { onSelect(PadMode.DPAD) }
            )
        }
    }
}

@Composable
private fun PadTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "pad_tab_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "pad_tab_fg"
    )

    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun PadArea(
    padMode: PadMode,
    touchSensitivity: Float,
    onDispatch: (RemoteCommand, Boolean) -> Unit
) {
    AnimatedContent(
        targetState = padMode,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
        label = "pad_mode_transition"
    ) { mode ->
        when (mode) {
            PadMode.TRACKPAD -> InteractiveTrackpadCard(
                sensitivity = touchSensitivity,
                onDispatch = onDispatch
            )
            PadMode.DPAD -> TvDPadCard(onDispatch = onDispatch)
        }
    }
}

@Composable
private fun InteractiveTrackpadCard(
    sensitivity: Float,
    onDispatch: (RemoteCommand, Boolean) -> Unit
) {
    var cursorX by remember { mutableFloatStateOf(0.5f) }
    var cursorY by remember { mutableFloatStateOf(0.5f) }
    var surfaceSize by remember { mutableStateOf(IntSize(1, 1)) }
    val ripple = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    val accentColor = MaterialTheme.colorScheme.primary
    val glowColor = MaterialTheme.colorScheme.secondary

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Main Trackpad surface
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface,
                                MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                    .onSizeChanged { surfaceSize = it }
                    .pointerInput(sensitivity) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val w = surfaceSize.width.coerceAtLeast(1).toFloat()
                            val h = surfaceSize.height.coerceAtLeast(1).toFloat()
                            val dxNorm = (dragAmount.x / w) * sensitivity
                            val dyNorm = (dragAmount.y / h) * sensitivity
                            cursorX = (cursorX + dxNorm).coerceIn(0f, 1f)
                            cursorY = (cursorY + dyNorm).coerceIn(0f, 1f)
                            onDispatch(
                                RemoteCommand.TouchMove(
                                    dx = dragAmount.x * sensitivity,
                                    dy = dragAmount.y * sensitivity,
                                    nx = cursorX,
                                    ny = cursorY
                                ),
                                false
                            )
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                scope.launch {
                                    ripple.snapTo(0f)
                                    ripple.animateTo(1f, tween(340))
                                }
                                onDispatch(RemoteCommand.Tap(cursorX, cursorY), false)
                            },
                            onDoubleTap = {
                                scope.launch {
                                    ripple.snapTo(0f)
                                    ripple.animateTo(1f, tween(380))
                                }
                                onDispatch(RemoteCommand.Tap(cursorX, cursorY, isDoubleTap = true), true)
                            },
                            onLongPress = {
                                scope.launch {
                                    ripple.snapTo(0f)
                                    ripple.animateTo(1f, tween(420))
                                }
                                onDispatch(RemoteCommand.Tap(cursorX, cursorY, isRightClick = true), true)
                            }
                        )
                    }
                    .testTag("interactive_trackpad_surface")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stepX = size.width / 8f
                    val stepY = size.height / 6f
                    for (i in 1 until 8) {
                        drawLine(
                            color = gridColor,
                            start = Offset(stepX * i, 0f),
                            end = Offset(stepX * i, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    for (j in 1 until 6) {
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, stepY * j),
                            end = Offset(size.width, stepY * j),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val cx = cursorX * size.width
                    val cy = cursorY * size.height

                    // Crosshair lines
                    drawLine(
                        color = accentColor.copy(alpha = 0.22f),
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = accentColor.copy(alpha = 0.22f),
                        start = Offset(0f, cy),
                        end = Offset(size.width, cy),
                        strokeWidth = 1.dp.toPx()
                    )

                    if (ripple.value < 1f) {
                        drawCircle(
                            color = glowColor.copy(alpha = (1f - ripple.value) * 0.7f),
                            radius = (12f + 44f * ripple.value).dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }

                    drawCircle(
                        color = accentColor.copy(alpha = 0.22f),
                        radius = 18.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = accentColor,
                        radius = 6.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = String.format(Locale.US, "X %.2f · Y %.2f", cursorX, cursorY),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.remote_touchpad_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }

            // Vertical Scroll Rail
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            onDispatch(RemoteCommand.Scroll(dragAmount * 1.6f), false)
                        }
                    }
                    .testTag("trackpad_scroll_rail"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 18.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Scroll arriba",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "S\nC\nR\nO\nL\nL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Scroll abajo",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Left / Right mouse button strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onDispatch(RemoteCommand.Tap(cursorX, cursorY), true) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("trackpad_left_click")
            ) {
                Text("Clic izq.", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = { onDispatch(RemoteCommand.Tap(cursorX, cursorY, isRightClick = true), true) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("trackpad_right_click")
            ) {
                Text(stringResource(R.string.remote_right_click), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun TvDPadCard(
    onDispatch: (RemoteCommand, Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(276.dp),
            contentAlignment = Alignment.Center
        ) {
            // Outer circular bezel
            Box(
                modifier = Modifier
                    .size(236.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), CircleShape)
            ) {
                IconButton(
                    onClick = { onDispatch(RemoteCommand.NavAction("DPAD_UP"), true) },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .size(64.dp)
                        .testTag("dpad_up_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Arriba",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(
                    onClick = { onDispatch(RemoteCommand.NavAction("DPAD_DOWN"), true) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .size(64.dp)
                        .testTag("dpad_down_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Abajo",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(
                    onClick = { onDispatch(RemoteCommand.NavAction("DPAD_LEFT"), true) },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 8.dp)
                        .size(64.dp)
                        .testTag("dpad_left_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Izquierda",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(
                    onClick = { onDispatch(RemoteCommand.NavAction("DPAD_RIGHT"), true) },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .size(64.dp)
                        .testTag("dpad_right_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Derecha",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(34.dp)
                    )
                }

                // Center OK Button
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(86.dp)
                        .clip(CircleShape)
                        .clickable { onDispatch(RemoteCommand.NavAction("DPAD_OK"), true) }
                        .testTag("dpad_ok_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "OK",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavigationButtonsRow(
    onDispatch: (RemoteCommand, Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NavActionPill(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            label = stringResource(R.string.remote_back),
            tag = "remote_nav_back",
            modifier = Modifier.weight(1f),
            onClick = { onDispatch(RemoteCommand.NavAction("BACK"), true) }
        )
        NavActionPill(
            icon = Icons.Default.Home,
            label = stringResource(R.string.remote_home),
            tag = "remote_nav_home",
            modifier = Modifier.weight(1f),
            onClick = { onDispatch(RemoteCommand.NavAction("HOME"), true) }
        )
        NavActionPill(
            icon = Icons.Default.Apps,
            label = stringResource(R.string.remote_recents),
            tag = "remote_nav_menu",
            modifier = Modifier.weight(1f),
            onClick = { onDispatch(RemoteCommand.NavAction("MENU"), true) }
        )
    }
}

@Composable
private fun NavActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun KeyboardControlCard(
    onDispatch: (RemoteCommand, Boolean) -> Unit
) {
    var text by remember { mutableStateOf("") }
    val sendText = {
        if (text.isNotEmpty()) {
            onDispatch(RemoteCommand.TextInput(text), false)
            text = ""
        }
    }

    val shortcuts = listOf(
        "ENTER" to "Enter",
        "BACKSPACE" to "Borrar",
        "SPACE" to "Espacio",
        "TAB" to "Tab",
        "ESC" to "Esc",
        "CTRL+C" to "Ctrl+C",
        "CTRL+V" to "Ctrl+V",
        "CTRL+A" to "Ctrl+A",
        "ALT+TAB" to "Alt+Tab",
        "F5" to "F5"
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Keyboard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.remote_keyboard_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.remote_keyboard_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendText() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remote_keyboard_input")
                )
                Button(
                    onClick = sendText,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("remote_keyboard_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.action_send),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onDispatch(RemoteCommand.KeyPress("BACKSPACE"), false) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("key_backspace_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Borrar", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = { onDispatch(RemoteCommand.KeyPress("ENTER"), true) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("key_enter_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardReturn, contentDescription = "Enter", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Enter", style = MaterialTheme.typography.labelLarge)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shortcuts) { (code, label) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onDispatch(RemoteCommand.KeyPress(code), false) }
                            .testTag("shortcut_key_${code.lowercase(Locale.ROOT)}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaControlsCard(
    onDispatch: (RemoteCommand, Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.remote_media_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = { onDispatch(RemoteCommand.MediaAction("PREV"), false) },
                    modifier = Modifier.testTag("media_prev_button")
                ) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Anterior")
                }
                FilledTonalIconButton(
                    onClick = { onDispatch(RemoteCommand.MediaAction("PLAY_PAUSE"), true) },
                    modifier = Modifier.testTag("media_play_pause_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Reproducir o pausar")
                }
                FilledTonalIconButton(
                    onClick = { onDispatch(RemoteCommand.MediaAction("NEXT"), false) },
                    modifier = Modifier.testTag("media_next_button")
                ) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Siguiente")
                }
                FilledTonalIconButton(
                    onClick = { onDispatch(RemoteCommand.MediaAction("MUTE"), true) },
                    modifier = Modifier.testTag("media_mute_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Silenciar")
                }
                FilledTonalIconButton(
                    onClick = { onDispatch(RemoteCommand.MediaAction("VOL_DOWN"), false) },
                    modifier = Modifier.testTag("media_vol_down_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "Bajar volumen")
                }
                FilledTonalIconButton(
                    onClick = { onDispatch(RemoteCommand.MediaAction("VOL_UP"), false) },
                    modifier = Modifier.testTag("media_vol_up_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Subir volumen")
                }
            }
        }
    }
}

@Composable
private fun CommandActivityCard(
    logs: List<RemoteEventLog>,
    onClear: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.remote_log_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("clear_remote_logs_button")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_clear_log),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (logs.isEmpty()) {
                Text(
                    text = stringResource(R.string.remote_log_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    logs.take(5).forEach { entry ->
                        val isInbound = entry.direction == CommandDirection.INBOUND
                        val badgeColor = when {
                            isInbound -> StatusConnected
                            entry.deliveredOverSocket -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (isInbound) "RX" else if (entry.deliveredOverSocket) "TX" else "SIM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = entry.summary,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = entry.timestampLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
