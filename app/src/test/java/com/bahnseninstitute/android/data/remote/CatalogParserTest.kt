package com.bahnseninstitute.android.data.remote

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CatalogParserTest {
    @Test
    fun parsesLiveShapedCatalog() {
        val raw = javaClass.classLoader!!.getResource("catalog_sample.json")!!.readText()
        val snapshot = CatalogParser.parse(raw)
        assertThat(snapshot.lessonCount).isEqualTo(4)
        assertThat(snapshot.series).hasSize(2)
        assertThat(snapshot.series[1].children).hasSize(1)
        assertThat(snapshot.series[1].children[0].name).isEqualTo("Ancient & Medieval Philosophy")
        val theonomy = snapshot.seriesByName.getValue("Brief Synopsis of Theonomy")
        assertThat(theonomy.lessons).hasSize(2)
        assertThat(theonomy.lessons[0].mp3Path).endsWith(".mp3")
        assertThat(theonomy.lessons[0].saTitle).contains("Theonomy")
        assertThat(theonomy.lessons[0].bibleText).isEqualTo("Matthew 5:17-20")
        val parent = snapshot.seriesByName.getValue("History of Philosophy")
        assertThat(parent.lessons).isEmpty()
        assertThat(parent.children).isNotEmpty()
    }

    @Test
    fun ignoresUnknownKeys() {
        val raw = """
            {"lesson_count":1,"series":[{"name":"X","count":1,"extra":true}],
             "series_by_name":{"X":{"name":"X","count":1,"lessons":[{"mp3_path":"X/a.mp3","title":"A","index":1,"foo":1}]}}}
        """.trimIndent()
        val snapshot = CatalogParser.parse(raw)
        assertThat(snapshot.seriesByName.getValue("X").lessons[0].title).isEqualTo("A")
    }
}

class PlaybackParserTest {
    @Test
    fun parsesHlsModeFromLiveShape() {
        val raw = """{"mode":"hls","mp3_path":"1 Peter/1_Peter_11_1_of_42.mp3","path":"1 Peter/1_Peter_11_1_of_42/index.m3u8"}"""
        val result = PlaybackParser.parse(raw, "1 Peter/1_Peter_11_1_of_42.mp3")
        assertThat(result.mode).isEqualTo(PlaybackMode.HLS)
        assertThat(result.hasAudio).isTrue()
        assertThat(result.mediaPath).isEqualTo("1 Peter/1_Peter_11_1_of_42/index.m3u8")
    }

    @Test
    fun parsesMp3ModeAndFallsBackToRequestedPath() {
        val raw = """{"mode":"mp3","mp3_path":"Proverbs/001.mp3","path":"Proverbs/001.mp3"}"""
        val result = PlaybackParser.parse(raw, "Proverbs/001.mp3")
        assertThat(result.mode).isEqualTo(PlaybackMode.MP3)
        assertThat(result.mediaPath).isEqualTo("Proverbs/001.mp3")
    }

    @Test
    fun treatsUnknownModeAsUnavailable() {
        val result = PlaybackParser.parse("""{"mode":"none"}""", "covenant/missing.mp3")
        assertThat(result.mode).isEqualTo(PlaybackMode.UNAVAILABLE)
        assertThat(result.hasAudio).isFalse()
    }

    @Test
    fun unavailableHelper() {
        val result = PlaybackParser.unavailable("covenant/1.mp3")
        assertThat(result.hasAudio).isFalse()
        assertThat(result.mp3Path).isEqualTo("covenant/1.mp3")
    }
}

class SearchParserTest {
    @Test
    fun parsesCategorizedSearchResponse() {
        val raw = """
            {"book_matches":[],"categories":[
              {"id":"series","label":"Series","items":[{"kind":"series","name":"Theonomy vs. Autonomy","count":4}]},
              {"id":"lessons","label":"Lectures","items":[{
                "kind":"lesson","title":"Brief Synopsis","name":"Brief Synopsis",
                "series":"Brief Synopsis of Theonomy","mp3_path":"Brief Synopsis of Theonomy/1.mp3",
                "bible_text":"Matthew 5:17-20"
              }]}
            ]}
        """.trimIndent()
        val results = SearchParser.parse(raw)
        assertThat(results.series).hasSize(1)
        assertThat(results.series[0].lessonCount).isEqualTo(4)
        assertThat(results.lessons).hasSize(1)
        assertThat(results.lessons[0].mp3Path).endsWith("1.mp3")
    }

    @Test
    fun dropsPortalBookMatchesFromResults() {
        val raw = """
            {"book_matches":[{"kind":"book","title":"By This Standard","book_id":"bts","chapter_count":20}],
             "book_name_matches":[{"kind":"book","title":"Always Ready","book_id":"ar"}],
             "categories":[
               {"id":"series","label":"Series","items":[{"kind":"series","name":"Covenant Theology","count":16}]},
               {"id":"books","label":"Books","items":[{"kind":"book","title":"By This Standard","book_id":"bts"}]}
             ]}
        """.trimIndent()
        val results = SearchParser.parse(raw)
        assertThat(results.series).hasSize(1)
        assertThat(results.lessons).isEmpty()
        assertThat(results.keywords).isEmpty()
        assertThat(results.summaryLine()).isEqualTo("1 series")
        assertThat(results.summaryLine()).doesNotContain("book")
    }
}
