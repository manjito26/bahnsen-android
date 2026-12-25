package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.local.TranscriptCacheEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TranscriptCachePolicyTest {
    private val v1 =
        "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.srt"
    private val v2Transcripts =
        "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/transcripts/1%20Peter/1_Peter_11_1_of_42.srt"
    private val v2Audio =
        "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/audio/1%20Peter/1_Peter_11_1_of_42.srt"

    @Test
    fun preferredUrlIsFirstNormalizedEntry() {
        val preferred = TranscriptCachePolicy.preferredUrl(
            listOf(
                "https://cdn.example/v2/audio/file.srt",
                "https://cdn.example/v2/transcripts/file.srt",
            ),
        )
        assertThat(preferred).isEqualTo("https://cdn.example/v2/audio/file.srt")
    }

    @Test
    fun staleV1CacheIsNotFreshWhenPlaybackPrefersV2() {
        val cached = entry(sourceUrl = v1)
        assertThat(TranscriptCachePolicy.isFresh(cached, v2Transcripts)).isFalse()
        assertThat(TranscriptCachePolicy.isFresh(cached, v2Audio)).isFalse()
    }

    @Test
    fun matchingPreferredUrlKeepsCache() {
        val cached = entry(sourceUrl = v2Audio)
        assertThat(TranscriptCachePolicy.isFresh(cached, v2Audio)).isTrue()
        assertThat(
            TranscriptCachePolicy.isFresh(
                cached,
                "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/audio/1 Peter/1_Peter_11_1_of_42.srt",
            ),
        ).isTrue()
    }

    @Test
    fun legacyRowsWithoutSourceUrlRefreshWhenPreferredIsKnown() {
        val cached = entry(sourceUrl = "")
        assertThat(TranscriptCachePolicy.isFresh(cached, v2Transcripts)).isFalse()
        assertThat(TranscriptCachePolicy.isFresh(cached, preferredUrl = null)).isTrue()
        assertThat(TranscriptCachePolicy.isFresh(cached, preferredUrl = "", force = true)).isFalse()
    }

    @Test
    fun cachedFallbackUrlIsNotFreshWhenPreferredIsDifferent() {
        val cached = entry(sourceUrl = v2Transcripts)
        assertThat(TranscriptCachePolicy.isFresh(cached, v2Audio)).isFalse()
        assertThat(TranscriptCachePolicy.isFresh(cached, v2Transcripts)).isTrue()
    }

    @Test
    fun renderedAndOriginalPreferredUrlsDifferSoCuesReload() {
        val renderedPreferred = TranscriptCachePolicy.preferredUrl(listOf(v2Audio, v2Transcripts, v1))
        val originalPreferred = TranscriptCachePolicy.preferredUrl(listOf(v2Transcripts, v1))
        assertThat(renderedPreferred).isNotEqualTo(originalPreferred)
        assertThat(TranscriptCachePolicy.isFresh(entry(sourceUrl = originalPreferred!!), renderedPreferred)).isFalse()
    }

    private fun entry(sourceUrl: String) = TranscriptCacheEntity(
        mp3Path = "1 Peter/a.mp3",
        srtText = "1\n00:00:00,000 --> 00:00:01,000\nHello\n",
        fetchedAt = 1L,
        sourceUrl = sourceUrl,
    )
}
