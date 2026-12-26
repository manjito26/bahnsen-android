package com.bahnseninstitute.android.player

import com.bahnseninstitute.android.data.remote.LIVE_PLAYBACK_V2
import com.bahnseninstitute.android.data.remote.PlaybackFallback
import com.bahnseninstitute.android.data.remote.PlaybackParser
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlaybackSourcePolicyTest {
    private val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V2, "1 Peter/1_Peter_11_1_of_42.mp3")
    private val portalSrt = "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt"

    @Test
    fun onlineDoesNotPlayMismatchedLocalAutoCache() {
        assertThat(
            PlaybackSourcePolicy.shouldPlayLocal(
                enhanceOn = false,
                resolution = resolution,
                localVersion = "rendered",
                useRendered = false,
            ),
        ).isFalse()
        assertThat(
            PlaybackSourcePolicy.shouldPlayLocal(
                enhanceOn = false,
                resolution = resolution,
                localVersion = "original",
                useRendered = true,
            ),
        ).isFalse()
        assertThat(
            PlaybackSourcePolicy.shouldPlayLocal(
                enhanceOn = false,
                resolution = resolution,
                localVersion = "v2",
                useRendered = true,
            ),
        ).isTrue()
        assertThat(
            PlaybackSourcePolicy.shouldPlayLocal(
                enhanceOn = false,
                resolution = resolution,
                localVersion = "rendered",
                useRendered = true,
            ),
        ).isTrue()
    }

    @Test
    fun offlinePlaysWhateverLocalVersionIsCached() {
        assertThat(
            PlaybackSourcePolicy.shouldPlayLocal(
                enhanceOn = false,
                resolution = null,
                localVersion = "rendered",
                useRendered = false,
            ),
        ).isTrue()
        assertThat(
            PlaybackSourcePolicy.renderedAudioEnabled(
                resolution = null,
                preferRendered = false,
                localVersion = "rendered",
                playingLocal = true,
            ),
        ).isTrue()
        assertThat(PlaybackSourcePolicy.v2AudioAvailable(null, "rendered")).isTrue()
    }

    @Test
    fun togglingRenderedReloadsMatchingTranscriptUrls() {
        val rendered = PlaybackFallback.transcriptChain(resolution, portalSrt, preferRendered = true)
        val original = PlaybackFallback.transcriptChain(resolution, portalSrt, preferRendered = false)
        assertThat(rendered.first()).contains("/v2/audio/")
        assertThat(rendered.first()).endsWith(".srt")
        assertThat(original.first()).contains("/v2/transcripts/")
        assertThat(rendered.first()).isNotEqualTo(original.first())
        assertThat(PlaybackSourcePolicy.useRendered(preferRendered = true, resolution)).isTrue()
        assertThat(PlaybackSourcePolicy.useRendered(preferRendered = false, resolution)).isFalse()
    }

    @Test
    fun enhanceNeverUsesLocalCache() {
        assertThat(
            PlaybackSourcePolicy.shouldPlayLocal(
                enhanceOn = true,
                resolution = resolution,
                localVersion = "original",
                useRendered = false,
            ),
        ).isFalse()
    }
}
