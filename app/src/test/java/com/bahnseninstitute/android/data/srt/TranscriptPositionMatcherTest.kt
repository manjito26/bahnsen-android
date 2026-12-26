package com.bahnseninstitute.android.data.srt

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TranscriptPositionMatcherTest {
    private val originalDuration = 2_620_000L // 43:40
    private val renderedDuration = 2_519_000L // 41:59

    @Test
    fun mapsDayOfTheLordAcrossIntroTrimAndFasterRenderedAudio() {
        val original = listOf(
            cue(0, 18_000, "This recording is in the public domain."),
            cue(18_000, 34_000, "Welcome to the lecture on Zephaniah."),
            cue(
                745_000,
                752_000,
                "Zephaniah says the day of the lord is a day of wrath and darkness",
            ),
            cue(2_610_000, originalDuration, "Amen."),
        )
        val rendered = listOf(
            cue(0, 16_000, "Welcome to the lecture on Zephaniah."),
            cue(
                727_000,
                734_000,
                "Zephaniah says the day of the lord is a day of wrath and darkness",
            ),
            cue(2_510_000, renderedDuration, "Amen."),
        )
        assertThat(
            TranscriptPositionMatcher.mapPositionMs(
                original,
                746_000,
                rendered,
                originalDuration,
                renderedDuration,
            ),
        ).isEqualTo(727_000)
        assertThat(
            TranscriptPositionMatcher.mapPositionMs(
                rendered,
                728_000,
                original,
                renderedDuration,
                originalDuration,
            ),
        ).isEqualTo(745_000)
    }

    @Test
    fun disambiguatesRepeatedDayOfTheLordNearTheMiddleOccurrence() {
        val original = listOf(
            cue(35_000, 40_000, "the day of the lord"),
            cue(745_000, 750_000, "the day of the lord"),
            cue(2_110_000, 2_115_000, "the day of the lord"),
            cue(2_615_000, originalDuration, "end"),
        )
        val rendered = listOf(
            cue(17_000, 22_000, "the day of the lord"),
            cue(727_000, 732_000, "the day of the lord"),
            cue(2_092_000, 2_097_000, "the day of the lord"),
            cue(2_514_000, renderedDuration, "end"),
        )
        assertThat(
            TranscriptPositionMatcher.mapPositionMs(
                original,
                747_000,
                rendered,
                originalDuration,
                renderedDuration,
            ),
        ).isEqualTo(727_000)
        assertThat(
            TranscriptPositionMatcher.mapPositionMs(
                rendered,
                728_000,
                original,
                renderedDuration,
                originalDuration,
            ),
        ).isEqualTo(745_000)
    }

    @Test
    fun matchesSentenceSplitAcrossWhisperCueBoundary() {
        val whisper = listOf(
            cue(100_000, 102_400, "Zephaniah says the day of the lord"),
            cue(102_400, 105_000, "is a day of wrath and darkness"),
            cue(400_000, 402_000, "unrelated closing remark"),
        )
        val rendered = listOf(
            cue(82_000, 87_000, "Zephaniah says the day of the lord is a day of wrath and darkness"),
            cue(380_000, 382_000, "unrelated closing remark"),
        )
        assertThat(TranscriptPositionMatcher.mapPositionMs(whisper, 101_000, rendered))
            .isEqualTo(82_000)
        assertThat(TranscriptPositionMatcher.mapPositionMs(whisper, 103_200, rendered))
            .isEqualTo(82_000)
        assertThat(TranscriptPositionMatcher.mapPositionMs(rendered, 83_000, whisper))
            .isEqualTo(100_000)
    }

    @Test
    fun emptyCuesFallBackToProportionalDurationOrRawPosition() {
        assertThat(
            TranscriptPositionMatcher.mapPositionMs(
                emptyList(),
                100_000,
                emptyList(),
                sourceDurationMs = 1_000_000,
                targetDurationMs = 800_000,
            ),
        ).isEqualTo(80_000)
        assertThat(
            TranscriptPositionMatcher.mapPositionMs(emptyList(), 100_000, emptyList()),
        ).isEqualTo(100_000)
        val sourceOnly = listOf(cue(0, 10_000, "hello there"))
        assertThat(
            TranscriptPositionMatcher.mapPositionMs(
                sourceOnly,
                5_000,
                emptyList(),
                sourceDurationMs = 10_000,
                targetDurationMs = 8_000,
            ),
        ).isEqualTo(4_000)
    }

    @Test
    fun stripsSpeakerTagsWhenMatching() {
        val original = listOf(
            cue(50_000, 54_000, "[Other speaker] The remnant will be saved"),
        )
        val rendered = listOf(
            cue(32_000, 36_000, "the remnant will be saved"),
        )
        assertThat(TranscriptPositionMatcher.mapPositionMs(original, 51_000, rendered))
            .isEqualTo(32_000)
    }

    private fun cue(startMs: Long, endMs: Long, text: String) =
        SrtCue(index = 1, startMs = startMs, endMs = endMs, text = text)
}
