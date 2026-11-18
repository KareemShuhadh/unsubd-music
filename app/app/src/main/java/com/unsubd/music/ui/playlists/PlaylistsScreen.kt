package com.unsubd.music.ui.playlists

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unsubd.music.MainViewModel
import com.unsubd.music.data.PlaylistStore
import com.unsubd.music.ui.components.Cover
import com.unsubd.music.ui.theme.Bone
import com.unsubd.music.ui.theme.Faint
import com.unsubd.music.ui.theme.OliveSurface
import com.unsubd.music.ui.theme.Subtle
import com.unsubd.music.ui.theme.TextWarm

@Composable
fun PlaylistsScreen(
    vm: MainViewModel,
    onOpenPlaylist: (Long) -> Unit,
) {
    val songs by vm.songs.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }

    if (showCreate) {
        CreatePlaylistDialog(
            onDismiss = { showCreate = false },
            onCreate = { name ->
                val id = vm.createPlaylist(name)
                showCreate = false
                onOpenPlaylist(id)
            },
        )
    }

    Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Text(
                "Playlists",
                color = TextWarm, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // new playlist tile
            item(key = "new") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Faint),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.9f)
                        .clickable { showCreate = true },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Add, null, tint = Bone,
                            modifier = Modifier.height(48.dp).aspectRatio(1f),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("New playlist", color = TextWarm, fontSize = 16.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }

            // favourites — opens its own detail page, like any playlist
            item(key = "favorites") {
                val favSongs = songs.filter { it.id in favorites }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = OliveSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.9f)
                        .clickable { onOpenPlaylist(PlaylistStore.FAVORITES_ID) },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Favorite, null, tint = Bone,
                            modifier = Modifier.height(48.dp).aspectRatio(1f),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Favorites", color = TextWarm, fontSize = 16.sp,
                            fontWeight = FontWeight.Bold)
                        Text("${favSongs.size} songs", color = Subtle, fontSize = 12.sp)
                    }
                }
            }

            // user playlists
            items(playlists, key = { it.id }) { p ->
                val playlistSongs = songs.filter { it.id in p.songIds }
                Column(
                    modifier = Modifier.clickable { onOpenPlaylist(p.id) },
                ) {
                    if (playlistSongs.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = OliveSurface,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    p.name.take(1).uppercase(),
                                    color = Bone, fontSize = 40.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else {
                        Cover(
                            song = playlistSongs.first(),
                            corner = 16.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    }
                    Text(
                        p.name, color = TextWarm, fontSize = 15.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        "${playlistSongs.size} songs",
                        color = Faint, fontSize = 12.sp,
                    )
                }
            }
        }
    }
}
