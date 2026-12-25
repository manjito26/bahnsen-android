package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.local.TranscriptCacheEntity
import com.bahnseninstitute.android.data.remote.MediaUrlNormalizer
import com.bahnseninstitute.android.data.remote.PlaybackFallback

object TranscriptCachePolicy {
    fun preferredUrl(fallbackUrls: List<String>): String? =
        PlaybackFallback.distinctNormalized(fallbackUrls).firstOrNull()

    /**
     * Room cache is reusable only when it was stored for the same preferred SRT URL.
     * If [preferredUrl] is non-null and `cached.sourceUrl` does not match it, refetch —
     * this is how a previously-404'd `v2/audio/...srt` is picked up once it goes live,
     * instead of serving a `v2/transcripts` body that was poisoned under the preferred URL.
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
        if (stored != preferred) return false
        return true
    }
}
