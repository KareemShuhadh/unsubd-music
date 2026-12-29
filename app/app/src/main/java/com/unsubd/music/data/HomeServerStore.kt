package com.unsubd.music.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Settings for the home-server connection (address + shared token).
 * The server itself is `server/unsubd_server.py` in the repo.
 */
class HomeServerStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("unsubd_server", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(v) = prefs.edit().putBoolean(KEY_ENABLED, v).apply()

    /** Whatever the user typed, e.g. "100.64.1.5:8787" or "http://home:8787/". */
    var address: String
        get() = prefs.getString(KEY_ADDRESS, "") ?: ""
        set(v) = prefs.edit().putString(KEY_ADDRESS, v.trim()).apply()

    var token: String
        get() = prefs.getString(KEY_TOKEN, "") ?: ""
        set(v) = prefs.edit().putString(KEY_TOKEN, v.trim()).apply()

    /** Server display name learned from /ping (for notifications). */
    var label: String
        get() = prefs.getString(KEY_LABEL, "Home server") ?: "Home server"
        set(v) = prefs.edit().putString(KEY_LABEL, v).apply()

    /** Normalized base URL with scheme and no trailing slash, or null if blank. */
    val baseUrl: String?
        get() {
            val raw = address.trim().trimEnd('/')
            if (raw.isEmpty()) return null
            return if (raw.startsWith("http://") || raw.startsWith("https://")) raw
            else "http://$raw"
        }

    /** Configured AND switched on — only then the app talks to the server. */
    val isActive: Boolean
        get() = enabled && baseUrl != null && token.isNotEmpty()

    companion object {
        private const val KEY_ENABLED = "enabled"
        private const val KEY_ADDRESS = "address"
        private const val KEY_TOKEN = "token"
        private const val KEY_LABEL = "label"

        @Volatile private var instance: HomeServerStore? = null

        fun get(context: Context): HomeServerStore =
            instance ?: synchronized(this) {
                instance ?: HomeServerStore(context.applicationContext).also { instance = it }
            }
    }
}
