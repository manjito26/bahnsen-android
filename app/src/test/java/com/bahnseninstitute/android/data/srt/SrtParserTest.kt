package com.bahnseninstitute.android.data.srt

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SrtParserTest {
    @Test
    fun parsesStandardAndDottedMilliseconds() {
        val raw = javaClass.classLoader!!.getResource("sample.srt")!!.readText()
        val cues = SrtParser.parse(raw)
        assertThat(cues).hasSize(4)
        assertThat(cues[0].startMs).isEqualTo(0)
        assertThat(cues[0].endMs).isEqualTo(8_440)
        assertThat(cues[0].text).contains("public domain")
        assertThat(cues[2].startMs).isEqualTo(18_680)
        assertThat(cues[3].text).isEqualTo("Multi-line cue\ncontinues here")
    }

    @Test
    fun ignoresBomAndBlankBlocks() {
        val raw = "\uFEFF\n\n1\n00:00:01,000 --> 00:00:02,000\nHello\n\n\n"
        val cues = SrtParser.parse(raw)
        assertThat(cues).hasSize(1)
        assertThat(cues[0].text).isEqualTo("Hello")
        assertThat(cues[0].startMs).isEqualTo(1_000)
    }

    @Test
    fun activeIndexFollowsPlaybackPosition() {
        val cues = SrtParser.parse(
            """
            1
            00:00:00,000 --> 00:00:05,000
            First
            2
            00:00:05,000 --> 00:00:10,000
            Second
            """.trimIndent(),
        )
        assertThat(SrtParser.activeIndex(cues, 0)).isEqualTo(0)
        assertThat(SrtParser.activeIndex(cues, 4_999)).isEqualTo(0)
        assertThat(SrtParser.activeIndex(cues, 5_000)).isEqualTo(1)
        assertThat(SrtParser.formatTimestamp(65_000)).isEqualTo("1:05")
        assertThat(SrtParser.formatTimestamp(3_661_000)).isEqualTo("1:01:01")
        assertThat(SrtParser.currentIndex(cues, 1_000)).isEqualTo(0)
        assertThat(SrtParser.currentIndex(cues, 5_000)).isEqualTo(1)
        assertThat(SrtParser.currentIndex(cues, 4_500)).isEqualTo(0)
    }

    @Test
    fun emptyInputYieldsNoCues() {
        assertThat(SrtParser.parse("")).isEmpty()
        assertThat(SrtParser.parse("not an srt")).isEmpty()
    }
}
