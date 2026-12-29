package com.unsubd.music.ui.library

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unsubd.music.MainViewModel
import com.unsubd.music.data.HomeServerMonitor
import com.unsubd.music.data.Song
import com.unsubd.music.player.PlayerController
import com.unsubd.music.ui.components.Cover
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.Faint
import com.unsubd.music.ui.theme.OliveSurface
import com.unsubd.music.ui.theme.Subtle
import com.unsubd.music.ui.theme.TextWarm

@Composable
fun LibraryScreen(vm: MainViewModel, onOpenPlayer: () -> Unit) {
    val context = LocalContext.current
    val songs by vm.songs.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val playerState by vm.playerState.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    var searchOpen by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var songToAdd by remember { mutableStateOf<Song?>(null) }

    songToAdd?.let { song ->
        com.unsubd.music.ui.playlists.AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { songToAdd = null },
            onSelect = { p ->
                if (song.id in p.songIds) {
                    Toast.makeText(context,
                        "Already in \"${p.name}\"", Toast.LENGTH_SHORT).show()
                } else {
                    vm.addToPlaylist(p.id, song.id)
                    Toast.makeText(context,
                        "Added to \"${p.name}\"", Toast.LENGTH_SHORT).show()
                }
                songToAdd = null
            },
            onCreateNew = { name ->
                val id = vm.createPlaylist(name)
                vm.addToPlaylist(id, song.id)
                Toast.makeText(context,
                    "Added to new playlist \"$name\"", Toast.LENGTH_SHORT).show()
                songToAdd = null
            },
        )
    }

    Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
        // header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            if (searchOpen) {
                TextField(
                    value = query,
                    onValueChange = vm::setQuery,
                    placeholder = { Text("Search songs…", color = Faint) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = OliveSurface,
                        unfocusedContainerColor = OliveSurface,
                        focusedTextColor = TextWarm,
                        unfocusedTextColor = TextWarm,
                        cursorColor = Bone,
                        focusedIndicatorColor = Bone,
                        unfocusedIndicatorColor = Faint,
                    ),
                )
                IconButton(onClick = { searchOpen = false; vm.setQuery("") }) {
                    Icon(Icons.Rounded.Close, null, tint = TextWarm)
                }
            } else {
                Text(
                    "Your Library",
                    color = TextWarm,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { searchOpen = true }) {
                    Icon(Icons.Rounded.Search, null, tint = TextWarm)
                }
            }
        }

        // tabs
        Row(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
            listOf("Songs", "Albums", "Artists").forEachIndexed { i, name ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .padding(end = 32.dp)
                        .clickable { tab = i },
                ) {
                    Text(
                        name,
                        color = if (tab == i) TextWarm else Faint,
                        fontSize = 17.sp,
                        fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                    )
                    if (tab == i) {
                        Box(
                            Modifier
                                .padding(top = 4.dp)
                                .width(28.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Bone)
                        )
                    }
                }
            }
        }

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Bone)
            }
            songs.isEmpty() -> EmptyLibrary()
            else -> when (tab) {
                0 -> SongsTab(songs, query, playerState.current?.id, onOpenPlayer,
                    onAddToPlaylist = { songToAdd = it })
                1 -> AlbumsTab(songs, onOpenPlayer)
                else -> ArtistsTab(songs, onOpenPlayer)
            }
        }
    }
}

@Composable
private fun EmptyLibrary() {
    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.MusicNote, null, tint = Faint, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(16.dp))
        Text("No music here yet", color = TextWarm, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Download songs with the UNSUBD downloader and copy them to this phone — " +
                "they will show up here with covers and lyrics.",
            color = Subtle, fontSize = 14.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SongsTab(
    songs: List<Song>,
    query: String,
    playingId: Long?,
    onOpenPlayer: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
) {
    val filtered = remember(songs, query) {
        if (query.isBlank()) songs
        else songs.filter {
            it.title.contains(query, true) ||
                it.artist.contains(query, true) ||
                it.album.contains(query, true)
        }
    }
    val serverReachable by HomeServerMonitor.reachable.collectAsStateWithLifecycle()
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        itemsIndexed(filtered, key = { _, s -> s.id }) { _, song ->
            SongRow(
                song = song,
                playing = song.id == playingId,
                serverOffline = song.isRemote && serverReachable == false,
                onClick = {
                    PlayerController.playQueue(filtered, filtered.indexOf(song))
                    onOpenPlayer()
                },
                onAddToPlaylist = { onAddToPlaylist(song) },
            )
        }
    }
}

@Composable
fun SongRow(
    song: Song,
    playing: Boolean,
    onClick: () -> Unit,
    onAddToPlaylist: (() -> Unit)? = null,
    /** Remote song whose server is unreachable right now — shown dimmed. */
    serverOffline: Boolean = false,
) {
    var menuOpen by remember(song.id) { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (serverOffline) 0.45f else 1f)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Cover(song = song, size = 52.dp, corner = 10.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                color = if (playing) Bone else TextWarm,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                song.artist,
                color = Subtle,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (playing) {
            // tiny equaliser bars
            Row(Modifier.padding(end = 10.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                listOf(10, 16, 7).forEach { h ->
                    Box(
                        Modifier
                            .width(3.dp)
                            .height(h.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Bone)
                    )
                }
            }
        }
        if (song.isRemote) {
            Icon(
                Icons.Rounded.Cloud, "from home server",
                tint = if (serverOffline) Faint else Bone,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(16.dp),
            )
        }
        Text(song.durationText, color = Faint, fontSize = 13.sp)
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Rounded.MoreVert, null, tint = Faint, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = OliveSurface,
            ) {
                if (onAddToPlaylist != null) {
                    DropdownMenuItem(
                        text = { Text("Add to playlist", color = TextWarm) },
                        onClick = {
                            menuOpen = false
                            onAddToPlaylist()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumsTab(songs: List<Song>, onOpenPlayer: () -> Unit) {
    val albums = remember(songs) { songs.groupBy { it.albumId }.values.toList() }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(albums, key = { it.first().albumId }) { albumSongs ->
            val first = albumSongs.first()
            Column(
                Modifier.clickable {
                    PlayerController.playQueue(albumSongs, 0)
                    onOpenPlayer()
                }
            ) {
                Cover(
                    song = first,
                    corner = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
                Text(
                    first.album, color = TextWarm, fontSize = 15.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "${first.artist} · ${albumSongs.size} songs",
                    color = Faint, fontSize = 12.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ArtistsTab(songs: List<Song>, onOpenPlayer: () -> Unit) {
    val artists = remember(songs) { songs.groupBy { it.artist }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        items(artists.entries.toList(), key = { it.key }) { (name, artistSongs) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        PlayerController.playQueue(artistSongs, 0)
                        onOpenPlayer()
                    }
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(OliveSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name.take(1).uppercase(),
                        color = Bone,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(name, color = TextWarm, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("${artistSongs.size} songs", color = Faint, fontSize = 13.sp)
                }
            }
        }
    }
}
