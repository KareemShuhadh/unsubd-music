package com.unsubd.music.ui.playlists

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.unsubd.music.MainViewModel
import com.unsubd.music.data.PlaylistStore
import com.unsubd.music.player.PlayerController
import com.unsubd.music.ui.components.Cover
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.Faint
import com.unsubd.music.ui.theme.OliveBg
import com.unsubd.music.ui.theme.OliveSurface
import com.unsubd.music.ui.theme.Subtle
import com.unsubd.music.ui.theme.TextWarm
import kotlinx.coroutines.launch

@Composable
fun PlaylistDetailScreen(
    vm: MainViewModel,
    playlistId: Long,
    onClose: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val songs by vm.songs.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val playerState by vm.playerState.collectAsStateWithLifecycle()
    val isFavorites = playlistId == PlaylistStore.FAVORITES_ID
    val playlist = playlists.firstOrNull { it.id == playlistId }

    if (!isFavorites && playlist == null) {
        // deleted while open
        Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.ArrowBack, "back", tint = TextWarm)
            }
        }
        return
    }

    val title = if (isFavorites) "Favorites" else playlist!!.name
    val songIds: List<Long> =
        if (isFavorites) favorites.toList() else playlist!!.songIds
    val playlistSongs = songIds.mapNotNull { id -> songs.firstOrNull { it.id == id } }
    var confirmDelete by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    if (confirmDelete) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = OliveSurface,
            title = { Text("Delete playlist?", color = TextWarm, fontWeight = FontWeight.Bold) },
            text = {
                Text("\"$title\" will be removed. The songs stay in your library.",
                    color = Subtle)
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    vm.deletePlaylist(playlistId)
                    confirmDelete = false
                    onClose()
                }) { Text("Delete", color = Bone, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", color = Subtle)
                }
            },
        )
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
        // header
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.ArrowBack, "back", tint = TextWarm)
            }
            Spacer(Modifier.weight(1f))
            if (!isFavorites) {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Rounded.Delete, "delete playlist", tint = Subtle)
                }
            }
        }

        // title block
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            if (playlistSongs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(OliveSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isFavorites) {
                        Icon(Icons.Rounded.Favorite, null, tint = Bone,
                            modifier = Modifier.size(34.dp))
                    } else {
                        Text(
                            title.take(1).uppercase(),
                            color = Bone, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else {
                Cover(song = playlistSongs.first(), size = 72.dp, corner = 16.dp)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title, color = TextWarm, fontSize = 24.sp,
                    fontWeight = FontWeight.Bold, maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("${playlistSongs.size} songs", color = Subtle, fontSize = 14.sp)
            }
            if (playlistSongs.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Bone)
                        .clickable {
                            PlayerController.playQueue(playlistSongs, 0)
                            onOpenPlayer()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, "play", tint = OliveBg,
                        modifier = Modifier.size(28.dp))
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (playlistSongs.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.MusicNote, null, tint = Faint,
                    modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(16.dp))
                Text("Empty for now", color = TextWarm, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tap ⋮ next to any song in your library and choose \"Add to playlist\".",
                    color = Subtle, fontSize = 13.sp, textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                itemsIndexed(playlistSongs, key = { _, s -> s.id }) { index, song ->
                    var menuOpen by remember(song.id) { mutableStateOf(false) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                PlayerController.playQueue(playlistSongs, index)
                                onOpenPlayer()
                            }
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                    ) {
                        Cover(song = song, size = 52.dp, corner = 10.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                song.title,
                                color = if (song.id == playerState.current?.id) Bone
                                else TextWarm,
                                fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                song.artist, color = Subtle, fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(song.durationText, color = Faint, fontSize = 13.sp)
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Rounded.MoreVert, null, tint = Faint,
                                    modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                containerColor = OliveSurface,
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isFavorites) "Remove from Favorites"
                                            else "Remove from playlist",
                                            color = TextWarm,
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        if (isFavorites) {
                                            vm.toggleFavorite(song.id)
                                            scope.launch {
                                                val res = snackbar.showSnackbar(
                                                    "Removed from Favorites",
                                                    actionLabel = "Undo",
                                                    duration = SnackbarDuration.Short,
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    vm.toggleFavorite(song.id)
                                                }
                                            }
                                        } else {
                                            vm.removeFromPlaylist(playlistId, song.id)
                                            scope.launch {
                                                val res = snackbar.showSnackbar(
                                                    "Removed from \"$title\"",
                                                    actionLabel = "Undo",
                                                    duration = SnackbarDuration.Short,
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    vm.addToPlaylistAt(
                                                        playlistId, song.id, index)
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    SnackbarHost(
        hostState = snackbar,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 16.dp),
    ) { data ->
        Snackbar(
            data,
            containerColor = OliveSurface,
            contentColor = TextWarm,
            actionColor = Bone,
        )
    }
    }
}
