package com.bahnseninstitute.android.data.remote

import com.bahnseninstitute.android.data.bible.BibleCanon
import com.bahnseninstitute.android.data.listen.ListenHistory
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EnhanceParserTest {
    @Test
    fun parsesLiveEnhanceStatus() {
        val raw = """
            {"e1":{"available":true,"id":"e1","latency_sec":0.0509,"latency_method":"burst_onset","name":"FastEnhancer"},
             "e3":{"available":true,"id":"e3","latency_sec":0.1024,"latency_method":"burst_onset","name":"DeepFilterNet"}}
        """.trimIndent()
        val status = EnhanceParser.parseStatus(raw)
        assertThat(status.e3Available).isTrue()
        assertThat(status.e3LatencySec).isWithin(0.0001).of(0.1024)
        assertThat(status.pending).isFalse()
        assertThat(status.e3Name).isEqualTo("DeepFilterNet")
    }

    @Test
    fun pendingWhenLatencyMethodStale() {
        val status = EnhanceParser.parseStatus(
            """{"e3":{"available":true,"latency_sec":0.06,"latency_method":"pending"}}""",
        )
        assertThat(status.pending).isTrue()
    }

    @Test
    fun latencyPrefersMilliseconds() {
        assertThat(EnhanceParser.parseLatencySec("""{"latency_ms":120}""")).isWithin(0.0001).of(0.12)
        assertThat(EnhanceParser.parseLatencySec("""{"latency_sec":0.08}""")).isWithin(0.0001).of(0.08)
    }
}

class PassageParserTest {
    @Test
    fun parsesNkjvChapter() {
        val raw = javaClass.classLoader!!.getResource("kjv_matthew.json")!!.readText()
        val passage = PassageParser.parsePassage(raw)
        assertThat(passage.book).isEqualTo("Matthew")
        assertThat(passage.chapter).isEqualTo(5)
        assertThat(passage.verse).isEqualTo(17)
        assertThat(passage.endVerse).isEqualTo(20)
        assertThat(passage.translation).isEqualTo("NKJV")
        assertThat(passage.verses).hasSize(4)
        assertThat(passage.verses[0].verse).isEqualTo(17)
        assertThat(passage.verses[0].text).contains("destroy the Law")
    }

    @Test
    fun parsesKjvParseResponse() {
        val raw = javaClass.classLoader!!.getResource("kjv_parse.json")!!.readText()
        val parsed = PassageParser.parseParseResponse(raw)
        assertThat(parsed.passage!!.book).isEqualTo("Matthew")
        assertThat(parsed.refs).isNotEmpty()
        assertThat(parsed.refs[0].raw).isEqualTo("Matthew 5:17-20")
    }

    @Test
    fun parsesSermonMetaWithEmbeddedPassage() {
        val raw = javaClass.classLoader!!.getResource("sermon_meta.json")!!.readText()
        val meta = PassageParser.parseSermonMeta(raw)
        assertThat(meta.found).isTrue()
        assertThat(meta.panel).isEqualTo("kjv")
        assertThat(meta.bibleText).isEqualTo("Matthew 5:17-20")
        assertThat(meta.passage!!.verses).hasSize(4)
        assertThat(meta.refs[0].book).isEqualTo("Matthew")
    }

    @Test
    fun cyclesTranslations() {
        assertThat(PassageParser.nextTranslation("nkjv")).isEqualTo("kjv")
        assertThat(PassageParser.nextTranslation("kjv")).isEqualTo("asv")
        assertThat(PassageParser.nextTranslation("asv")).isEqualTo("nkjv")
    }

    @Test
    fun acceptsNumericInstitutesBook() {
        val passage = PassageParser.parsePassage(
            """{"kind":"institutes","book":1,"chapter":3,"label":"Inst. 1.3","verses":[{"verse":1,"text":"Hello"}]}""",
        )
        assertThat(passage.book).isEqualTo("1")
        assertThat(passage.chapter).isEqualTo(3)
        assertThat(passage.kind).isEqualTo("institutes")
    }
}

class SearchParserParityTest {
    @Test
    fun groupsVanTilLiveShape() {
        val raw = javaClass.classLoader!!.getResource("search_vantil.json")!!.readText()
        val results = SearchParser.parse(raw)
        assertThat(results.series).hasSize(5)
        assertThat(results.lessons).hasSize(2)
        assertThat(results.keywords).hasSize(1)
        assertThat(results.summaryLine()).isEqualTo("5 series · 2 lessons · 1 keywords")
        assertThat(results.lessons[0].bibleText).contains("Acts 17")
        assertThat(results.keywords[0].timestampSec).isWithin(0.01).of(1426.54)
        assertThat(results.keywords[0].highlightHtml).contains("<mark>legalism</mark>")
    }
}

class ListenHistoryTest {
    @Test
    fun dropsBooksAudioAndFormatsClock() {
        assertThat(ListenHistory.isLecturePath("Brief Synopsis of Theonomy/1.mp3")).isTrue()
        assertThat(ListenHistory.isLecturePath("books-audio/by_this_standard/ch_001.mp3")).isFalse()
        assertThat(ListenHistory.formatClock(6)).isEqualTo("0:06")
        assertThat(ListenHistory.formatClock(125)).isEqualTo("2:05")
        assertThat(ListenHistory.formatClock(3723)).isEqualTo("1:02:03")
        assertThat(ListenHistory.formatClockMs(6_000)).isEqualTo("0:06")
    }
}

class BibleCanonTest {
    @Test
    fun findsBooksAndParsesRefs() {
        assertThat(BibleCanon.books).hasSize(66)
        assertThat(BibleCanon.find("Matt")!!.name).isEqualTo("Matthew")
        assertThat(BibleCanon.find("1 Cor")!!.chapterCount).isEqualTo(16)
        val ref = BibleCanon.parseFirstRef("Matthew 5:17-20")
        assertThat(ref!!.book).isEqualTo("Matthew")
        assertThat(ref.chapter).isEqualTo(5)
        assertThat(ref.verse).isEqualTo(17)
        assertThat(ref.endVerse).isEqualTo(20)
        assertThat(BibleCanon.parseFirstRef("no verse here")).isNull()
    }
}

class PlaybackStreamTest {
    @Test
    fun parsesStreamMode() {
        val result = PlaybackParser.parse(
            """{"mode":"stream","mp3_path":"Law/1.mp3","path":"Law/1.mp3"}""",
            "Law/1.mp3",
        )
        assertThat(result.mode).isEqualTo(PlaybackMode.STREAM)
        assertThat(result.hasAudio).isTrue()
    }
}
