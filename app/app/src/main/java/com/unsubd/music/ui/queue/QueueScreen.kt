package com.unsubd.music.ui.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unsubd.music.MainViewModel
import com.unsubd.music.player.PlayerController
import com.unsubd.music.ui.components.Cover
import com.unsubd.music.ui.components.swipeDownToDismiss
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.Faint
import com.unsubd.music.ui.theme.OliveBg
import com.unsubd.music.ui.theme.OliveSurface
import com.unsubd.music.ui.theme.Subtle
import com.unsubd.music.ui.theme.TextWarm

@Composable
fun QueueScreen(vm: MainViewModel, onClose: () -> Unit) {
    val state by vm.playerState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    // dragging the header zone always goes back; dragging the list goes
    // back only once it is scrolled all the way to the top
    val headerPx = with(LocalDensity.current) { 150.dp.toPx() }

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
            .padding(top = 8.dp),
    ) {
        // top bar
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.KeyboardArrowDown, "close", tint = TextWarm)
            }
            Text(
                "Up Next",
                color = TextWarm, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            IconButton(onClick = { }) {
                Icon(Icons.Rounded.MoreVert, null, tint = Subtle)
            }
        }

        // now playing card
        Surface(
            color = OliveSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(14.dp),
            ) {
                Cover(song = state.current, size = 72.dp, corner = 14.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("NOW PLAYING", color = Bone, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text(
                        state.current?.title ?: "—",
                        color = TextWarm, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        state.current?.artist ?: "",
                        color = Subtle, fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { PlayerController.toggle() }) {
                    Icon(
                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        null, tint = TextWarm, modifier = Modifier.size(28.dp),
                    )
                }
            }
        }

        // header row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Text(
                "Next in queue",
                color = Subtle, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                "Clear",
                color = Bone, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { PlayerController.clearUpcoming() },
            )
        }

        // queue list
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            itemsIndexed(
                state.queue.drop(state.queueIndex + 1),
                key = { _, s -> s.id },
            ) { offset, song ->
                val realIndex = state.queueIndex + 1 + offset
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { PlayerController.playAt(realIndex) }
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                ) {
                    Cover(song = song, size = 48.dp, corner = 10.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title, color = TextWarm, fontSize = 16.sp,
                            fontWeight = FontWeight.Bold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            song.artist, color = Subtle, fontSize = 13.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(song.durationText, color = Faint, fontSize = 13.sp)
                    Icon(
                        Icons.Rounded.DragHandle, null, tint = Faint,
                        modifier = Modifier.padding(start = 8.dp).size(20.dp),
                    )
                }
            }
        }
    }
}
