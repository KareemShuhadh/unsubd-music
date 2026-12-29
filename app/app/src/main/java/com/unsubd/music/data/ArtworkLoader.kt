package com.unsubd.music.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Per-song artwork loader.
 *
 * MediaStore only exposes art per *album*, which makes every song that
 * shares an album (or the "<unknown>" pseudo-album) show the same picture.
 * Instead we read each file's own embedded cover once, cache it as a small
 * JPEG on disk, and serve it from memory afterwards. Files with no
 * embedded cover are remembered so we never re-scan them.
 */
object ArtworkLoader {

    private const val MAX_DIM = 512
    private const val JPEG_QUALITY = 90

    private val memCache = LruCache<Long, Bitmap>(48)
    private val noArt = ConcurrentHashMap.newKeySet<Long>()
    private val pathCache = ConcurrentHashMap<Long, String>()

    private fun fileFor(context: Context, songId: Long): File =
        File(File(context.filesDir, "artwork"), "$songId.jpg")

    /** Bitmap already in memory, or null. Never touches disk. */
    fun cached(songId: Long): Bitmap? = memCache.get(songId)

    /**
     * Uri of the previously extracted cover file, or null when it has not
     * been extracted yet (or the song has none). Safe to call on the main
     * thread — only checks for an existing cache file.
     */
    fun artUriFor(context: Context, songId: Long): Uri? {
        pathCache[songId]?.let { return Uri.fromFile(File(it)) }
        val f = fileFor(context, songId)
        return if (f.exists()) {
            pathCache[songId] = f.absolutePath
            Uri.fromFile(f)
        } else null
    }

    /** Full load: memory → disk → embedded extraction. */
    suspend fun load(context: Context, song: Song): Bitmap? =
        withContext(Dispatchers.IO) { loadBlocking(context, song) }

    /** Extracts covers for every song that does not have one cached yet. */
    suspend fun prewarm(context: Context, songs: List<Song>) =
        withContext(Dispatchers.IO) {
            songs.forEach { s ->
                // remote covers load lazily on first display, not in bulk
                if (s.isRemote) return@forEach
                if (s.id !in noArt && !pathCache.containsKey(s.id) &&
                    !fileFor(context, s.id).exists()
                ) {
                    loadBlocking(context, s)
                }
            }
        }

    fun loadBlocking(context: Context, song: Song): Bitmap? {
        memCache.get(song.id)?.let { return it }
        if (song.id in noArt) return null

        val file = fileFor(context, song.id)
        if (file.exists()) {
            val bmp = BitmapFactory.decodeFile(file.absolutePath)
            if (bmp != null) {
                pathCache[song.id] = file.absolutePath
                memCache.put(song.id, bmp)
                return bmp
            }
            file.delete() // corrupt cache entry — re-extract below
        }

        val bytes = if (song.isRemote) {
            // remote cover: download the image the server extracted for us
            song.coverUrl?.let { url ->
                runCatching {
                    val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                    conn.connectTimeout = 6000
                    conn.readTimeout = 6000
                    try {
                        if (conn.responseCode == 200) conn.inputStream.use { it.readBytes() }
                        else null
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
            }
        } else {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, song.contentUri)
                retriever.embeddedPicture
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

        if (bytes == null) {
            noArt += song.id
            return null
        }

        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: run {
            noArt += song.id
            return null
        }
        val scaled = scaleDown(raw)
        runCatching {
            file.parentFile?.mkdirs()
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
        }
        pathCache[song.id] = file.absolutePath
        memCache.put(song.id, scaled)
        return scaled
    }

    private fun scaleDown(src: Bitmap): Bitmap {
        val max = maxOf(src.width, src.height)
        if (max <= MAX_DIM) return src
        val scale = MAX_DIM.toFloat() / max
        return Bitmap.createScaledBitmap(
            src,
            (src.width * scale).toInt().coerceAtLeast(1),
            (src.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    }
}
