package com.bahnseninstitute.android.data.offline

import com.bahnseninstitute.android.data.local.OfflineMediaEntity

/**
 * Portal-matching cache rules: 7-day TTL for auto-cached lectures (unless the user
 * opts into keep-indefinitely), pinned downloads never expire, LRU eviction of
 * unpinned items when the auto-cache byte limit is hit.
 */
object OfflineCachePolicy {
    const val TTL_MS = 7L * 24 * 60 * 60 * 1000
    const val LISTEN_THRESHOLD_MS = 8_000L

    fun expiresAt(pinned: Boolean, cachedAt: Long): Long? =
        if (pinned) null else cachedAt + TTL_MS

    fun isExpired(
        entry: OfflineMediaEntity,
        now: Long,
        keepIndefinitely: Boolean = false,
    ): Boolean =
        !keepIndefinitely && !entry.pinned && (entry.expiresAt ?: Long.MAX_VALUE) <= now

    fun isLocallyPlayable(
        entry: OfflineMediaEntity?,
        audioExists: Boolean,
        audioSizeBytes: Long,
    ): Boolean {
        if (entry == null || entry.pending || !entry.playable) return false
        return audioExists && audioSizeBytes > 0L
    }

    fun expiredUnpinned(
        entries: List<OfflineMediaEntity>,
        now: Long,
        keepIndefinitely: Boolean = false,
    ): List<OfflineMediaEntity> =
        entries.filter { isExpired(it, now, keepIndefinitely) }

    /**
     * Oldest-accessed unpinned items that must be deleted so [usedBytes] + [incomingBytes]
     * fits under [limitBytes]. Pinned items are never chosen.
     */
    fun lruVictims(
        entries: List<OfflineMediaEntity>,
        limitBytes: Long?,
        incomingBytes: Long = 0L,
    ): List<OfflineMediaEntity> {
        if (limitBytes == null || limitBytes <= 0L) return emptyList()
        var used = entries.sumOf { it.sizeBytes } + incomingBytes
        if (used <= limitBytes) return emptyList()
        val victims = mutableListOf<OfflineMediaEntity>()
        val unpinned = entries.filter { !it.pinned }.sortedBy { it.lastAccessAt }
        for (item in unpinned) {
            if (used <= limitBytes) break
            victims += item
            used -= item.sizeBytes
        }
        return victims
    }

    fun readyEntries(
        entries: List<OfflineMediaEntity>,
        now: Long,
        keepIndefinitely: Boolean = false,
    ): List<OfflineMediaEntity> =
        entries
            .filter { it.playable && !isExpired(it, now, keepIndefinitely) }
            .sortedByDescending { it.lastAccessAt }
}

enum class AutoCacheLimit(val bytes: Long?, val label: String) {
    MB_500(500L * 1024 * 1024, "500 MB"),
    GB_1(1L * 1024 * 1024 * 1024, "1 GB"),
    GB_2(2L * 1024 * 1024 * 1024, "2 GB"),
    Unlimited(null, "Unlimited"),
    ;

    companion object {
        fun fromName(raw: String?): AutoCacheLimit =
            entries.firstOrNull { it.name == raw } ?: GB_1
    }
}

fun formatStorage(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) {
        val gb = mb / 1024.0
        if (gb >= 10) "${gb.toInt()} GB" else "%.1f GB".format(gb)
    } else {
        "${mb.toInt().coerceAtLeast(if (bytes > 0) 1 else 0)} MB"
    }
}

fun formatLectureCount(n: Int): String = "$n lecture${if (n == 1) "" else "s"}"
