package com.unsubd.music.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Playlist(
    val id: Long,
    val name: String,
    val songIds: List<Long>,
)

/**
 * Tiny JSON-backed store for favourites and playlists.
 * No database needed at this size — one file, rewritten on change.
 */
class PlaylistStore(context: Context) {

    companion object {
        /** Virtual playlist id used to open the Favorites detail screen. */
        const val FAVORITES_ID: Long = -1L

        @Volatile
        private var instance: PlaylistStore? = null

        /** Shared instance so the app, the widget and the service
         *  always see (and edit) the same favourites / playlists. */
        fun get(context: Context): PlaylistStore =
            instance ?: synchronized(this) {
                instance ?: PlaylistStore(context.applicationContext).also {
                    instance = it
                }
            }
    }

    private val file = File(context.filesDir, "playlists.json")

    var favorites: Set<Long> = emptySet()
        private set
    var playlists: List<Playlist> = emptyList()
        private set

    var onChange: (() -> Unit)? = null

    init {
        load()
    }

    // ---------------------------------------------------------- favourites
    fun toggleFavorite(songId: Long) {
        favorites = if (songId in favorites) favorites - songId else favorites + songId
        save()
    }

    // ---------------------------------------------------------- playlists
    fun createPlaylist(name: String): Long {
        val id = (playlists.maxOfOrNull { it.id } ?: 0L) + 1L
        playlists = playlists + Playlist(id, name.trim().ifEmpty { "My playlist" }, emptyList())
        save()
        return id
    }

    fun deletePlaylist(id: Long) {
        playlists = playlists.filterNot { it.id == id }
        save()
    }

    fun addToPlaylist(id: Long, songId: Long) {
        playlists = playlists.map {
            if (it.id == id && songId !in it.songIds) it.copy(songIds = it.songIds + songId)
            else it
        }
        save()
    }

    /** Re-inserts a song at its old position — used by the Undo snackbar. */
    fun addToPlaylistAt(id: Long, songId: Long, index: Int) {
        playlists = playlists.map {
            if (it.id == id && songId !in it.songIds) {
                val list = it.songIds.toMutableList()
                list.add(index.coerceIn(0, list.size), songId)
                it.copy(songIds = list)
            } else it
        }
        save()
    }

    fun removeFromPlaylist(id: Long, songId: Long) {
        playlists = playlists.map {
            if (it.id == id) it.copy(songIds = it.songIds - songId) else it
        }
        save()
    }

    fun playlist(id: Long): Playlist? = playlists.firstOrNull { it.id == id }

    // ---------------------------------------------------------- io
    private fun load() {
        val raw = runCatching { file.readText() }.getOrNull() ?: return
        runCatching {
            val root = JSONObject(raw)
            favorites = root.optJSONArray("favorites")
                ?.let { arr -> (0 until arr.length()).map { arr.getLong(it) }.toSet() }
                ?: emptySet()
            playlists = root.optJSONArray("playlists")
                ?.let { arr ->
                    (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        val ids = o.optJSONArray("songs")?.let { s ->
                            (0 until s.length()).map { s.getLong(it) }
                        } ?: emptyList()
                        Playlist(o.getLong("id"), o.getString("name"), ids)
                    }
                } ?: emptyList()
        }
    }

    private fun save() {
        val root = JSONObject()
        root.put("favorites", JSONArray(favorites.toList()))
        root.put("playlists", JSONArray(playlists.map { p ->
            JSONObject()
                .put("id", p.id)
                .put("name", p.name)
                .put("songs", JSONArray(p.songIds))
        }))
        runCatching { file.writeText(root.toString()) }
        onChange?.invoke()
    }
}
