package com.unsubd.music.ui.lyrics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.unsubd.music.MainViewModel
import com.unsubd.music.data.Song
import com.unsubd.music.lyrics.LrcLine
import com.unsubd.music.lyrics.LrcParser
import com.unsubd.music.player.PlayerController
import com.unsubd.music.ui.components.Cover
import com.unsubd.music.ui.components.SeekBar
import com.unsubd.music.ui.components.swipeDownToDismiss
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.Faint
import com.unsubd.music.ui.theme.OliveBg
import com.unsubd.music.ui.theme.Subtle
import com.unsubd.music.ui.theme.TextWarm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface LyricsState {
    data object Loading : LyricsState
    data class Synced(val lines: List<LrcLine>) : LyricsState
    data class Plain(val lines: List<LrcLine>) : LyricsState
    data object None : LyricsState
}

@Composable
fun LyricsScreen(vm: MainViewModel, onClose: () -> Unit) {
    val state by vm.playerState.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val song = state.current

    var lyrics by remember(song?.id) { mutableStateOf<LyricsState>(LyricsState.Loading) }
    LaunchedEffect(song?.id) {
        lyrics = loadLyrics(song)
    }
    val listState = rememberLazyListState()
    // dragging the header zone always dismisses; dragging the lyrics list
    // dismisses only once it is scrolled all the way back to the top
    val headerPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        150.dp.toPx()
    }

    Column(
        Modifier
            .fillMaxSize()
            .swipeDownToDismiss(
                canDrag = { down ->
                    down.y <= headerPx ||
                        (listState.firstVisibleItemIndex == 0 &&
                            listState.firstVisibleItemScrollOffset == 0)
                },
                onDismiss = onClose,
            )
            .background(OliveBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 24.dp),
    ) {
        // collapsed header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Cover(song = song, size = 56.dp, corner = 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song?.title ?: "—", color = TextWarm, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song?.artist ?: "", color = Subtle, fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            song?.let { s ->
                val fav = s.id in favorites
                Icon(
                    if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    null, tint = if (fav) Bone else Subtle,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable { vm.toggleFavorite(s.id) },
                )
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Icon(Icons.Rounded.KeyboardArrowDown, "close", tint = Faint)
        }

        // lyrics body
        Box(Modifier.weight(1f)) {
            when (val l = lyrics) {
                LyricsState.Loading -> {}
                LyricsState.None -> NoLyrics()
                is LyricsState.Synced -> LyricsList(
                    lines = l.lines,
                    positionMs = state.positionMs,
                    approximate = false,
                    listState = listState,
                )
                is LyricsState.Plain -> LyricsList(
                    lines = LrcParser.estimated(l.lines, state.durationMs),
                    positionMs = state.positionMs,
                    approximate = true,
                    listState = listState,
                )
            }
        }

        // progress + compact controls
        SeekBar(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            onSeek = { PlayerController.seekTo(it) },
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(16.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                Icons.Rounded.Shuffle, null,
                tint = if (state.shuffle) Bone else Faint,
                modifier = Modifier.size(24.dp).clickable { PlayerController.toggleShuffle() },
            )
            Icon(
                Icons.Rounded.SkipPrevious, null, tint = TextWarm,
                modifier = Modifier.size(34.dp).clickable { PlayerController.previous() },
            )
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Bone)
                    .clickable { PlayerController.toggle() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    null, tint = OliveBg, modifier = Modifier.size(32.dp),
                )
            }
            Icon(
                Icons.Rounded.SkipNext, null, tint = TextWarm,
                modifier = Modifier.size(34.dp).clickable { PlayerController.next() },
            )
            val repeatIcon = when (state.repeatMode) {
                Player.REPEAT_MODE_ONE -> Icons.Rounded.RepeatOne
                else -> Icons.Rounded.Repeat
            }
            Icon(
                repeatIcon, null,
                tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) Bone else Faint,
                modifier = Modifier.size(24.dp).clickable { PlayerController.cycleRepeat() },
            )
        }
    }
}

@Composable
private fun LyricsList(
    lines: List<LrcLine>,
    positionMs: Long,
    approximate: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
) {
    val active = LrcParser.activeIndex(lines, positionMs)
    if (active >= 0) {
        LaunchedEffect(active) {
            listState.animateScrollToItem((active - 3).coerceAtLeast(0))
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 28.dp, vertical = 12.dp
        ),
    ) {
        itemsIndexed(lines) { i, line ->
            val isActive = i == active
            Text(
                line.text,
                color = if (isActive) Bone else Faint,
                fontSize = if (isActive) 24.sp else 20.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { PlayerController.seekTo(line.timeMs) }
                    .padding(vertical = 14.dp),
            )
        }
        item {
            Text(
                if (approximate)
                    "timings are estimated for this song — tap a line to jump around"
                else
                    "tap a line to jump to that moment",
                color = Faint, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun NoLyrics() {
    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.MusicNote, null, tint = Faint, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(16.dp))
        Text("No lyrics for this song yet", color = TextWarm, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Put a .lrc file with the same name next to the song — " +
                "the UNSUBD downloader does this automatically when lyrics exist.",
            color = Subtle, fontSize = 13.sp, textAlign = TextAlign.Center,
        )
    }
}

/** Looks for "<song>.lrc" next to the audio file. */
private suspend fun loadLyrics(song: Song?): LyricsState = withContext(Dispatchers.IO) {
    val path = song?.path ?: return@withContext LyricsState.None
    val audio = File(path)
    val lrc = File(audio.parentFile ?: return@withContext LyricsState.None,
        audio.nameWithoutExtension + ".lrc")
    if (!lrc.exists()) return@withContext LyricsState.None
    val raw = runCatching { lrc.readText() }.getOrNull()
        ?: return@withContext LyricsState.None
    LrcParser.parse(raw)?.let { return@withContext LyricsState.Synced(it) }
    val plain = LrcParser.parsePlain(raw)
    if (plain.isEmpty()) LyricsState.None else LyricsState.Plain(plain)
}
