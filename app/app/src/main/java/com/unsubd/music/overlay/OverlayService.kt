package com.unsubd.music.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.unsubd.music.MainActivity
import com.unsubd.music.R
import com.unsubd.music.data.PlaylistStore
import com.unsubd.music.player.PlaybackService
import com.unsubd.music.ui.theme.AppTheme
import com.unsubd.music.ui.theme.ThemeStore
import com.unsubd.music.widget.WidgetBridge
import kotlin.math.abs

/**
 * Floating mini-player that stays on top of every app (Waze, Maps, …).
 *
 * Needs the "Display over other apps" permission ([Settings.canDrawOverlays]);
 * the in-app toggle sends the user to the right system screen when missing.
 * A foreground service hosts the WindowManager views so the bar survives the
 * app being swiped away. Two states: expanded bar ⇄ collapsed bubble.
 */
class OverlayService : Service() {

    companion object {
        private const val CHANNEL_ID = "floating_player"
        private const val NOTIF_ID = 42
        private const val ACTION_STOP = "com.unsubd.music.overlay.STOP"

        @Volatile var isRunning = false
            private set

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context, Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) =
            context.stopService(Intent(context, OverlayService::class.java))
    }

    private lateinit var wm: WindowManager
    private val prefs by lazy { getSharedPreferences("overlay_pos", MODE_PRIVATE) }

    private var bar: View? = null
    private var bubble: View? = null
    private var controller: MediaController? = null

    /** Repaints the floating views live when the user switches theme. */
    private val themeListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            bar?.let { applyTheme(it) }
            bubble?.let { applyBubbleTheme(it) }
        }

    /** latest render data, so switching bar⇄bubble repaints instantly */
    private var lastCover: Bitmap? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundWithType()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        ThemeStore.prefs(this).registerOnSharedPreferenceChangeListener(themeListener)
        showBar()
        connectController()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        mainHandler.removeCallbacksAndMessages(null)
        ThemeStore.prefs(this).unregisterOnSharedPreferenceChangeListener(themeListener)
        removeViews()
        controller?.release()
        controller = null
        super.onDestroy()
    }

    // ---------------------------------------------------------- theming

    /** Paints an inflated bar view with the current theme colors. */
    private fun applyTheme(v: View) {
        val t: AppTheme = ThemeStore.get(this)
        val accent = t.accent.toArgb()
        val accentDim = darken(accent, 0.72f)
        v.findViewById<View>(R.id.overlay_root).background =
            android.graphics.drawable.GradientDrawable().apply {
                setColor(t.surface.toArgb())
                cornerRadius = 28 * resources.displayMetrics.density
            }
        v.findViewById<TextView>(R.id.overlay_title).setTextColor(t.text.toArgb())
        v.findViewById<ImageButton>(R.id.overlay_toggle).setColorFilter(accent)
        v.findViewById<ImageButton>(R.id.overlay_next).setColorFilter(accentDim)
        v.findViewById<ImageButton>(R.id.overlay_prev).setColorFilter(accentDim)
        v.findViewById<ImageButton>(R.id.overlay_heart).setColorFilter(accentDim)
        v.findViewById<ImageView>(R.id.overlay_close).setColorFilter(accentDim)
    }

    private fun applyBubbleTheme(v: View) {
        val t: AppTheme = ThemeStore.get(this)
        v.findViewById<View>(R.id.overlay_bubble_root).background =
            android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(t.surface.toArgb())
            }
    }

    private fun darken(color: Int, factor: Float): Int {
        val a = android.graphics.Color.alpha(color)
        val r = (android.graphics.Color.red(color) * factor).toInt()
        val g = (android.graphics.Color.green(color) * factor).toInt()
        val b = (android.graphics.Color.blue(color) * factor).toInt()
        return android.graphics.Color.argb(a, r, g, b)
    }

    // ---------------------------------------------------------- foreground

    private fun startForegroundWithType() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Floating player",
                NotificationManager.IMPORTANCE_LOW)
        )
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val hide = PendingIntent.getService(
            this, 1, Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif: Notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Floating player is on")
            .setContentText("Music controls are floating over other apps")
            .setContentIntent(openApp)
            .addAction(
                Notification.Action.Builder(null, "Hide", hide).build())
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    // ---------------------------------------------------------- views

    private fun params(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("x", 24)
            y = prefs.getInt("y", 320)
        }

    private fun removeViews() {
        bar?.let { runCatching { wm.removeView(it) } }
        bubble?.let { runCatching { wm.removeView(it) } }
        bar = null
        bubble = null
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun showBar() {
        removeViews()
        val v = LayoutInflater.from(this).inflate(R.layout.overlay_player, null)
        val lp = params()
        wm.addView(v, lp)
        bar = v

        v.findViewById<View>(R.id.overlay_close).setOnClickListener { stopSelf() }
        v.findViewById<ImageButton>(R.id.overlay_toggle).setOnClickListener {
            // WidgetBridge handles the cold start: restores the queue or,
            // if nothing was ever played, starts the whole library.
            WidgetBridge.toggle(this)
        }
        v.findViewById<ImageButton>(R.id.overlay_next).setOnClickListener {
            controller?.seekToNextMediaItem()
        }
        v.findViewById<ImageButton>(R.id.overlay_prev).setOnClickListener {
            controller?.let { c ->
                if (c.currentPosition > 3000) c.seekTo(0) else c.seekToPreviousMediaItem()
            }
        }
        v.findViewById<ImageButton>(R.id.overlay_heart).setOnClickListener {
            toggleFavorite()
        }
        // cover: tap opens the app, drag moves the bar
        makeDraggable(v.findViewById(R.id.overlay_cover), v, lp) {
            openApp()
        }
        // title: drag moves, tap collapses to bubble
        makeDraggable(v.findViewById(R.id.overlay_title), v, lp) {
            showBubble()
        }
        applyTheme(v)
        render(v)
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun showBubble() {
        removeViews()
        val v = LayoutInflater.from(this).inflate(R.layout.overlay_bubble, null)
        val lp = params()
        wm.addView(v, lp)
        bubble = v
        applyBubbleTheme(v)
        makeDraggable(v.findViewById(R.id.overlay_bubble_root), v, lp) {
            showBar()
        }
        lastCover?.let {
            v.findViewById<ImageView>(R.id.overlay_bubble_cover)
                .setImageBitmap(round(it, it.width / 2f))
        }
    }

    /** Drag moves the window; a short tap runs [onTap]. */
    @SuppressLint("ClickableViewAccessibility")
    private fun makeDraggable(
        target: View, window: View,
        lp: WindowManager.LayoutParams, onTap: () -> Unit,
    ) {
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        target.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = lp.x; startY = lp.y; moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dx) > 12 || abs(dy) > 12) moved = true
                    if (moved) {
                        lp.x = (startX + dx).toInt()
                        lp.y = (startY + dy).toInt()
                        runCatching { wm.updateViewLayout(window, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        prefs.edit().putInt("x", lp.x).putInt("y", lp.y).apply()
                    } else onTap()
                    true
                }
                else -> false
            }
        }
    }

    // ---------------------------------------------------------- player sync

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private fun repaint() {
        bar?.let { render(it) }
        refreshBubbleCover()
    }

    private fun connectController() {
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        future.addListener({
            runCatching {
                controller = future.get().also { c ->
                    c.addListener(object : Player.Listener {
                        override fun onEvents(player: Player, events: Player.Events) {
                            repaint()
                        }
                    })
                    repaint()
                    // A freshly connected controller needs a beat to mirror the
                    // session's state (current song, play/pause). Without these
                    // delayed repaints the bar shows a stale "nothing playing"
                    // look until the first user interaction.
                    mainHandler.postDelayed({ repaint() }, 300)
                    mainHandler.postDelayed({ repaint() }, 1000)
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun toggleFavorite() {
        val id = controller?.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        PlaylistStore.get(this).toggleFavorite(id)
        bar?.let { render(it) }
    }

    private fun openApp() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }

    private fun render(v: View) {
        val c = controller
        val meta = c?.currentMediaItem?.mediaMetadata
        val title = meta?.title?.toString().orEmpty().ifEmpty { "UNSUBD" }
        val artist = meta?.artist?.toString().orEmpty()
        v.findViewById<TextView>(R.id.overlay_title).text =
            if (artist.isEmpty()) title else "$title · $artist"
        v.findViewById<ImageButton>(R.id.overlay_toggle).setImageResource(
            if (c?.isPlaying == true) R.drawable.ic_widget_pause
            else R.drawable.ic_widget_play)
        val id = c?.currentMediaItem?.mediaId?.toLongOrNull()
        val fav = id != null && id in PlaylistStore.get(this).favorites
        v.findViewById<ImageButton>(R.id.overlay_heart).setImageResource(
            if (fav) R.drawable.ic_widget_heart_filled
            else R.drawable.ic_widget_heart_outline)
        val cover = loadCover(meta?.artworkUri)
        if (cover != null) {
            lastCover = cover
            v.findViewById<ImageView>(R.id.overlay_cover)
                .setImageBitmap(roundLeft(cover, cover.width / 4f))
        } else {
            lastCover = null
            v.findViewById<ImageView>(R.id.overlay_cover)
                .setImageResource(R.drawable.ic_launcher_foreground)
        }
    }

    private fun refreshBubbleCover() {
        val b = bubble ?: return
        val c = lastCover ?: return
        b.findViewById<ImageView>(R.id.overlay_bubble_cover)
            .setImageBitmap(round(c, c.width / 2f))
    }

    // ---------------------------------------------------------- bitmaps

    private fun loadCover(uri: Uri?): Bitmap? {
        uri ?: return null
        return runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                val raw = BitmapFactory.decodeStream(input) ?: return null
                val side = minOf(raw.width, raw.height)
                Bitmap.createScaledBitmap(
                    Bitmap.createBitmap(
                        raw, (raw.width - side) / 2, (raw.height - side) / 2,
                        side, side),
                    192, 192, true)
            }
        }.getOrNull()
    }

    private fun rounded(src: Bitmap, radii: FloatArray): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val path = android.graphics.Path().apply {
            addRoundRect(
                android.graphics.RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()),
                radii, android.graphics.Path.Direction.CW)
        }
        canvas.drawPath(path, paint)
        paint.xfermode = android.graphics.PorterDuffXfermode(
            android.graphics.PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    private fun roundLeft(src: Bitmap, radius: Float) = rounded(
        src, floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, radius, radius))

    private fun round(src: Bitmap, radius: Float) = rounded(
        src, floatArrayOf(radius, radius, radius, radius, radius, radius, radius, radius))
}
