package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.integration.LiveSessionSummary
import com.example.model.ConnectionState
import com.example.ui.theme.StatusBatterySaver
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusConnecting

/**
 * Interactive HyperOS Super Island-style capsule preview inside the app.
 * Tapping the pill expands it into quick controls for Remote Pad, ECO mode, and Disconnect.
 */
@Composable
fun HyperOsIslandPill(
    session: LiveSessionSummary,
    onOpenRemote: () -> Unit,
    onToggleEco: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val accent = when {
        session.batterySaverEnabled -> StatusBatterySaver
        session.connectionState == ConnectionState.CONNECTED -> StatusConnected
        session.connectionState == ConnectionState.CONNECTING ||
            session.connectionState == ConnectionState.RECONNECTING -> StatusConnecting
        else -> MaterialTheme.colorScheme.primary
    }

    val statusTitle = when {
        session.connectionState == ConnectionState.CONNECTED && session.isSystemCast ->
            "Cast OS · ${session.targetLabel}"
        session.connectionState == ConnectionState.CONNECTED ->
            session.targetLabel
        session.connectionState == ConnectionState.HOSTING ->
            "Receptor TV activo"
        session.connectionState == ConnectionState.CONNECTING ->
            "Enlazando..."
        session.connectionState == ConnectionState.RECONNECTING ->
            "Reconectando..."
        else -> "HyperIsland lista"
    }

    val rightBadge = when {
        session.batterySaverEnabled -> "ECO"
        session.pingMs != null -> "${session.pingMs} ms"
        session.isSystemCast -> "CAST"
        session.isSocketActive -> "TCP"
        else -> session.fpsLabel
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(if (expanded) 24.dp else 99.dp),
            color = Color(0xFF06090F),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            tonalElevation = 8.dp,
            modifier = Modifier
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .clip(RoundedCornerShape(if (expanded) 24.dp else 99.dp))
                .clickable { expanded = !expanded }
                .testTag("hyperos_island_pill")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cast,
                            contentDescription = "HyperOS Island",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = accent.copy(alpha = 0.2f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = rightBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${session.fpsLabel} · ${session.bitrateLabel}" +
                                (session.resolutionLabel?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    expanded = false
                                    onOpenRemote()
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                shape = CircleShape,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("island_open_remote_button")
                            ) {
                                Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Control", style = MaterialTheme.typography.labelMedium)
                            }
                            FilledTonalButton(
                                onClick = onToggleEco,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (session.batterySaverEnabled) {
                                        StatusBatterySaver.copy(alpha = 0.25f)
                                    } else {
                                        Color(0xFF1E293B)
                                    },
                                    contentColor = if (session.batterySaverEnabled) {
                                        StatusBatterySaver
                                    } else {
                                        Color.White
                                    }
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("island_toggle_eco_button")
                            ) {
                                Icon(Icons.Default.BatterySaver, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (session.batterySaverEnabled) "ECO" else "60f",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            if (session.isActive) {
                                FilledTonalButton(
                                    onClick = {
                                        expanded = false
                                        onDisconnect()
                                    },
                                    contentPadding = PaddingValues(0.dp),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color(0xFF3F1D2B),
                                        contentColor = Color(0xFFFB7185)
                                    ),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("island_disconnect_button")
                                ) {
                                    Icon(
                                        Icons.Default.LinkOff,
                                        contentDescription = "Desconectar",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
