package com.bahnseninstitute.android.data.remote

import com.google.common.truth.Truth.assertThat
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class BahnsenApiFallbackTest {
    private lateinit var server: MockWebServer
    private lateinit var api: BahnsenApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = BahnsenApi(
            client = OkHttpClient.Builder()
                .connectTimeout(2, TimeUnit.SECONDS)
                .readTimeout(2, TimeUnit.SECONDS)
                .build(),
            baseUrl = server.url("/collection/"),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun fetchFirstSuccessfulSkips404AndEmptyBodies() {
        server.enqueue(MockResponse().setResponseCode(404).setBody("missing"))
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        server.enqueue(MockResponse().setResponseCode(500).setBody("err"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("1\n00:00:00,000 --> 00:00:01,000\nHello\n"))
        val body = api.fetchFirstSuccessful(
            listOf(
                server.url("/v2/transcripts/a.srt").toString(),
                server.url("/v2/empty.srt").toString(),
                server.url("/v1/a.srt").toString(),
                server.url("/audio/a.srt").toString(),
            ),
        )
        assertThat(body).contains("Hello")
        assertThat(server.requestCount).isEqualTo(4)
    }

    @Test
    fun fetchTranscriptWithSourceRecordsTheUrlThatActuallyReturned200() {
        server.enqueue(MockResponse().setResponseCode(404).setBody("no rendered srt"))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("1\n00:00:00,000 --> 00:00:02,000\nOriginal srt\n"),
        )
        val origin = server.url("/").toString().trimEnd('/')
        val rendered = "$origin/file/bahnsen-institute-media/v2/audio/Zephaniah/a.srt"
        val original = "$origin/file/bahnsen-institute-media/v2/transcripts/Zephaniah/a.srt"
        val fetched = api.fetchTranscriptWithSource("Zephaniah/a.mp3", listOf(rendered, original))
        assertThat(fetched.srtText).contains("Original srt")
        assertThat(fetched.actualUrl).isEqualTo(original)
        assertThat(fetched.actualUrl).isNotEqualTo(rendered)
        assertThat(server.requestCount).isEqualTo(2)
    }

    @Test
    fun fetchTranscriptWalksV2ThenV1ThenPortalOn404() {
        server.enqueue(MockResponse().setResponseCode(404).setBody("no v2"))
        server.enqueue(MockResponse().setResponseCode(404).setBody("no v1"))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("1\n00:00:00,000 --> 00:00:02,000\nPortal srt\n"),
        )
        val origin = server.url("/").toString().trimEnd('/')
        val srt = api.fetchTranscript(
            "1 Peter/1_Peter_11_1_of_42.mp3",
            listOf(
                "$origin/file/bahnsen-institute-media/v2/transcripts/1 Peter/1_Peter_11_1_of_42.srt",
                "$origin/file/bahnsen-institute-media/v1/1 Peter/1_Peter_11_1_of_42.srt",
                "$origin/collection/audio/1 Peter/1_Peter_11_1_of_42.srt",
            ),
        )
        assertThat(srt).contains("Portal srt")
        val paths = (0 until server.requestCount).map { server.takeRequest().path }
        assertThat(paths[0]).contains("/v2/transcripts/")
        assertThat(paths[1]).contains("/v1/")
        assertThat(paths[2]).contains("/collection/audio/")
        assertThat(paths[0]).contains("1%20Peter")
        assertThat(paths[1]).contains("1%20Peter")
    }

    @Test
    fun fetchTranscriptFallsBackToPortalAudioUrlWithoutPlaybackList() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("1\n00:00:00,000 --> 00:00:01,000\nLegacy\n"))
        val srt = api.fetchTranscript("Law/1.mp3")
        assertThat(srt).contains("Legacy")
        val recorded = server.takeRequest()
        assertThat(recorded.path).isEqualTo("/collection/audio/Law/1.srt")
    }

    @Test
    fun resolvePlaybackThenFetchTranscriptUsesCachedFallbackList() {
        server.enqueue(MockResponse().setBody(LIVE_PLAYBACK_V1.trimIndent()))
        val resolution = api.resolvePlayback("1 Peter/1_Peter_11_1_of_42.mp3")
        assertThat(resolution.transcriptFallback).isNotEmpty()

        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(200).setBody("1\n00:00:00,000 --> 00:00:01,000\nV1 srt\n"))
        val rewritten = resolution.transcriptFallback.map { url ->
            url.replace("https://f005.backblazeb2.com", server.url("/").toString().trimEnd('/'))
                .replace("https://www.bahnseninstitute.com", server.url("/").toString().trimEnd('/'))
        }
        val srt = api.fetchTranscript(resolution.mp3Path, rewritten)
        assertThat(srt).contains("V1 srt")
        assertThat(server.requestCount).isEqualTo(3)
    }

    @Test
    fun fetchLectureTextWalksDownloadThenDerivedTxtThenPortal() {
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(200).setBody("Lecture text from B2"))
        server.enqueue(MockResponse().setBody(LIVE_PLAYBACK_V1.trimIndent()))
        val playback = PlaybackParser.parse(LIVE_PLAYBACK_V1, "1 Peter/1_Peter_11_1_of_42.mp3")
        val rewrittenAudio = playback.copy(
            v1AudioUrl = server.url("/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3").toString(),
            audioUrl = server.url("/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3").toString(),
            portalAudioUrl = server.url("/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3").toString(),
            localAudioUrl = server.url("/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3").toString() + "?source=local",
            v2AudioUrl = null,
            renderedAudioUrl = null,
        )
        val chain = PlaybackFallback.txtChain(
            rewrittenAudio,
            downloadTxtUrl = server.url("/collection/download_txt/1%20Peter/1_Peter_11_1_of_42.txt").toString(),
            portalTxtUrl = server.url("/collection/audio/1%20Peter/1_Peter_11_1_of_42.txt").toString(),
        )
        val body = api.fetchFirstSuccessful(chain)
        assertThat(body).isEqualTo("Lecture text from B2")
        assertThat(server.takeRequest().path).contains("/download_txt/")
        assertThat(server.takeRequest().path).contains(".txt")
    }

    @Test
    fun audioFallbackWalkerMatches404Advance() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V2, "1 Peter/1_Peter_11_1_of_42.mp3")
        val chain = PlaybackFallback.audioChain(resolution, preferRendered = true)
        val walker = SourceFallbackWalker()
        walker.reset(chain)
        assertThat(walker.current()).contains("/v2/")
        val after404 = walker.advanceOnFailure()
        assertThat(after404).contains("/v1/")
        val afterSecond404 = walker.advanceOnFailure()
        assertThat(afterSecond404).contains("/collection/audio/")
        assertThat(afterSecond404).endsWith(".mp3")
        val hls = walker.advanceOnFailure()
        assertThat(hls).endsWith(".m3u8")
        assertThat(walker.advanceOnFailure()).isNull()
    }

    @Test
    fun resolvePlaybackCompletesLiveCollectionStreamFallbacks() {
        server.enqueue(MockResponse().setBody(LIVE_PLAYBACK_COLLECTION_STREAM.trimIndent()))
        val resolution = api.resolvePlayback("1 Peter/1_Peter_11_1_of_42.mp3")
        assertThat(resolution.mode).isEqualTo(PlaybackMode.STREAM)
        assertThat(resolution.mediaBackend).isEqualTo("b2")
        assertThat(resolution.audioFallback).isNotEmpty()
        assertThat(resolution.renderedAudioFallback).isNotEmpty()
        assertThat(resolution.transcriptFallback).isNotEmpty()
        assertThat(resolution.v1AudioUrl).contains("/v1/1%20Peter/")
        assertThat(resolution.v2AudioUrl).contains("/v2/audio/1%20Peter/")
        assertThat(resolution.portalAudioUrl).contains("/collection/audio/")
        assertThat(resolution.renderedSrtUrl).contains("/v2/audio/")
        val rendered = PlaybackFallback.audioChain(resolution, preferRendered = true)
        assertThat(rendered.first()).contains("/v2/audio/")
        assertThat(rendered.any { it.contains("/collection/audio/") && it.endsWith(".mp3") }).isTrue()
        val original = PlaybackFallback.audioChain(resolution, preferRendered = false)
        assertThat(original.first()).contains("/v1/")
        assertThat(original.none { it.contains("/v2/audio/") && it.endsWith(".mp3") }).isTrue()
    }

    @Test
    fun probeSpanishAudioReadsLocationWithoutFollowingRedirect() {
        val location =
            "https://f005.backblazeb2.com/file/bahnsen-institute-media/es/v1/A%20Godly%20Attitude/file.mp3"
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .setHeader("Location", location)
                .setBody("redirect html"),
        )
        val probe = api.probeSpanishAudio("A Godly Attitude/file.mp3")
        assertThat(probe.reachable).isTrue()
        assertThat(probe.spanishVoice).isTrue()
        assertThat(probe.location).contains("/bahnsen-institute-media/es/")
        assertThat(server.requestCount).isEqualTo(1)
        val recorded = server.takeRequest()
        assertThat(recorded.method).isEqualTo("GET")
        assertThat(recorded.path).contains("/collection/audio/")
        assertThat(recorded.path).contains("lang=es")
        assertThat(recorded.path).contains(".mp3")
    }

    @Test
    fun probeSpanishAudioEnglishOriginalIsNotSpanishVoice() {
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .setHeader(
                    "Location",
                    "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
                ),
        )
        val probe = api.probeSpanishAudio("1 Peter/1_Peter_11_1_of_42.mp3")
        assertThat(probe.reachable).isTrue()
        assertThat(probe.spanishVoice).isFalse()
    }

    @Test
    fun resolvePlaybackSpanishUsesAudioRouteLocationNotPlaybackFields() {
        server.enqueue(MockResponse().setBody(LIVE_PLAYBACK_COLLECTION_STREAM.trimIndent()))
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .setHeader(
                    "Location",
                    "https://f005.backblazeb2.com/file/bahnsen-institute-media/es/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
                ),
        )
        val resolution = api.resolvePlayback("1 Peter/1_Peter_11_1_of_42.mp3", lang = MediaLang.ES)
        assertThat(resolution.spanishVoice).isTrue()
        assertThat(resolution.audioFallback.first()).contains("/bahnsen-institute-media/es/")
        val playbackReq = server.takeRequest()
        assertThat(playbackReq.path).contains("/playback")
        assertThat(playbackReq.path).doesNotContain("lang=es")
        val probeReq = server.takeRequest()
        assertThat(probeReq.path).contains("/audio/")
        assertThat(probeReq.path).contains("lang=es")
    }

    @Test
    fun fetchTranscriptFallbackHeaderOneIsTheOnlyMissingNotice() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("X-Transcript-Lang", "en")
                .setHeader("X-Transcript-Fallback", "1")
                .setBody("1\n00:00:00,000 --> 00:00:01,000\nEnglish srt\n"),
        )
        val fetched = api.fetchTranscriptWithSource(
            "a.mp3",
            listOf(server.url("/collection/audio/a.srt?lang=es").toString()),
        )
        assertThat(fetched.isFallback).isTrue()
        assertThat(fetched.srtText).contains("English srt")
    }

    @Test
    fun fetchTranscriptFallbackHeaderZeroDoesNotWarn() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("X-Transcript-Lang", "es")
                .setHeader("X-Transcript-Fallback", "0")
                .setBody("1\n00:00:00,000 --> 00:00:01,000\nSpanish srt\n"),
        )
        val fetched = api.fetchTranscriptWithSource(
            "a.mp3",
            listOf(server.url("/collection/audio/a.srt?lang=es").toString()),
        )
        assertThat(fetched.isFallback).isFalse()
    }

    @Test
    fun fetchTranscriptWithoutFallbackHeaderDoesNotWarnEvenForEnglishUrl() {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("1\n00:00:00,000 --> 00:00:01,000\nPlain srt\n"),
        )
        val fetched = api.fetchTranscriptWithSource(
            "a.mp3",
            listOf(server.url("/collection/audio/a.srt?lang=es").toString()),
        )
        assertThat(fetched.isFallback).isFalse()
    }
}
