package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.local.TranscriptCacheEntity
import com.bahnseninstitute.android.data.remote.MediaUrlNormalizer
import com.bahnseninstitute.android.data.remote.PlaybackFallback

object TranscriptCachePolicy {
    fun preferredUrl(fallbackUrls: List<String>): String? =
        PlaybackFallback.distinctNormalized(fallbackUrls).firstOrNull()

    /**
     * Room cache is reusable only when it was stored for the same preferred SRT URL.
     * A blank stored URL (legacy rows) never matches a newer v2/rendered preferred URL.
     */
    fun isFresh(
        cached: TranscriptCacheEntity?,
        preferredUrl: String?,
        force: Boolean = false,
    ): Boolean {
        if (force) return false
        if (cached == null || cached.srtText.isBlank()) return false
        val preferred = MediaUrlNormalizer.normalize(preferredUrl).orEmpty()
        if (preferred.isBlank()) return true
        val stored = MediaUrlNormalizer.normalize(cached.sourceUrl).orEmpty()
        return stored == preferred
    }
}
