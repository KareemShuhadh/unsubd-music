package com.unsubd.music.player

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.unsubd.music.data.ArtworkLoader
import com.unsubd.music.data.LibraryRepository
import com.unsubd.music.data.PlaylistStore
import com.unsubd.music.data.Song
import com.unsubd.music.widget.UnsubdWidgetProvider
import com.unsubd.music.widget.WidgetStore
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking

/**
 * Keeps playback alive in the background, powers the system notification and
 * exposes the library to Google Assistant / Gemini (voice control) and any
 * other external media browser (e.g. Android Auto).
 *
 * This is a [MediaLibraryService]: on top of the normal playback session it
 * serves a browsable tree (Songs / Playlists / Favorites) and resolves voice
 * requests like "play <song> on UNSUBD" through [onSetMediaItems].
 */
class PlaybackService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private lateinit var repository: LibraryRepository
    private val ioExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate() {
        super.onCreate()
        repository = LibraryRepository(this)
        val player = ExoPlayer.Builder(this).build()
        // Audio focus: duck (lower volume) when navigation/apps speak,
        // pause on full focus loss, resume afterwards — like Spotify/YTMusic.
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            /* handleAudioFocus = */ true,
        )
        // pause when headphones are unplugged
        player.setHandleAudioBecomingNoisy(true)
        player.addListener(widgetSync)
        mediaSession = MediaLibrarySession.Builder(this, player, LibraryCallback()).build()
    }

    /** Mirrors every meaningful player change into the home-screen widget. */
    private val widgetSync = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val interesting = events.containsAny(
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_IS_PLAYING_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_POSITION_DISCONTINUITY,
            )
            if (interesting) syncWidget(player)
        }

        /** A remote song failed over the network → alert the server monitor. */
        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            val scheme = mediaSession?.player?.currentMediaItem
                ?.localConfiguration?.uri?.scheme
            if (scheme == "http" || scheme == "https") {
                com.unsubd.music.data.HomeServerMonitor.onPlaybackNetworkError(
                    this@PlaybackService
                )
            }
        }
    }

    private fun syncWidget(player: Player) {
        val item = player.currentMediaItem
        val meta = item?.mediaMetadata
        UnsubdWidgetProvider.push(
            context = this,
            songId = item?.mediaId ?: "",
            title = meta?.title?.toString() ?: "",
            artist = meta?.artist?.toString() ?: "",
            playing = player.isPlaying,
            artwork = meta?.artworkUri,
        )
        // persist the queue so the widget can restart playback after process death
        if (player.mediaItemCount > 0) {
            val items = (0 until player.mediaItemCount).map { i ->
                val mi = player.getMediaItemAt(i)
                WidgetStore.SavedItem(
                    mediaId = mi.mediaId,
                    uri = mi.localConfiguration?.uri?.toString() ?: "",
                    title = mi.mediaMetadata.title?.toString() ?: "",
                    artist = mi.mediaMetadata.artist?.toString() ?: "",
                    album = mi.mediaMetadata.albumTitle?.toString() ?: "",
                    art = mi.mediaMetadata.artworkUri?.toString() ?: "",
                )
            }.filter { it.uri.isNotEmpty() }
            WidgetStore.saveQueue(
                this, items,
                player.currentMediaItemIndex.coerceAtLeast(0),
                player.currentPosition.coerceAtLeast(0),
            )
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession

    override fun onDestroy() {
        mediaSession?.run {
            player.removeListener(widgetSync)
            player.release()
            release()
        }
        mediaSession = null
        ioExecutor.shutdown()
        super.onDestroy()
    }

    // ------------------------------------------------------------ library

    /** Browsable tree + voice search served to Assistant/Gemini and Auto. */
    private inner class LibraryCallback : MediaLibrarySession.Callback {

        /** Runs library IO off the main thread. */
        private fun <T> onIo(block: () -> LibraryResult<T>): ListenableFuture<LibraryResult<T>> {
            val future = SettableFuture.create<LibraryResult<T>>()
            ioExecutor.execute {
                runCatching { block() }
                    .onSuccess { future.set(it) }
                    .onFailure { future.setException(it) }
            }
            return future
        }

        private fun folder(id: String, title: String): MediaItem = MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build()
            )
            .build()

        private fun playable(s: Song): MediaItem = MediaItem.Builder()
            .setMediaId(s.id.toString())
            .setUri(s.contentUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(s.title)
                    .setArtist(s.artist)
                    .setAlbumTitle(s.album)
                    .setArtworkUri(
                        ArtworkLoader.artUriFor(this@PlaybackService, s.id)
                            ?: s.coverUrl?.let(android.net.Uri::parse)
                    )
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .build()
            )
            .build()

        private fun loadSongs(): List<Song> = runBlocking { repository.loadSongs() }

        /** Songs whose title/artist/album contain every word of the query. */
        private fun match(songs: List<Song>, query: String): List<Song> {
            val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isEmpty()) return emptyList()
            return songs.filter { s ->
                val haystack = "${s.title} ${s.artist} ${s.album}".lowercase()
                words.all { haystack.contains(it) }
            }
        }

        private fun paged(items: List<MediaItem>, page: Int, pageSize: Int): List<MediaItem> =
            if (pageSize <= 0) items
            else items.drop(page * pageSize).take(pageSize)

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(folder(ID_ROOT, "UNSUBD"), params))

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = onIo {
            val children: List<MediaItem> = when (parentId) {
                ID_ROOT -> listOf(
                    folder(ID_SONGS, "Songs"),
                    folder(ID_FAVORITES, "Favorites"),
                    folder(ID_PLAYLISTS, "Playlists"),
                )
                ID_SONGS -> loadSongs().map(::playable)
                ID_FAVORITES -> {
                    val favs = PlaylistStore.get(this@PlaybackService).favorites
                    loadSongs().filter { it.id in favs }.map(::playable)
                }
                ID_PLAYLISTS ->
                    PlaylistStore.get(this@PlaybackService).playlists.map {
                        folder("$ID_PLAYLIST_PREFIX${it.id}", it.name)
                    }
                else -> if (parentId.startsWith(ID_PLAYLIST_PREFIX)) {
                    val plId = parentId.removePrefix(ID_PLAYLIST_PREFIX).toLongOrNull()
                    val ids = plId?.let {
                        PlaylistStore.get(this@PlaybackService).playlist(it)?.songIds
                    }?.toSet() ?: emptySet()
                    loadSongs().filter { it.id in ids }.map(::playable)
                } else emptyList()
            }
            LibraryResult.ofItemList(
                ImmutableList.copyOf(paged(children, page, pageSize)), params)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = onIo {
            val item = when (mediaId) {
                ID_ROOT -> folder(ID_ROOT, "UNSUBD")
                ID_SONGS -> folder(ID_SONGS, "Songs")
                ID_FAVORITES -> folder(ID_FAVORITES, "Favorites")
                ID_PLAYLISTS -> folder(ID_PLAYLISTS, "Playlists")
                else -> {
                    val id = mediaId.toLongOrNull()
                    loadSongs().firstOrNull { it.id == id }?.let(::playable)
                }
            }
            if (item != null) LibraryResult.ofItem(item, null)
            else LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> = onIo {
            val count = match(loadSongs(), query).size
            session.notifySearchResultChanged(browser, query, count, params)
            LibraryResult.ofVoid()
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = onIo {
            val items = match(loadSongs(), query).map(::playable)
            LibraryResult.ofItemList(ImmutableList.copyOf(paged(items, page, pageSize)), params)
        }

        /**
         * Voice actions arrive here: legacy `playFromSearch` shows up as one
         * media item whose [MediaItem.RequestMetadata.searchQuery] is set, and
         * `playFromMediaId` as an item with a bare media id (no uri).
         * Normal in-app calls already carry full items and pass through.
         */
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val first = mediaItems.firstOrNull()
            val searchQuery = first?.requestMetadata?.searchQuery
            val needsResolve = first != null && first.localConfiguration == null &&
                    searchQuery == null && first.mediaId.isNotEmpty()
            if (searchQuery == null && !needsResolve) {
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(
                        mediaItems, startIndex, startPositionMs))
            }
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            ioExecutor.execute {
                runCatching {
                    val songs = loadSongs()
                    when {
                        // "Play <something> on UNSUBD"
                        searchQuery != null -> {
                            val matches = match(songs, searchQuery)
                            if (matches.isEmpty()) throw NoSuchElementException(
                                "No match for '$searchQuery'")
                            MediaSession.MediaItemsWithStartPosition(
                                matches.map(::playable), 0, 0L)
                        }
                        // "playFromMediaId" — play the whole library from that song
                        else -> {
                            val id = first!!.mediaId.toLongOrNull()
                            val idx = songs.indexOfFirst { it.id == id }
                            if (idx < 0) throw NoSuchElementException(
                                "Unknown mediaId '${first.mediaId}'")
                            MediaSession.MediaItemsWithStartPosition(
                                songs.map(::playable), idx, 0L)
                        }
                    }
                }
                    .onSuccess { future.set(it) }
                    .onFailure { future.setException(it) }
            }
            return future
        }
    }

    companion object {
        private const val ID_ROOT = "unsubd-root"
        private const val ID_SONGS = "unsubd-songs"
        private const val ID_FAVORITES = "unsubd-favorites"
        private const val ID_PLAYLISTS = "unsubd-playlists"
        private const val ID_PLAYLIST_PREFIX = "unsubd-playlist:"
    }
}
