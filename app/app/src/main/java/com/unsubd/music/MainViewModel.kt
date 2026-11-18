package com.unsubd.music

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.unsubd.music.data.ArtworkLoader
import com.unsubd.music.data.LibraryRepository
import com.unsubd.music.data.Playlist
import com.unsubd.music.data.PlaylistStore
import com.unsubd.music.data.Song
import com.unsubd.music.player.PlayerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = LibraryRepository(app)
    private val store = PlaylistStore.get(app)

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _favorites = MutableStateFlow<Set<Long>>(emptySet())
    val favorites: StateFlow<Set<Long>> = _favorites.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val playerState = PlayerController.state

    private var started = false

    init {
        store.onChange = {
            _favorites.value = store.favorites
            _playlists.value = store.playlists
        }
        _favorites.value = store.favorites
        _playlists.value = store.playlists
    }

    fun init() {
        if (started) return
        started = true
        PlayerController.connect(getApplication())
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _loading.value = true
            val loaded = repo.loadSongs()
            _songs.value = loaded
            _loading.value = false
            // extract each file's own embedded cover in the background
            ArtworkLoader.prewarm(getApplication(), loaded)
        }
    }

    fun setQuery(q: String) {
        _query.value = q
    }

    fun toggleFavorite(songId: Long) = store.toggleFavorite(songId)

    // ------------------------------------------------------------ playlists
    fun createPlaylist(name: String): Long = store.createPlaylist(name)

    fun deletePlaylist(id: Long) = store.deletePlaylist(id)

    fun addToPlaylist(playlistId: Long, songId: Long) =
        store.addToPlaylist(playlistId, songId)

    fun addToPlaylistAt(playlistId: Long, songId: Long, index: Int) =
        store.addToPlaylistAt(playlistId, songId, index)

    fun removeFromPlaylist(playlistId: Long, songId: Long) =
        store.removeFromPlaylist(playlistId, songId)

    fun playlist(id: Long): Playlist? = store.playlist(id)

    fun playAt(index: Int, source: List<Song> = _songs.value) {
        PlayerController.playQueue(source, index)
    }
}
