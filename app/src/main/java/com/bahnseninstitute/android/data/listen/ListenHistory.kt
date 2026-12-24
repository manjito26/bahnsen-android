package com.bahnseninstitute.android.data.listen

/**
 * Portal `listen_history.js` rules: unique lecture paths, cap 40, drop books-audio.
 */
object ListenHistory {
    const val MAX_ENTRIES = 40

    fun normalizePath(path: String): String = path.replace('\\', '/').trim()

    fun isLecturePath(path: String): Boolean {
        val p = normalizePath(path)
        if (p.isBlank()) return false
        return !Regex("""(?:^|/)books-audio/""", RegexOption.IGNORE_CASE).containsMatchIn(p)
    }

    fun formatClock(seconds: Long): String {
        val t = seconds.coerceAtLeast(0)
        val h = t / 3600
        val m = (t % 3600) / 60
        val s = t % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    fun formatClockMs(ms: Long): String = formatClock((ms / 1000.0).toLong())
}
