package com.bahnseninstitute.android.data.offline

import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.LIVE_PLAYBACK_V2
import com.bahnseninstitute.android.data.remote.PlaybackFallback
import com.bahnseninstitute.android.data.remote.PlaybackParser
import com.google.common.truth.Truth.assertThat
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory

class MediaDownloadFallbackTest {
    private lateinit var server: MockWebServer
    private lateinit var api: BahnsenApi
    private lateinit var dir: File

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
        dir = createTempDirectory("offline-dl").toFile()
    }

    @After
    fun tearDown() {
        server.shutdown()
        dir.deleteRecursively()
    }

    @Test
    fun walksV2ThenV1ThenPortalAndWritesFile() {
        val dest = File(dir, "audio.mp3")
        server.enqueue(MockResponse().setResponseCode(404).setBody("no v2"))
        server.enqueue(MockResponse().setResponseCode(500).setBody("no v1"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("ID3PORTAL"))
        val origin = server.url("/").toString().trimEnd('/')
        val result = api.downloadFirstSuccessful(
            listOf(
                "$origin/file/bahnsen-institute-media/v2/1%20Peter/a.mp3",
                "$origin/file/bahnsen-institute-media/v1/1%20Peter/a.mp3",
                "$origin/collection/audio/1%20Peter/a.mp3",
            ),
            dest,
        )
        assertThat(dest.exists()).isTrue()
        assertThat(dest.readText()).isEqualTo("ID3PORTAL")
        assertThat(result.bytes).isEqualTo(dest.length())
        assertThat(result.version).isEqualTo("original")
        assertThat(File(dir, "audio.mp3.part").exists()).isFalse()
        val paths = (0 until server.requestCount).map { server.takeRequest().path }
        assertThat(paths[0]).contains("/v2/")
        assertThat(paths[1]).contains("/v1/")
        assertThat(paths[2]).contains("/collection/audio/")
    }

    @Test
    fun prefersRenderedChainWhenV2AudioAvailable() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V2, "1 Peter/1_Peter_11_1_of_42.mp3")
        val chain = PlaybackFallback.mp3DownloadChain(resolution, preferRendered = true)
        assertThat(chain.first()).contains("/v2/")
        val original = PlaybackFallback.mp3DownloadChain(resolution, preferRendered = false)
        assertThat(original.first()).contains("/v1/")
        assertThat(original.none { it.contains("/v2/") }).isTrue()
    }

    @Test
    fun skipsHlsUrls() {
        val dest = File(dir, "audio.mp3")
        server.enqueue(MockResponse().setResponseCode(200).setBody("MP3DATA"))
        val origin = server.url("/").toString().trimEnd('/')
        api.downloadFirstSuccessful(
            listOf(
                "$origin/audio/lecture/index.m3u8",
                "$origin/file/v1/lecture.mp3",
            ),
            dest,
        )
        assertThat(dest.readText()).isEqualTo("MP3DATA")
        assertThat(server.requestCount).isEqualTo(1)
        assertThat(server.takeRequest().path).contains("lecture.mp3")
    }

    @Test
    fun deletesPartialFileWhenEverySourceFails() {
        val dest = File(dir, "audio.mp3")
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(
            MockResponse()
                .setBody("PARTIAL-AUDIO-BYTES")
                .setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY),
        )
        val origin = server.url("/").toString().trimEnd('/')
        val thrown = runCatching {
            api.downloadFirstSuccessful(
                listOf("$origin/v2.mp3", "$origin/v1.mp3"),
                dest,
            )
        }
        assertThat(thrown.isFailure).isTrue()
        assertThat(dest.exists()).isFalse()
        assertThat(File(dir, "audio.mp3.part").exists()).isFalse()
        dir.listFiles()?.forEach { assertThat(it.name).doesNotContain(".part") }
    }
}
