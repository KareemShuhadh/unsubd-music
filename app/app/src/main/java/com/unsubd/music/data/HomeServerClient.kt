package com.unsubd.music.data

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Talks to the UNSUBD home server (`server/unsubd_server.py`).
 * Every call returns null on ANY failure (offline, wrong token, timeout)
 * so callers can treat "no answer" as "server unreachable".
 */
class HomeServerClient(private val baseUrl: String, private val token: String) {

    private val TAG = "HomeServerClient"

    fun streamUrl(songId: String): String = "$baseUrl/stream/$songId?token=$token"
    fun coverUrl(songId: String): String = "$baseUrl/cover/$songId?token=$token"

    private fun get(path: String, timeoutMs: Int = 6000): String? {
        // one retry: a single flaky read must not mark the server down
        repeat(2) { attempt ->
            try {
                val conn = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
                    connectTimeout = timeoutMs
                    readTimeout = timeoutMs
                    setRequestProperty("X-UNSUBD-Token", token)
                    // never reuse a pooled socket: a stale one reads as a failure
                    setRequestProperty("Connection", "close")
                }
                try {
                    if (conn.responseCode != 200) {
                        Log.w(TAG, "GET $path -> HTTP ${conn.responseCode}")
                        return null // auth/server error: retrying won't help
                    }
                    return conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
            } catch (ce: CancellationException) {
                throw ce // never swallow coroutine cancellation
            } catch (t: Throwable) {
                Log.w(TAG, "GET $path attempt ${attempt + 1} failed: ${t.javaClass.simpleName}: ${t.message}")
            }
        }
        return null
    }

    /** Server label on success, null on any failure. Learns the label too. */
    suspend fun ping(): String? = withContext(Dispatchers.IO) {
        val body = get("/ping") ?: return@withContext null
        runCatching { JSONObject(body).optString("label").ifBlank { "Home server" } }.getOrNull()
    }

    /** Remote library as [Song]s, or null when the server can't be reached. */
    suspend fun songs(): List<Song>? = withContext(Dispatchers.IO) {
        val body = get("/songs", timeoutMs = 10_000) ?: return@withContext null
        runCatching {
            val arr = JSONObject(body).getJSONArray("songs")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val sid = o.getString("id")
                val album = o.optString("album").ifBlank { "Unknown album" }
                Song(
                    id = remoteSongId(sid),
                    title = o.optString("title").ifBlank { "Unknown title" },
                    artist = o.optString("artist").ifBlank { "Unknown artist" },
                    album = album,
                    // group remote albums together in the Albums tab
                    albumId = album.hashCode().toLong(),
                    durationMs = o.optLong("duration_ms"),
                    contentUri = Uri.parse(streamUrl(sid)),
                    path = null,
                    isRemote = true,
                    coverUrl = if (o.optBoolean("has_cover")) coverUrl(sid) else null,
                )
            }
        }.getOrNull()
    }

    companion object {
        init {
            /*
             * Android's HttpURLConnection keeps a process-wide keep-alive pool.
             * When the server restarts, the pool hands out dead sockets and
             * every read fails with ProtocolException "unexpected end of
             * stream" — forever, until the process dies. The server speaks
             * HTTP/1.0 (connection per request) so pooling buys us nothing:
             * turn it off for the whole process. This also covers ExoPlayer's
             * DefaultHttpDataSource, which uses HttpURLConnection too.
             */
            System.setProperty("http.keepAlive", "false")
        }

        /** Build a client from the saved settings, or null when not active. */
        fun from(context: Context): HomeServerClient? {
            val store = HomeServerStore.get(context)
            if (!store.isActive) return null
            return HomeServerClient(store.baseUrl!!, store.token)
        }

        /**
         * Stable negative id for a server song — can never collide with
         * MediaStore ids (positive), so favorites/playlists keep working.
         */
        fun remoteSongId(serverSongId: String): Long {
            val md = MessageDigest.getInstance("SHA-1")
                .digest(serverSongId.toByteArray(Charsets.UTF_8))
            var v = 0L
            for (i in 0..7) v = (v shl 8) or (md[i].toLong() and 0xff)
            return -(v and Long.MAX_VALUE) - 1
        }
    }
}
