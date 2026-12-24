package com.bahnseninstitute.android.data.srt

/**
 * UTF-8 SubRip (.srt) cue parser. Tolerates blank lines, optional BOM, dotted
 * milliseconds, missing blank separators, and multi-line cue payloads.
 */
data class SrtCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
) {
    fun contains(query: String): Boolean =
        query.isBlank() || text.contains(query, ignoreCase = true)
}

object SrtParser {
    private val INDEX = Regex("""^\d+$""")
    private val TIMING = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})""",
    )

    fun parse(raw: String): List<SrtCue> {
        val lines = raw.removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
        if (lines.all { it.isBlank() }) return emptyList()

        val cues = mutableListOf<SrtCue>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty()) {
                i++
                continue
            }
            val timingAt = when {
                TIMING.containsMatchIn(line) -> i
                i + 1 < lines.size && TIMING.containsMatchIn(lines[i + 1].trim()) -> i + 1
                else -> {
                    i++
                    continue
                }
            }
            val match = TIMING.find(lines[timingAt].trim())
            if (match == null) {
                i++
                continue
            }
            val index = if (timingAt > i && INDEX.matches(lines[i].trim())) {
                lines[i].trim().toIntOrNull() ?: (cues.size + 1)
            } else {
                cues.size + 1
            }
            val textLines = mutableListOf<String>()
            var j = timingAt + 1
            while (j < lines.size) {
                val text = lines[j].trim()
                if (text.isEmpty()) {
                    j++
                    break
                }
                if (TIMING.containsMatchIn(text)) break
                if (INDEX.matches(text) && j + 1 < lines.size && TIMING.containsMatchIn(lines[j + 1].trim())) {
                    break
                }
                textLines += text
                j++
            }
            val text = textLines.joinToString("\n").trim()
            if (text.isNotEmpty()) {
                val startMs = toMillis(match.groupValues, 1)
                val endMs = toMillis(match.groupValues, 5)
                cues += SrtCue(index = index, startMs = startMs, endMs = maxOf(endMs, startMs), text = text)
            }
            i = j
        }
        return cues.sortedBy { it.startMs }
    }

    fun activeIndex(cues: List<SrtCue>, positionMs: Long): Int {
        if (cues.isEmpty()) return -1
        val idx = cues.indexOfLast { positionMs >= it.startMs }
        return if (idx < 0) 0 else idx
    }

    /** Portal caption clock: first cue with start <= t < end, else nearest midpoint. */
    fun currentIndex(cues: List<SrtCue>, positionMs: Long): Int {
        if (cues.isEmpty()) return -1
        val inRange = cues.indexOfFirst { positionMs >= it.startMs && positionMs < it.endMs }
        if (inRange >= 0) return inRange
        return cues.indices.minBy { idx ->
            val mid = (cues[idx].startMs + cues[idx].endMs) / 2
            kotlin.math.abs(mid - positionMs)
        }
    }

    fun formatTimestamp(ms: Long): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }

    private fun toMillis(groups: List<String>, offset: Int): Long {
        val h = groups[offset].toLong()
        val m = groups[offset + 1].toLong()
        val s = groups[offset + 2].toLong()
        val frac = groups[offset + 3].padEnd(3, '0').take(3).toLong()
        return (((h * 60 + m) * 60) + s) * 1000 + frac
    }
}
