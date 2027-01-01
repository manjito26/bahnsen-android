package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.local.TranscriptCacheEntity
import com.bahnseninstitute.android.data.local.TranscriptDao
import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class TranscriptRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var api: BahnsenApi
    private lateinit var dao: FakeTranscriptDao
    private lateinit var repo: TranscriptRepository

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
        dao = FakeTranscriptDao()
        repo = TranscriptRepository(dao, api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun storesActualUrlWhenPreferredRenderedSrt404s() = runBlocking {
        val origin = server.url("/").toString().trimEnd('/')
        val rendered = "$origin/file/bahnsen-institute-media/v2/audio/Zephaniah/1.srt"
        val original = "$origin/file/bahnsen-institute-media/v2/transcripts/Zephaniah/1.srt"
        server.enqueue(MockResponse().setResponseCode(404).setBody("missing rendered"))
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("1\n00:00:00,000 --> 00:00:01,000\nOriginal cues\n"),
        )

        val cues = repo.cuesFor("Zephaniah/1.mp3", listOf(rendered, original)).getOrThrow()
        assertThat(cues).isNotEmpty()
        assertThat(cues[0].text).contains("Original cues")

        val stored = dao.get("Zephaniah/1.mp3", "en")!!
        assertThat(stored.sourceUrl).isEqualTo(original)
        assertThat(stored.sourceUrl).isNotEqualTo(rendered)
        assertThat(stored.srtText).contains("Original cues")
    }

    @Test
    fun refetchesPreferredOnceRenderedSrtBecomesAvailable() = runBlocking {
        val origin = server.url("/").toString().trimEnd('/')
        val rendered = "$origin/file/bahnsen-institute-media/v2/audio/Zephaniah/1.srt"
        val original = "$origin/file/bahnsen-institute-media/v2/transcripts/Zephaniah/1.srt"
        val fallback = listOf(rendered, original)

        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("1\n00:00:00,000 --> 00:00:01,000\nFallback body\n"),
        )
        repo.cuesFor("Zephaniah/1.mp3", fallback).getOrThrow()
        assertThat(dao.get("Zephaniah/1.mp3", "en")!!.sourceUrl).isEqualTo(original)

        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("1\n00:00:00,000 --> 00:41:59,601\nRendered body\n"),
        )
        val cues = repo.cuesFor("Zephaniah/1.mp3", fallback).getOrThrow()
        assertThat(cues[0].text).contains("Rendered body")
        val stored = dao.get("Zephaniah/1.mp3", "en")!!
        assertThat(stored.sourceUrl).isEqualTo(rendered)
        assertThat(stored.srtText).contains("Rendered body")
        assertThat(server.requestCount).isEqualTo(3)
    }

    @Test
    fun spanishFallbackNoticeUsesTranscriptFallbackHeaderOnly() = runBlocking {
        val origin = server.url("/").toString().trimEnd('/')
        val portalEs = "$origin/collection/audio/a.srt?lang=es"
        val spanishRepo = TranscriptRepository(dao, api, mediaLanguage = { "es" })
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("X-Transcript-Lang", "en")
                .setHeader("X-Transcript-Fallback", "1")
                .setBody("1\n00:00:00,000 --> 00:00:01,000\nEnglish fallback\n"),
        )
        val missing = spanishRepo.load("a.mp3", listOf(portalEs), language = "es").getOrThrow()
        assertThat(missing.isSpanishFallback).isTrue()
        assertThat(dao.get("a.mp3", "es")!!.isFallback).isTrue()

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("X-Transcript-Lang", "es")
                .setHeader("X-Transcript-Fallback", "0")
                .setBody("1\n00:00:00,000 --> 00:00:01,000\nSpanish body\n"),
        )
        val present = spanishRepo.load("b.mp3", listOf(portalEs), language = "es").getOrThrow()
        assertThat(present.isSpanishFallback).isFalse()
        assertThat(dao.get("b.mp3", "es")!!.isFallback).isFalse()
    }
}

private class FakeTranscriptDao : TranscriptDao {
    private val items = LinkedHashMap<String, TranscriptCacheEntity>()

    override suspend fun get(mp3Path: String, language: String = "en"): TranscriptCacheEntity? =
        items["$language|$mp3Path"]

    override suspend fun upsert(item: TranscriptCacheEntity) {
        items["${item.language}|${item.mp3Path}"] = item
    }
}
