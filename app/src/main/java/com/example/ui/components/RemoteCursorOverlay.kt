package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.model.RemoteCursorState

/**
 * In-app visual cursor & feedback pulse when remote commands are received.
 * Keeps interaction strictly inside the app hierarchy (no AccessibilityService or SYSTEM_ALERT_WINDOW).
 */
@Composable
fun RemoteCursorOverlay(
    cursor: RemoteCursorState,
    modifier: Modifier = Modifier
) {
    val rippleProgress = remember { Animatable(1f) }
    val pointerColor = if (cursor.isRightClick) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.onPrimary

    LaunchedEffect(cursor.rippleCounter) {
        if (cursor.rippleCounter > 0) {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(1f, animationSpec = tween(durationMillis = 480))
        }
    }

    AnimatedVisibility(
        visible = cursor.visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(320)),
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = cursor.x.coerceIn(0.02f, 0.98f) * size.width
                val cy = cursor.y.coerceIn(0.02f, 0.98f) * size.height
                val center = Offset(cx, cy)

                if (rippleProgress.value < 1f) {
                    val radius = (14f + 46f * rippleProgress.value).dp.toPx()
                    drawCircle(
                        color = pointerColor.copy(alpha = (1f - rippleProgress.value) * 0.65f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                }

                drawCircle(
                    color = pointerColor.copy(alpha = 0.28f),
                    radius = 18.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = pointerColor,
                    radius = 7.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = borderColor,
                    radius = 7.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            if (cursor.lastActionLabel.isNotBlank()) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.9f),
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 8.dp)
                ) {
                    Text(
                        text = "Remoto: ${cursor.lastActionLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
