package com.unsubd.music.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.unsubd.music.MainActivity
import com.unsubd.music.R

/**
 * Status notifications for things that are NOT playback (which Media3 already
 * covers) — first use: home-server connection events.
 *
 * A single fixed notification id is used per event stream, so a "lost" alert
 * is replaced by the "reconnected" one instead of stacking up in the shade.
 * Tapping a status notification opens the app.
 */
object StatusNotifier {

    private const val CHANNEL_ID = "unsubd_server_status"
    private const val CHANNEL_NAME = "Home server"
    private const val SERVER_NOTIFICATION_ID = 4201

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    private fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun post(context: Context, title: String, body: String) {
        if (!canNotify(context)) return
        ensureChannel(context)
        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(SERVER_NOTIFICATION_ID, notification)
    }

    /** Server was reachable and is now gone (or never came up). */
    fun notifyServerLost(context: Context, serverLabel: String) {
        post(
            context,
            "Home server unreachable",
            "UNSUBD can't reach $serverLabel. Songs from the server are unavailable until the connection is back."
        )
    }

    /** Server came back after being unreachable. */
    fun notifyServerBack(context: Context, serverLabel: String) {
        post(
            context,
            "Home server reconnected",
            "$serverLabel is back — songs from the server are available again."
        )
    }

    /** Remove any visible server-status notification (e.g. server forgotten). */
    fun dismissServerStatus(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(SERVER_NOTIFICATION_ID)
    }
}
