package com.unsubd.music.lyrics

data class LrcLine(val timeMs: Long, val text: String)

object LrcParser {

    private val stamp = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

    /** Parses synced .lrc text. Returns null when the file has no timestamps. */
    fun parse(raw: String): List<LrcLine>? {
        val out = mutableListOf<LrcLine>()
        for (row in raw.lines()) {
            val stamps = stamp.findAll(row).toList()
            if (stamps.isEmpty()) continue
            val text = row.replace(stamp, "").trim().ifEmpty { "♪" }
            for (m in stamps) {
                val min = m.groupValues[1].toLongOrNull() ?: continue
                val sec = m.groupValues[2].toLongOrNull() ?: continue
                val frac = m.groupValues.getOrNull(3).orEmpty()
                val fracMs = if (frac.isEmpty()) 0L
                else frac.padEnd(3, '0').take(3).toLong()
                out += LrcLine((min * 60 + sec) * 1000 + fracMs, text)
            }
        }
        return out.sortedBy { it.timeMs }.takeIf { it.isNotEmpty() }
    }

    /** Untimed lyrics: shown as a static list (no tap-to-seek). */
    fun parsePlain(raw: String): List<LrcLine> =
        raw.lines().filter { it.isNotBlank() }
            .mapIndexed { i, t -> LrcLine(i * 10_000L, t.trim()) }

    /**
     * Spreads untimed lines evenly across the song so plain lyrics still
     * get a moving highlight and tap-to-seek. Timestamps are estimates —
     * the first line starts a moment in, the last ends with the song.
     */
    fun estimated(lines: List<LrcLine>, durationMs: Long): List<LrcLine> {
        if (lines.isEmpty() || durationMs <= 0) return lines
        val start = (durationMs * 0.04).toLong()            // skip the intro
        val span = durationMs - start * 2                   // leave an outro
        val step = if (lines.size > 1) span / (lines.size - 1) else 0L
        return lines.mapIndexed { i, l -> l.copy(timeMs = start + step * i) }
    }

    /** Index of the active line for [positionMs], or -1 before the first line. */
    fun activeIndex(lines: List<LrcLine>, positionMs: Long): Int {
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) idx = i else break
        }
        return idx
    }
}
