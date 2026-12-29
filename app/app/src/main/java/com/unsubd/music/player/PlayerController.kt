package com.unsubd.music.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.unsubd.music.data.ArtworkLoader
import com.unsubd.music.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerUiState(
    val current: Song? = null,
    val queue: List<Song> = emptyList(),
    val queueIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val sleepTimerMinutesLeft: Int? = null,
)

/** App-side handle to the Media3 session running in [PlaybackService]. */
object PlayerController {

    private var controller: MediaController? = null
    private var appContext: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var queueSongs: List<Song> = emptyList()
    private var ticker: Job? = null
    private var sleepJob: Job? = null

    fun connect(context: Context) {
        if (controller != null) return
        val app = context.applicationContext
        appContext = app
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            runCatching {
                controller = future.get()
                controller?.addListener(playerListener)
                startTicker()
            }
        }, ContextCompat.getMainExecutor(app))
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = syncFromPlayer()
    }

    private fun syncFromPlayer() {
        val p = controller ?: return
        // The widget can restore a queue on its own (after process death);
        // rebuild our Song mirror from the media items when that happens.
        if (queueSongs.isEmpty() && p.mediaItemCount > 0) {
            queueSongs = (0 until p.mediaItemCount).map { i ->
                val mi = p.getMediaItemAt(i)
                val meta = mi.mediaMetadata
                Song(
                    id = mi.mediaId.toLongOrNull() ?: i.toLong(),
                    title = meta.title?.toString() ?: "Unknown",
                    artist = meta.artist?.toString() ?: "Unknown",
                    album = meta.albumTitle?.toString() ?: "",
                    albumId = 0L,
                    durationMs = 0L,
                    contentUri = mi.localConfiguration?.uri ?: android.net.Uri.EMPTY,
                    path = null,
                    // restored queues keep remote songs recognizable
                    isRemote = mi.localConfiguration?.uri?.scheme
                        ?.startsWith("http") == true,
                )
            }
        }
        val idx = p.currentMediaItemIndex.coerceAtLeast(0)
        val current = queueSongs.getOrNull(idx)
        _state.update {
            it.copy(
                current = current,
                queue = queueSongs,
                queueIndex = idx,
                isPlaying = p.isPlaying,
                durationMs = if (p.duration > 0) p.duration else current?.durationMs ?: 0L,
                shuffle = p.shuffleModeEnabled,
                repeatMode = p.repeatMode,
            )
        }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (true) {
                val p = controller
                if (p != null) {
                    _state.update {
                        it.copy(
                            positionMs = p.currentPosition.coerceAtLeast(0),
                            isPlaying = p.isPlaying,
                        )
                    }
                }
                delay(500)
            }
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int) {
        val p = controller ?: return
        queueSongs = songs
        val app = appContext
        val items = songs.map { s ->
            MediaItem.Builder()
                .setMediaId(s.id.toString())
                .setUri(s.contentUri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(s.title)
                        .setArtist(s.artist)
                        .setAlbumTitle(s.album)
                        .setArtworkUri(
                            app?.let { ArtworkLoader.artUriFor(it, s.id) }
                                ?: s.coverUrl?.let(android.net.Uri::parse)
                        )
                        .build()
                )
                .build()
        }
        p.setMediaItems(items, startIndex.coerceIn(0, songs.lastIndex.coerceAtLeast(0)), 0L)
        p.prepare()
        p.play()
        syncFromPlayer()
    }

    fun toggle() = controller?.let { if (it.isPlaying) it.pause() else it.play() } ?: Unit

    fun next() = controller?.seekToNextMediaItem() ?: Unit

    fun previous() = controller?.let {
        if (it.currentPosition > 3000) it.seekTo(0) else it.seekToPreviousMediaItem()
    } ?: Unit

    fun seekTo(ms: Long) = controller?.seekTo(ms) ?: Unit

    fun playAt(index: Int) {
        controller?.let {
            it.seekTo(index, 0L)
            it.play()
        }
    }

    fun move(from: Int, to: Int) {
        if (from == to) return
        controller?.moveMediaItem(from, to)
        queueSongs = queueSongs.toMutableList().apply { add(to, removeAt(from)) }
        syncFromPlayer()
    }

    /** Removes everything after the current item. */
    fun clearUpcoming() {
        val p = controller ?: return
        val idx = p.currentMediaItemIndex
        if (idx >= 0 && idx + 1 < p.mediaItemCount) {
            p.removeMediaItems(idx + 1, p.mediaItemCount)
        }
        queueSongs = queueSongs.take(idx + 1)
        syncFromPlayer()
    }

    fun toggleShuffle() = controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } ?: Unit

    fun cycleRepeat() = controller?.let {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    } ?: Unit

    /** Pauses playback after [minutes]; null cancels. */
    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        _state.update { it.copy(sleepTimerMinutesLeft = minutes) }
        if (minutes == null) return
        sleepJob = scope.launch {
            var left = minutes
            while (left > 0) {
                delay(60_000)
                left--
                _state.update { it.copy(sleepTimerMinutesLeft = left) }
            }
            controller?.pause()
            _state.update { it.copy(sleepTimerMinutesLeft = null) }
        }
    }
}
