package com.unsubd.music.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri

/**
 * Remembers the one folder the user picked for their songs.
 * The library then only shows audio files inside that folder.
 */
class MusicFolderStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("music_folder", Context.MODE_PRIVATE)

    /** Absolute path prefix of the chosen folder, e.g. /storage/emulated/0/Music */
    var folderPath: String?
        get() = prefs.getString(KEY_PATH, null)
        set(value) = prefs.edit().putString(KEY_PATH, value).apply()

    /** Human-friendly label shown in the UI, e.g. "Music" or "SD card › Songs" */
    var folderLabel: String?
        get() = prefs.getString(KEY_LABEL, null)
        set(value) = prefs.edit().putString(KEY_LABEL, value).apply()

    val isSet: Boolean get() = folderPath != null

    fun clear() = prefs.edit().clear().apply()

    companion object {
        private const val KEY_PATH = "path"
        private const val KEY_LABEL = "label"

        @Volatile private var instance: MusicFolderStore? = null

        fun get(context: Context): MusicFolderStore =
            instance ?: synchronized(this) {
                instance ?: MusicFolderStore(context.applicationContext).also { instance = it }
            }

        /**
         * Converts a SAF tree Uri (from the system folder picker) into a real
         * filesystem path when possible. Returns null for providers we can't map.
         */
        fun treeUriToPath(treeUri: Uri): Pair<String, String>? {
            val docId = try {
                android.provider.DocumentsContract.getTreeDocumentId(treeUri)
            } catch (e: Exception) {
                return null
            } ?: return null

            val parts = docId.split(":", limit = 2)
            val volume = parts.getOrNull(0) ?: return null
            val relative = parts.getOrNull(1)?.trim('/') ?: ""

            val base = when {
                volume.equals("home", ignoreCase = true) ->
                    "/storage/emulated/0/Documents"
                volume.equals("primary", ignoreCase = true) ->
                    "/storage/emulated/0"
                else -> "/storage/$volume"
            }
            val path = if (relative.isEmpty()) base else "$base/$relative"
            val label = when {
                volume.equals("primary", ignoreCase = true) ->
                    relative.ifEmpty { "Internal storage" }
                else -> "SD card › " + relative.ifEmpty { volume }
            }
            return path to label
        }
    }
}
