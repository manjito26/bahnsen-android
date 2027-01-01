package com.bahnseninstitute.android.data.srt

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TranslatedCueSyncTest {
    @Test
    fun stretchesCuesWhenAudioIsMoreThanFifteenPercentLonger() {
        val cues = listOf(
            SrtCue(1, 0, 10_000, "ab"),
            SrtCue(2, 10_000, 20_000, "abcd"),
            SrtCue(3, 20_000, 30_000, "ab"),
        )
        val stretched = TranslatedCueSync.maybeResync(cues, 60_000)
        assertThat(stretched).hasSize(3)
        assertThat(stretched[0].startMs).isEqualTo(0)
        assertThat(stretched[0].endMs).isEqualTo(15_000)
        assertThat(stretched[1].startMs).isEqualTo(15_000)
        assertThat(stretched[1].endMs).isEqualTo(45_000)
        assertThat(stretched[2].startMs).isEqualTo(45_000)
        assertThat(stretched[2].endMs).isEqualTo(60_000)
        assertThat(stretched.sumOf { it.text.length }).isEqualTo(cues.sumOf { it.text.length })
    }

    @Test
    fun leavesCuesAloneWhenDurationMatches() {
        val cues = listOf(
            SrtCue(1, 0, 20_000, "hello"),
            SrtCue(2, 20_000, 40_000, "world"),
        )
        assertThat(TranslatedCueSync.maybeResync(cues, 42_000)).isEqualTo(cues)
    }

    @Test
    fun resyncsGodlyAttitudeSpanishVoiceAgainstEnglishTimestampedSrt() {
        // Live lecture: 4719.26 s of Spanish audio, last SRT cue ends ~52:19.470.
        val lastCueEndMs = (52 * 60 + 19) * 1_000L + 470L
        val audioDurationMs = 4_719_260L
        val cues = listOf(
            SrtCue(1, 0, 1_000, "a"),
            SrtCue(642, lastCueEndMs - 2_620, lastCueEndMs, "Todo pensamiento a la obediencia a Cristo."),
        )
        val ratio = kotlin.math.abs(audioDurationMs - lastCueEndMs).toDouble() / lastCueEndMs.toDouble()
        assertThat(ratio).isGreaterThan(TranslatedCueSync.DIVERGENCE)
        val synced = TranslatedCueSync.maybeResync(cues, audioDurationMs)
        assertThat(synced.first().startMs).isEqualTo(0)
        assertThat(synced.last().endMs).isEqualTo(audioDurationMs)
        assertThat(synced.last().startMs).isLessThan(synced.last().endMs)
        assertThat(synced).isNotEqualTo(cues)
    }
}
