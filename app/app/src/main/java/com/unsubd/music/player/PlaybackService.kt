package com.unsubd.music.player

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.unsubd.music.widget.UnsubdWidgetProvider
import com.unsubd.music.widget.WidgetStore

/** Keeps playback alive in the background and powers the system notification. */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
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
        mediaSession = MediaSession.Builder(this, player).build()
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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        mediaSession?.run {
            player.removeListener(widgetSync)
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
