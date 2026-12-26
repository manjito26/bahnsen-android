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
        assertThat(result.v2Audio).isFalse()
        assertThat(result.audioFallback).isEmpty()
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

    @Test
    fun parsesLiveB2PayloadWhenV2AudioIsFalse() {
        val result = PlaybackParser.parse(LIVE_PLAYBACK_V1, "1 Peter/1_Peter_11_1_of_42.mp3")
        assertThat(result.mode).isEqualTo(PlaybackMode.HLS)
        assertThat(result.hasAudio).isTrue()
        assertThat(result.mediaBackend).isEqualTo("b2")
        assertThat(result.b2BaseUrl).isEqualTo("https://f005.backblazeb2.com/file/bahnsen-institute-media/")
        assertThat(result.audioSource).isEqualTo("v1")
        assertThat(result.audioVersions).containsExactly("original")
        assertThat(result.v2Audio).isFalse()
        assertThat(result.renderedAudio).isFalse()
        assertThat(result.hasRenderedAudio).isFalse()
        assertThat(result.audioUrl).isEqualTo(
            "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
        )
        assertThat(result.v1AudioUrl).isEqualTo(result.audioUrl)
        assertThat(result.v2AudioUrl).isNull()
        assertThat(result.renderedAudioUrl).isNull()
        assertThat(result.hlsUrl).endsWith("/1%20Peter/1_Peter_11_1_of_42/index.m3u8")
        assertThat(result.srtPath).isEqualTo("1 Peter/1_Peter_11_1_of_42.srt")
        assertThat(result.transcriptSource).isEqualTo("v2")
        assertThat(result.v2Transcript).isTrue()
        assertThat(result.v2SrtUrl).contains("/v2/transcripts/1%20Peter/")
        assertThat(result.audioFallback).hasSize(2)
        assertThat(result.audioFallback[0]).contains("/v1/1%20Peter/")
        assertThat(result.audioFallback[1]).contains("/collection/audio/1%20Peter/")
        assertThat(result.transcriptFallback).hasSize(3)
        assertThat(result.transcriptFallback[0]).contains("/v2/transcripts/")
        assertThat(result.transcriptFallback[1]).contains("/v1/1%20Peter/")
        assertThat(result.transcriptFallback[2]).contains("/collection/audio/")
    }

    @Test
    fun parsesLiveB2PayloadWhenV2AudioIsTrue() {
        val result = PlaybackParser.parse(LIVE_PLAYBACK_V2, "1 Peter/1_Peter_11_1_of_42.mp3")
        assertThat(result.v2Audio).isTrue()
        assertThat(result.renderedAudio).isTrue()
        assertThat(result.hasRenderedAudio).isTrue()
        assertThat(result.audioSource).isEqualTo("v2")
        assertThat(result.audioVersions).containsExactly("rendered", "original").inOrder()
        assertThat(result.v2AudioUrl).contains("/v2/audio/1%20Peter/")
        assertThat(result.renderedAudioUrl).isEqualTo(result.v2AudioUrl)
        assertThat(result.renderedAudioFallback).hasSize(3)
        assertThat(result.renderedAudioFallback[0]).contains("/v2/")
        assertThat(result.renderedAudioFallback[1]).contains("/v1/")
        assertThat(result.renderedAudioFallback[2]).contains("/collection/audio/")
    }

    @Test
    fun parsesLiveCollectionStreamPayload() {
        val result = PlaybackParser.parse(LIVE_PLAYBACK_COLLECTION_STREAM, "1 Peter/1_Peter_11_1_of_42.mp3")
        assertThat(result.mode).isEqualTo(PlaybackMode.STREAM)
        assertThat(result.hasAudio).isTrue()
        assertThat(result.mediaBackend).isEqualTo("b2")
        assertThat(result.v2Audio).isTrue()
        assertThat(result.renderedAudio).isTrue()
        assertThat(result.hasRenderedAudio).isTrue()
        assertThat(result.audioSource).isEqualTo("v1")
        assertThat(result.audioVersions).containsExactly("original", "rendered").inOrder()
        assertThat(result.renderedSrtUrl).isEqualTo(
            "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/audio/1%20Peter/1_Peter_11_1_of_42.srt",
        )
        assertThat(result.v2AudioSrtUrl).isEqualTo(result.renderedSrtUrl)
        assertThat(result.audioFallback).isEmpty()
        assertThat(result.renderedAudioFallback).isEmpty()
        assertThat(result.transcriptFallback).isEmpty()
        assertThat(result.v1AudioUrl).isNull()
        assertThat(result.v2AudioUrl).isNull()
    }

    @Test
    fun ignoresUnknownPlaybackKeysAndNullLists() {
        val raw = """
            {"mode":"hls","mp3_path":"Law/1.mp3","path":"Law/1/index.m3u8",
             "v2_audio":null,"audio_fallback":null,"extra":true,
             "audio_url":"https://example.com/v1/Law/1.mp3"}
        """.trimIndent()
        val result = PlaybackParser.parse(raw, "Law/1.mp3")
        assertThat(result.mode).isEqualTo(PlaybackMode.HLS)
        assertThat(result.v2Audio).isFalse()
        assertThat(result.audioFallback).isEmpty()
        assertThat(result.audioUrl).isEqualTo("https://example.com/v1/Law/1.mp3")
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

internal const val LIVE_PLAYBACK_V1 = """
{
  "mode": "hls",
  "path": "1 Peter/1_Peter_11_1_of_42/index.m3u8",
  "mp3_path": "1 Peter/1_Peter_11_1_of_42.mp3",
  "media_backend": "b2",
  "b2_base_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/",
  "audio_source": "v1",
  "audio_versions": ["original"],
  "v2_audio": false,
  "rendered_audio": false,
  "audio_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
  "v1_audio_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
  "v2_audio_url": null,
  "rendered_audio_url": null,
  "local_audio_url": "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3?source=local",
  "portal_audio_url": "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3",
  "hls_url": "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42/index.m3u8",
  "srt_path": "1 Peter/1_Peter_11_1_of_42.srt",
  "transcript_source": "v2",
  "v2_transcript": true,
  "srt_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/transcripts/1%20Peter/1_Peter_11_1_of_42.srt",
  "v2_srt_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/transcripts/1%20Peter/1_Peter_11_1_of_42.srt",
  "v1_srt_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.srt",
  "local_srt_url": "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt?source=local",
  "portal_srt_url": "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt",
  "audio_fallback": [
    "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
    "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3"
  ],
  "rendered_audio_fallback": [
    "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
    "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3"
  ],
  "transcript_fallback": [
    "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/transcripts/1%20Peter/1_Peter_11_1_of_42.srt",
    "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.srt",
    "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt"
  ]
}
"""

internal const val LIVE_PLAYBACK_V2 = """
{
  "mode": "hls",
  "path": "1 Peter/1_Peter_11_1_of_42/index.m3u8",
  "mp3_path": "1 Peter/1_Peter_11_1_of_42.mp3",
  "media_backend": "b2",
  "b2_base_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/",
  "audio_source": "v2",
  "audio_versions": ["rendered", "original"],
  "v2_audio": true,
  "rendered_audio": true,
  "audio_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/audio/1%20Peter/1_Peter_11_1_of_42.mp3",
  "v1_audio_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
  "v2_audio_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/audio/1%20Peter/1_Peter_11_1_of_42.mp3",
  "rendered_audio_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/audio/1%20Peter/1_Peter_11_1_of_42.mp3",
  "local_audio_url": "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3?source=local",
  "portal_audio_url": "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3",
  "hls_url": "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42/index.m3u8",
  "srt_path": "1 Peter/1_Peter_11_1_of_42.srt",
  "transcript_source": "v2",
  "v2_transcript": true,
  "srt_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/transcripts/1%20Peter/1_Peter_11_1_of_42.srt",
  "v2_srt_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/transcripts/1%20Peter/1_Peter_11_1_of_42.srt",
  "v1_srt_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.srt",
  "local_srt_url": "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt?source=local",
  "portal_srt_url": "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt",
  "audio_fallback": [
    "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
    "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3"
  ],
  "rendered_audio_fallback": [
    "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/audio/1%20Peter/1_Peter_11_1_of_42.mp3",
    "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
    "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3"
  ],
  "transcript_fallback": [
    "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/transcripts/1%20Peter/1_Peter_11_1_of_42.srt",
    "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.srt",
    "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt"
  ]
}
"""

/** Exact live shape from `GET /collection/playback?file=1 Peter/1_Peter_11_1_of_42.mp3`. */
internal const val LIVE_PLAYBACK_COLLECTION_STREAM = """
{
  "audio_source": "v1",
  "audio_versions": ["original", "rendered"],
  "media_backend": "b2",
  "mode": "stream",
  "mp3_path": "1 Peter/1_Peter_11_1_of_42.mp3",
  "path": "1 Peter/1_Peter_11_1_of_42.mp3",
  "rendered_audio": true,
  "rendered_srt": true,
  "rendered_srt_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/audio/1%20Peter/1_Peter_11_1_of_42.srt",
  "transcript_source": "v2",
  "v2_audio": true,
  "v2_audio_srt_url": "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/audio/1%20Peter/1_Peter_11_1_of_42.srt",
  "v2_transcript": true
}
"""
