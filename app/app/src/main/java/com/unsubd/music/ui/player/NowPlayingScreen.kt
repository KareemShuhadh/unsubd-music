package com.unsubd.music.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.unsubd.music.MainViewModel
import com.unsubd.music.data.asTimeText
import com.unsubd.music.player.PlayerController
import com.unsubd.music.ui.components.Cover
import com.unsubd.music.ui.components.SeekBar
import com.unsubd.music.ui.components.swipeDownToDismiss
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.Faint
import com.unsubd.music.ui.theme.OliveBg
import com.unsubd.music.ui.theme.OliveSurface
import com.unsubd.music.ui.theme.Subtle
import com.unsubd.music.ui.theme.TextWarm

@Composable
fun NowPlayingScreen(
    vm: MainViewModel,
    onClose: () -> Unit,
    onSwipeClose: () -> Unit = onClose,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    val state by vm.playerState.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val song = state.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .swipeDownToDismiss(onDismiss = onSwipeClose)
            .background(OliveBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp)
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        // top bar
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.KeyboardArrowDown, "close", tint = TextWarm)
            }
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("NOW PLAYING", color = Subtle, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(
                    song?.album ?: "",
                    color = TextWarm, fontSize = 13.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { }) {
                Icon(Icons.Rounded.MoreVert, null, tint = Subtle)
            }
        }

        Spacer(Modifier.height(12.dp))

        // hero cover
        Cover(
            song = song,
            corner = 24.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )

        Spacer(Modifier.height(24.dp))

        // title + favourite
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    song?.title ?: "—",
                    color = TextWarm, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song?.artist ?: "",
                    color = Subtle, fontSize = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            song?.let { s ->
                val fav = s.id in favorites
                Icon(
                    if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "favourite",
                    tint = if (fav) Bone else Subtle,
                    modifier = Modifier
                        .size(30.dp)
                        .clickable { vm.toggleFavorite(s.id) },
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // progress
        SeekBar(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            onSeek = { PlayerController.seekTo(it) },
        )
        Row {
            Text(state.positionMs.asTimeText(), color = Faint, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text(state.durationMs.asTimeText(), color = Faint, fontSize = 12.sp)
        }

        Spacer(Modifier.height(8.dp))

        // main controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                Icons.Rounded.Shuffle, "shuffle",
                tint = if (state.shuffle) Bone else Faint,
                modifier = Modifier
                    .size(26.dp)
                    .clickable { PlayerController.toggleShuffle() },
            )
            Icon(
                Icons.Rounded.SkipPrevious, "previous",
                tint = TextWarm,
                modifier = Modifier
                    .size(40.dp)
                    .clickable { PlayerController.previous() },
            )
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Bone)
                    .clickable { PlayerController.toggle() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "play/pause",
                    tint = OliveBg,
                    modifier = Modifier.size(40.dp),
                )
            }
            Icon(
                Icons.Rounded.SkipNext, "next",
                tint = TextWarm,
                modifier = Modifier
                    .size(40.dp)
                    .clickable { PlayerController.next() },
            )
            val repeatIcon = when (state.repeatMode) {
                Player.REPEAT_MODE_ONE -> Icons.Rounded.RepeatOne
                else -> Icons.Rounded.Repeat
            }
            Icon(
                repeatIcon, "repeat",
                tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) Bone else Faint,
                modifier = Modifier
                    .size(26.dp)
                    .clickable { PlayerController.cycleRepeat() },
            )
        }

        Spacer(Modifier.weight(1f))

        // secondary row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                Icons.Rounded.QueueMusic, "queue",
                tint = Subtle,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(26.dp)
                    .clickable(onClick = onOpenQueue),
            )
            Spacer(Modifier.weight(1f))
            Surface(
                color = OliveSurface,
                shape = RoundedCornerShape(50),
                modifier = Modifier.clickable(onClick = onOpenLyrics),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Notes, null, tint = Bone, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Lyrics", color = TextWarm, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.weight(1f))
            Icon(
                Icons.Rounded.KeyboardArrowUp, "lyrics",
                tint = Subtle,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(26.dp)
                    .clickable(onClick = onOpenLyrics),
            )
        }
    }
}
