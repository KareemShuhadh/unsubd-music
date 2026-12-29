package com.unsubd.music

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.unsubd.music.data.StatusNotifier

/**
 * Debug-only trigger for server status notifications, so the notification
 * system can be tested without a real server:
 *
 *   adb shell am broadcast -a com.unsubd.music.debug.TEST_SERVER_LOST
 *   adb shell am broadcast -a com.unsubd.music.debug.TEST_SERVER_BACK
 *   adb shell am broadcast -a com.unsubd.music.debug.TEST_SERVER_DISMISS
 *
 * Lives only in the debug source set — never shipped in a release build.
 */
class StatusNotifierDebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_LOST -> StatusNotifier.notifyServerLost(context, "Home server")
            ACTION_BACK -> StatusNotifier.notifyServerBack(context, "Home server")
            ACTION_DISMISS -> StatusNotifier.dismissServerStatus(context)
        }
    }

    companion object {
        const val ACTION_LOST = "com.unsubd.music.debug.TEST_SERVER_LOST"
        const val ACTION_BACK = "com.unsubd.music.debug.TEST_SERVER_BACK"
        const val ACTION_DISMISS = "com.unsubd.music.debug.TEST_SERVER_DISMISS"
    }
}
