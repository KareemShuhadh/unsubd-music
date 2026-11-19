package com.unsubd.music.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Makes a screen follow the finger when swiped down, and dismisses it once
 * dragged far enough — like YouTube Music's player sheet.
 *
 * Events are intercepted in the Initial pass BEFORE children see them, but
 * only once the gesture is clearly a downward drag, so taps, horizontal
 * seek-bar drags and normal list scrolling keep working untouched.
 *
 * The drag offset is plain state updated synchronously inside the pointer
 * handler (no per-event coroutine launches) so the sheet tracks the finger
 * with zero latency; coroutines are only used for the release animations.
 *
 * @param canDrag  gate checked once per gesture with the touch-down position:
 *                 e.g. allow the dismiss drag from a header zone, or while a
 *                 lyrics list is scrolled all the way to the top.
 */
fun Modifier.swipeDownToDismiss(
    canDrag: (Offset) -> Boolean = { true },
    onDismiss: () -> Unit,
): Modifier = composed {
    var offsetY by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val currentCanDrag by rememberUpdatedState(canDrag)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var releaseJob by remember { mutableStateOf<Job?>(null) }

    this
        .graphicsLayer {
            // sheet stays fully opaque while it slides — no see-through
            translationY = offsetY
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                releaseJob?.cancel()
                val allowed = currentCanDrag(down.position)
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
                            accum > slop && (allowed || offsetY > 0f) -> {
                                dragging = true
                                change.consume()
                                offsetY = (offsetY + accum - slop).coerceAtLeast(0f)
                            }
                            accum < -slop -> break // upward scroll — child's
                        }
                    } else {
                        change.consume()
                        offsetY = (offsetY + dy).coerceAtLeast(0f)
                    }
                }

                if (!dragging && offsetY <= 0f) return@awaitEachGesture

                // finger up: dismiss if dragged far enough, else snap back
                val h = size.height.toFloat()
                if (offsetY > h * 0.22f) {
                    releaseJob = scope.launch {
                        animate(offsetY, h, animationSpec = tween(200)) { v, _ ->
                            offsetY = v
                        }
                        currentOnDismiss()
                    }
                } else if (offsetY > 0f) {
                    releaseJob = scope.launch {
                        animate(
                            offsetY, 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ) { v, _ -> offsetY = v }
                    }
                }
            }
        }
}
