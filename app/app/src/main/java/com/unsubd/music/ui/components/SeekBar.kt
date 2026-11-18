package com.unsubd.music.ui.components

import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.OliveSurface2
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Playback seek bar.
 *
 * While the user drags, the thumb follows the finger only — the live
 * playback position would otherwise fight the drag and make it jitter.
 * After release the thumb stays where it was dropped until the player
 * actually reaches that position, so there is no visible snap-back.
 */
@Composable
fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var overrideFraction by remember { mutableStateOf<Float?>(null) }
    val scope = rememberCoroutineScope()
    var snapJob by remember { mutableStateOf<Job?>(null) }

    val liveFraction = if (durationMs > 0)
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    // Release the held thumb once the real position catches up with it.
    LaunchedEffect(overrideFraction, liveFraction) {
        val held = overrideFraction ?: return@LaunchedEffect
        if (durationMs <= 0 ||
            abs(liveFraction - held) * durationMs < 1500f
        ) {
            snapJob?.cancel()
            overrideFraction = null
        }
    }

    Slider(
        value = overrideFraction ?: liveFraction,
        onValueChange = {
            snapJob?.cancel()
            overrideFraction = it
        },
        onValueChangeFinished = {
            overrideFraction?.let { onSeek((it * durationMs).toLong()) }
            // Safety net: if the player never reports the new position,
            // hand the thumb back to the live value after a moment.
            snapJob = scope.launch {
                delay(1200)
                overrideFraction = null
            }
        },
        modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = Bone,
            activeTrackColor = Bone,
            inactiveTrackColor = OliveSurface2,
        ),
    )
}
