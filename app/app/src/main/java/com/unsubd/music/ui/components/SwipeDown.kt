package com.unsubd.music.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.launch

/**
 * Makes a screen follow the finger when swiped down, and dismisses it once
 * dragged far enough — like YouTube Music's player sheet.
 *
 * Events are intercepted in the Initial pass BEFORE children see them, but
 * only once the gesture is clearly a downward drag, so taps, horizontal
 * seek-bar drags and normal list scrolling keep working untouched.
 *
 * @param canDrag  gate checked once per gesture with the touch-down position:
 *                 e.g. allow the dismiss drag from a header zone, or while a
 *                 lyrics list is scrolled all the way to the top.
 */
fun Modifier.swipeDownToDismiss(
    canDrag: (Offset) -> Boolean = { true },
    onDismiss: () -> Unit,
): Modifier = composed {
    val offsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    this
        .graphicsLayer {
            translationY = offsetY.value
            alpha = 1f - (offsetY.value / (size.height * 1.8f)).coerceIn(0f, 0.45f)
        }
        .pointerInput(canDrag) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                val allowed = canDrag(down.position)
                val slop = viewConfiguration.touchSlop
                var accum = 0f
                var dragging = false

                // follow the finger; only claim the gesture once it is
                // clearly a downward drag past touch slop
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                        ?: break
                    if (!change.pressed) break
                    val dy = change.positionChange().y

                    if (!dragging) {
                        accum += dy
                        when {
                            accum > slop && (allowed || offsetY.value > 0f) -> {
                                dragging = true
                                change.consume()
                                val start = accum - slop
                                scope.launch { offsetY.snapTo(offsetY.value + start) }
                            }
                            accum < -slop -> break // upward scroll — child's
                        }
                    } else {
                        change.consume()
                        scope.launch {
                            offsetY.snapTo((offsetY.value + dy).coerceAtLeast(0f))
                        }
                    }
                }

                if (!dragging && offsetY.value <= 0f) return@awaitEachGesture

                // finger up: dismiss if dragged far enough, else snap back
                val h = size.height.toFloat()
                if (offsetY.value > h * 0.22f) {
                    scope.launch {
                        offsetY.animateTo(h, tween(200))
                        onDismiss()
                    }
                } else {
                    scope.launch {
                        offsetY.animateTo(
                            0f,
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        )
                    }
                }
            }
        }
}
