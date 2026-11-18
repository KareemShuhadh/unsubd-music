package com.unsubd.music.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Scans the device's audio files through MediaStore. */
class LibraryRepository(private val context: Context) {

    suspend fun loadSongs(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        // If the user picked a folder, ONLY that folder counts.
        val chosen = MusicFolderStore.get(context).folderPath
            ?.trimEnd('/')
            ?.lowercase()

        // Default filter: real music folders only — keeps out WhatsApp voice
        // notes, Telegram audio, call recordings, etc.
        val blockedDirs = listOf(
            "whatsapp", "telegram", "recordings", "recording",
            "voice", "call", "sound recorder", "soundrecorder", "sounds/notifications",
        )
        val musicDirs = listOf("/music", "/download")
        val voiceExt = listOf(".opus", ".amr", ".awb")

        fun isRealSong(path: String?): Boolean {
            val p = path?.lowercase() ?: return false
            if (voiceExt.any { p.endsWith(it) }) return false
            if (chosen != null) {
                return p == chosen || p.startsWith("$chosen/")
            }
            if (blockedDirs.any { p.contains(it) }) return false
            return musicDirs.any { p.contains(it) }
        }

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection, selection, null, sortOrder,
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val duration = c.getLong(durCol)
                if (duration < 15_000) continue // skip ringtones/notification scraps
                val path = c.getString(dataCol)
                if (!isRealSong(path)) continue
                songs += Song(
                    id = id,
                    title = c.getString(titleCol) ?: "Unknown title",
                    artist = c.getString(artistCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Unknown artist",
                    album = c.getString(albumCol)?.takeIf { it.isNotBlank() } ?: "Unknown album",
                    albumId = c.getLong(albumIdCol),
                    durationMs = duration,
                    contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id
                    ),
                    path = path,
                )
            }
        }
        // Safety net: only when NO folder was picked — if the default filter
        // found nothing, fall back to everything so the library isn't empty.
        // If the user picked a folder, empty means empty: respect their choice.
        if (songs.isEmpty() && chosen == null) return@withContext loadAllUnfiltered()
        songs
    }

    private fun loadAllUnfiltered(): List<Song> {
        val songs = mutableListOf<Song>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
        )
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            while (c.moveToNext()) {
                val duration = c.getLong(durCol)
                if (duration < 15_000) continue
                val id = c.getLong(idCol)
                songs += Song(
                    id = id,
                    title = c.getString(titleCol) ?: "Unknown title",
                    artist = c.getString(artistCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Unknown artist",
                    album = c.getString(albumCol)?.takeIf { it.isNotBlank() } ?: "Unknown album",
                    albumId = c.getLong(albumIdCol),
                    durationMs = duration,
                    contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id
                    ),
                    path = c.getString(dataCol),
                )
            }
        }
        return songs
    }
}
