package com.unsubd.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.unsubd.music.MainActivity
import com.unsubd.music.R
import com.unsubd.music.data.ArtworkLoader
import com.unsubd.music.data.LibraryRepository
import com.unsubd.music.data.PlaylistStore
import com.unsubd.music.player.PlaybackService
import com.unsubd.music.ui.theme.AppTheme
import com.unsubd.music.ui.theme.ThemeStore
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

/**
 * Home-screen widget (slim 4x1, see [UnsubdWidgetSmallProvider]).
 *
 * The widget is a dumb RemoteViews; [PlaybackService] pushes a refresh on
 * every track / play-state change, so it stays in sync even when the app
 * UI is closed. Buttons send commands back through a MediaController —
 * which also wakes the service if it is dead — and the last queue is
 * persisted so "play" still works after a full restart.
 */
open class UnsubdWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE = "com.unsubd.music.widget.TOGGLE"
        const val ACTION_NEXT = "com.unsubd.music.widget.NEXT"
        const val ACTION_PREVIOUS = "com.unsubd.music.widget.PREVIOUS"
        const val ACTION_FAVORITE = "com.unsubd.music.widget.FAVORITE"

        /** Called by PlaybackService whenever the player state changes. */
        fun push(context: Context, songId: String, title: String, artist: String,
                 playing: Boolean, artwork: Uri?) {
            WidgetStore.saveNowPlaying(context, songId, title, artist, playing, artwork)
            renderAll(context)
        }

        fun renderAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, UnsubdWidgetSmallProvider::class.java)
            val ids = mgr.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val views = buildViews(context, R.layout.widget_player_small)
                ids.forEach { mgr.updateAppWidget(it, views) }
            }
        }

        /** "Title · Artist" on one line — bold title, dimmer artist. */
        fun combinedTitle(title: String, artist: String, subtleColor: Int): CharSequence {
            val t = title.ifEmpty { "UNSUBD" }
            val s = android.text.SpannableString(
                if (artist.isEmpty()) t else "$t · $artist"
            )
            s.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                0, t.length, 0)
            if (artist.isNotEmpty()) {
                s.setSpan(android.text.style.ForegroundColorSpan(subtleColor),
                    t.length + 3, s.length, 0)
            }
            return s
        }

        private fun buildViews(context: Context, layout: Int): RemoteViews {
            val views = RemoteViews(context.packageName, layout)
            val np = WidgetStore.nowPlaying(context)
            val theme = ThemeStore.get(context)
            val accent = theme.accent.toArgb()
            val accentDim = darken(accent, 0.72f)

            // theme-painted rounded background + text/icon colors
            views.setImageViewBitmap(R.id.widget_bg_img,
                roundedRect(theme.surface.toArgb(), 680, 180, 65f))
            views.setTextColor(R.id.widget_title, theme.text.toArgb())
            views.setTextViewText(R.id.widget_title,
                combinedTitle(np.title, np.artist, theme.subtle.toArgb()))
            listOf(R.id.widget_prev, R.id.widget_next, R.id.widget_heart).forEach {
                views.setInt(it, "setColorFilter", accentDim)
            }
            views.setInt(R.id.widget_toggle, "setColorFilter", accent)
            views.setImageViewResource(
                R.id.widget_toggle,
                if (np.playing) R.drawable.ic_widget_pause
                else R.drawable.ic_widget_play,
            )

            // heart reflects the shared favourites store
            val favId = np.songId.toLongOrNull()
            val isFav = favId != null &&
                favId in PlaylistStore.get(context).favorites
            views.setImageViewResource(
                R.id.widget_heart,
                if (isFav) R.drawable.ic_widget_heart_filled
                else R.drawable.ic_widget_heart_outline,
            )

            val cover = loadCover(context, np.artworkUri)
            if (cover != null) {
                views.setImageViewBitmap(R.id.widget_cover, cover)
            } else {
                views.setImageViewBitmap(R.id.widget_cover,
                    placeholderCover(context, theme))
            }

            // tapping the cover or the texts opens the app
            val openApp = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_cover, openApp)
            views.setOnClickPendingIntent(R.id.widget_texts, openApp)
            views.setOnClickPendingIntent(R.id.widget_title, openApp)

            views.setOnClickPendingIntent(R.id.widget_toggle,
                actionIntent(context, ACTION_TOGGLE, 1))
            views.setOnClickPendingIntent(R.id.widget_next,
                actionIntent(context, ACTION_NEXT, 2))
            views.setOnClickPendingIntent(R.id.widget_prev,
                actionIntent(context, ACTION_PREVIOUS, 3))
            views.setOnClickPendingIntent(R.id.widget_heart,
                actionIntent(context, ACTION_FAVORITE, 4))
            return views
        }

        private fun actionIntent(context: Context, action: String, req: Int) =
            PendingIntent.getBroadcast(
                context, req,
                Intent(action)
                    .setComponent(ComponentName(context, UnsubdWidgetSmallProvider::class.java)),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        private fun loadCover(context: Context, uri: Uri?): Bitmap? {
            uri ?: return null
            return runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val raw = BitmapFactory.decodeStream(input) ?: return null
                    val size = 192
                    val side = minOf(raw.width, raw.height)
                    val x = (raw.width - side) / 2
                    val y = (raw.height - side) / 2
                    val square = Bitmap.createScaledBitmap(
                        Bitmap.createBitmap(raw, x, y, side, side), size, size, true)
                    roundLeftCorners(square, size / 4f)
                }
            }.getOrNull()
        }

        /** No-cover tile: darkened surface + the note icon in the theme accent. */
        private fun placeholderCover(context: Context, theme: AppTheme): Bitmap {
            val size = 192
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            canvas.drawColor(darken(theme.surface.toArgb(), 0.78f))
            ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)
                ?.let { d ->
                    d.setTint(theme.accent.toArgb())
                    val inset = size / 4
                    d.setBounds(inset, inset, size - inset, size - inset)
                    d.draw(canvas)
                }
            return roundLeftCorners(bmp, size / 4f)
        }

        /** Solid rounded rect used as the widget background image. */
        private fun roundedRect(color: Int, w: Int, h: Int, radius: Float): Bitmap {
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            paint.color = color
            canvas.drawRoundRect(
                android.graphics.RectF(0f, 0f, w.toFloat(), h.toFloat()),
                radius, radius, paint)
            return out
        }

        /** Multiplies RGB channels by [factor] — for secondary/placeholder tones. */
        private fun darken(color: Int, factor: Float): Int {
            val a = android.graphics.Color.alpha(color)
            val r = (android.graphics.Color.red(color) * factor).toInt()
            val g = (android.graphics.Color.green(color) * factor).toInt()
            val b = (android.graphics.Color.blue(color) * factor).toInt()
            return android.graphics.Color.argb(a, r, g, b)
        }

        /** Rounds the two left corners so the flush cover matches the widget shape. */
        private fun roundLeftCorners(src: Bitmap, radius: Float): Bitmap {
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            val rect = android.graphics.RectF(0f, 0f, src.width.toFloat(), src.height.toFloat())
            val path = android.graphics.Path().apply {
                addRoundRect(
                    rect,
                    floatArrayOf(
                        radius, radius,  // top-left
                        0f, 0f,          // top-right
                        0f, 0f,          // bottom-right
                        radius, radius,  // bottom-left
                    ),
                    android.graphics.Path.Direction.CW,
                )
            }
            canvas.drawPath(path, paint)
            paint.xfermode = android.graphics.PorterDuffXfermode(
                android.graphics.PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(src, 0f, 0f, paint)
            return out
        }
    }

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        renderAll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE -> WidgetBridge.toggle(context)
            ACTION_NEXT -> WidgetBridge.next(context)
            ACTION_PREVIOUS -> WidgetBridge.previous(context)
            ACTION_FAVORITE -> {
                val np = WidgetStore.nowPlaying(context)
                np.songId.toLongOrNull()?.let { id ->
                    PlaylistStore.get(context).toggleFavorite(id)
                    renderAll(context)
                }
            }
        }
    }
}

/** Slim 4x1 widget — the only home-screen widget; logic lives in the base class. */
class UnsubdWidgetSmallProvider : UnsubdWidgetProvider()

/** Persisted widget + queue state, so playback survives process death. */
object WidgetStore {
    private const val PREFS = "unsubd_widget"
    private const val KEY_SONG_ID = "song_id"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_PLAYING = "playing"
    private const val KEY_ART = "art"
    private const val KEY_QUEUE = "queue"
    private const val KEY_INDEX = "queue_index"
    private const val KEY_POS = "queue_pos"

    data class NowPlaying(val songId: String, val title: String, val artist: String,
                          val playing: Boolean, val artworkUri: Uri?)
    data class SavedItem(val mediaId: String, val uri: String, val title: String,
                         val artist: String, val album: String, val art: String)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun saveNowPlaying(context: Context, songId: String, title: String,
                       artist: String, playing: Boolean, artwork: Uri?) {
        prefs(context).edit()
            .putString(KEY_SONG_ID, songId)
            .putString(KEY_TITLE, title)
            .putString(KEY_ARTIST, artist)
            .putBoolean(KEY_PLAYING, playing)
            .putString(KEY_ART, artwork?.toString())
            .apply()
    }

    fun nowPlaying(context: Context): NowPlaying {
        val p = prefs(context)
        return NowPlaying(
            songId = p.getString(KEY_SONG_ID, "") ?: "",
            title = p.getString(KEY_TITLE, "") ?: "",
            artist = p.getString(KEY_ARTIST, "") ?: "",
            playing = p.getBoolean(KEY_PLAYING, false),
            artworkUri = p.getString(KEY_ART, null)?.let(Uri::parse),
        )
    }

    fun saveQueue(context: Context, items: List<SavedItem>, index: Int, positionMs: Long) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject()
                .put("mediaId", it.mediaId)
                .put("uri", it.uri).put("title", it.title).put("artist", it.artist)
                .put("album", it.album).put("art", it.art))
        }
        prefs(context).edit()
            .putString(KEY_QUEUE, arr.toString())
            .putInt(KEY_INDEX, index)
            .putLong(KEY_POS, positionMs)
            .apply()
    }

    fun queue(context: Context): Triple<List<SavedItem>, Int, Long> {
        val p = prefs(context)
        val raw = p.getString(KEY_QUEUE, null) ?: return Triple(emptyList(), 0, 0L)
        val items = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                SavedItem(o.optString("mediaId", o.getString("uri")),
                    o.getString("uri"), o.getString("title"),
                    o.getString("artist"), o.getString("album"), o.getString("art"))
            }
        }.getOrDefault(emptyList())
        return Triple(items, p.getInt(KEY_INDEX, 0), p.getLong(KEY_POS, 0L))
    }
}

/**
 * Sends widget button commands to the media session. Connecting a
 * controller wakes PlaybackService if it is dead; when the player is
 * empty (process was killed) the last queue is restored first.
 */
object WidgetBridge {

    private var controller: MediaController? = null
    private val io = Executors.newSingleThreadExecutor()

    fun toggle(context: Context) = withController(context) { c ->
        if (c.mediaItemCount == 0) restoreOrPlayLibrary(c, context)
        else if (c.isPlaying) c.pause() else c.play()
    }

    fun next(context: Context) = withController(context) { c ->
        c.seekToNextMediaItem()
    }

    fun previous(context: Context) = withController(context) { c ->
        if (c.currentPosition > 3000) c.seekTo(0) else c.seekToPreviousMediaItem()
    }

    private fun restore(c: MediaController, context: Context) {
        val (items, index, pos) = WidgetStore.queue(context)
        if (items.isEmpty()) return
        c.setMediaItems(
            items.map {
                MediaItem.Builder()
                    .setMediaId(it.mediaId)
                    .setUri(Uri.parse(it.uri))
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(it.title)
                            .setArtist(it.artist)
                            .setAlbumTitle(it.album)
                            .setArtworkUri(it.art.takeIf { a -> a.isNotEmpty() }
                                ?.let(Uri::parse))
                            .build())
                    .build()
            },
            index.coerceIn(0, items.lastIndex),
            pos.coerceAtLeast(0L),
        )
        c.prepare()
    }

    /**
     * Cold start with an empty player: restore the last queue if we have one,
     * otherwise — never played anything yet — just play the whole library.
     */
    private fun restoreOrPlayLibrary(c: MediaController, context: Context) {
        val (items, _, _) = WidgetStore.queue(context)
        if (items.isNotEmpty()) {
            restore(c, context)
            c.play()
            return
        }
        io.execute {
            val songs = runBlocking {
                LibraryRepository(context.applicationContext).loadSongs()
            }
            if (songs.isEmpty()) return@execute
            val app = context.applicationContext
            val mediaItems = songs.map { s ->
                MediaItem.Builder()
                    .setMediaId(s.id.toString())
                    .setUri(s.contentUri)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(s.title)
                            .setArtist(s.artist)
                            .setAlbumTitle(s.album)
                            .setArtworkUri(ArtworkLoader.artUriFor(app, s.id))
                            .build())
                    .build()
            }
            ContextCompat.getMainExecutor(context).execute {
                // another tap may have filled the player meanwhile
                if (c.mediaItemCount == 0) {
                    c.setMediaItems(mediaItems, 0, 0L)
                    c.prepare()
                    c.play()
                }
            }
        }
    }

    private fun withController(context: Context, block: (MediaController) -> Unit) {
        controller?.let { block(it); return }
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            runCatching {
                controller = future.get()
                controller?.let(block)
            }
        }, ContextCompat.getMainExecutor(app))
    }
}
