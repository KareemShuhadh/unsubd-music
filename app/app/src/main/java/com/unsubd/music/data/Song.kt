package com.unsubd.music.data

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: Uri,
    val path: String?,
) {
    val durationText: String
        get() {
            val s = durationMs / 1000
            return "%d:%02d".format(s / 60, s % 60)
        }
}

fun Long.asTimeText(): String {
    val s = (this / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
