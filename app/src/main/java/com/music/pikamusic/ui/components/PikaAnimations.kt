package com.music.pikamusic.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.pikamusic.data.settings.AppSettings

/**
 * Tactile bouncy spring press-scale animation for App UI cards, rows, pills,
 * and buttons. Uses [PointerEventPass.Initial] so it never interferes with
 * downstream clickable or scroll gestures.
 */
fun Modifier.pikaPressScale(
    enabled: Boolean = true,
    targetScale: Float = 0.968f,
): Modifier = composed {
    if (!enabled) return@composed this
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    if (reduceAnimation) return@composed this

    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pikaPressScale",
    )

    this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    pressed = event.changes.any { it.pressed }
                }
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

/**
 * Smooth ambient specular glare angle for Liquid Glass Studio highlights in App UI.
 */
@Composable
fun rememberLiquidGlassGlareAngle(active: Boolean = true): Float {
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    if (!active || reduceAnimation) return 45f
    val transition = rememberInfiniteTransition(label = "liquidGlassGlare")
    val angle by transition.animateFloat(
        initialValue = 25f,
        targetValue = 65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "liquidGlassGlareAngle",
    )
    return angle
}
