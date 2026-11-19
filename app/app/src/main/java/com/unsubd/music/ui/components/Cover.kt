package com.unsubd.music.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.unsubd.music.data.ArtworkLoader
import com.unsubd.music.data.Song
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.OliveSurface
import com.unsubd.music.ui.theme.OliveSurface2

/**
 * The song's own embedded cover with an olive-gradient fallback so a
 * missing cover never shows an ugly empty box. Pass [size] for a fixed
 * square, or leave it null and control the box through [modifier].
 */
@Composable
fun Cover(
    song: Song?,
    modifier: Modifier = Modifier,
    size: Dp? = null,
    corner: Dp = 12.dp,
) {
    val context = LocalContext.current
    // produceState keeps its old value when the key changes — so we must
    // overwrite it from the NEW song inside the producer, otherwise the
    // previous song's cover sticks around forever.
    val art by produceState<Bitmap?>(initialValue = null, song?.id) {
        val s = song
        if (s == null) {
            value = null
            return@produceState
        }
        value = ArtworkLoader.cached(s.id) ?: ArtworkLoader.load(context, s)
    }

    val sizing = if (size != null) Modifier.size(size) else Modifier
    Box(
        modifier = modifier
            .then(sizing)
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(OliveSurface2, OliveSurface))),
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Bone.copy(alpha = 0.55f),
            modifier = Modifier
                .align(Alignment.Center)
                .then(
                    if (size != null) Modifier.size(size / 2.4f)
                    else Modifier.fillMaxSize(0.42f)
                ),
        )
        art?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = song?.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
