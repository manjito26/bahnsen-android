package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.local.OfflineMediaDao
import com.bahnseninstitute.android.data.local.OfflineMediaEntity
import com.bahnseninstitute.android.data.offline.AutoCacheLimit
import com.bahnseninstitute.android.data.offline.MemoryOfflinePreferences
import com.bahnseninstitute.android.data.offline.OfflineCachePolicy
import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory

class OfflineRepositoryTest {
    private lateinit var dao: FakeOfflineMediaDao
    private lateinit var root: File
    private lateinit var clock: MutableClock
    private lateinit var settings: MemoryOfflinePreferences
    private lateinit var server: MockWebServer
    private lateinit var api: BahnsenApi
    private lateinit var repo: OfflineRepository

    @Before
    fun setUp() {
        dao = FakeOfflineMediaDao()
        root = createTempDirectory("offline-media").toFile()
        clock = MutableClock(1_700_000_000_000L)
        settings = MemoryOfflinePreferences(autoCacheEnabled = true, autoCacheLimit = AutoCacheLimit.MB_500)
        server = MockWebServer()
        server.start()
        api = BahnsenApi(
            client = OkHttpClient.Builder()
                .connectTimeout(2, TimeUnit.SECONDS)
                .readTimeout(2, TimeUnit.SECONDS)
                .build(),
            baseUrl = server.url("/collection/"),
        )
        repo = OfflineRepository(dao, api, settings, root, clock, preferRendered = { true })
    }

    @After
    fun tearDown() {
        server.shutdown()
        root.deleteRecursively()
    }

    @Test
    fun localFirstLookupReturnsValidFileAndTouchesLru() = runBlocking {
        val file = File(root, "ready.mp3").apply { writeText("AUDIO") }
        dao.upsert(
            media(
                "a.mp3",
                pinned = false,
                audio = file.absolutePath,
                lastAccess = 10,
                cachedAt = clock.now(),
            ),
        )
        val found = repo.localAudioFile("a.mp3")
        assertThat(found!!.readText()).isEqualTo("AUDIO")
        assertThat(dao.get("a.mp3")!!.lastAccessAt).isEqualTo(clock.now())
        assertThat(repo.localAudioFile("missing.mp3")).isNull()
    }

    @Test
    fun localAudioFileHonorsRequestedRenderedVersion() = runBlocking {
        val file = File(root, "ready.mp3").apply { writeText("AUDIO") }
        dao.upsert(
            media(
                "a.mp3",
                pinned = false,
                audio = file.absolutePath,
                version = "rendered",
            ),
        )
        assertThat(repo.localAudioFile("a.mp3", preferRendered = true)!!.readText()).isEqualTo("AUDIO")
        assertThat(repo.localAudioFile("a.mp3", preferRendered = false)).isNull()
        assertThat(repo.localMedia("a.mp3")!!.audioVersion).isEqualTo("rendered")
    }

    @Test
    fun keepIndefinitelyDefaultsToFalse() {
        assertThat(settings.keepIndefinitely).isFalse()
        assertThat(MemoryOfflinePreferences().keepIndefinitely).isFalse()
    }

    @Test
    fun ttlEvictsUnpinnedButLeavesPinnedDownloads() = runBlocking {
        val pinnedFile = File(root, "pin.mp3").apply { writeText("PIN") }
        val autoFile = File(root, "auto.mp3").apply { writeText("AUTO") }
        dao.upsert(
            media(
                "pin.mp3",
                pinned = true,
                audio = pinnedFile.absolutePath,
                cachedAt = clock.now() - OfflineCachePolicy.TTL_MS * 3,
                expiresAt = null,
            ),
        )
        dao.upsert(
            media(
                "auto.mp3",
                pinned = false,
                audio = autoFile.absolutePath,
                cachedAt = clock.now() - OfflineCachePolicy.TTL_MS - 5,
                expiresAt = clock.now() - 5,
            ),
        )
        repo.pruneExpired()
        assertThat(dao.get("pin.mp3")).isNotNull()
        assertThat(pinnedFile.exists()).isTrue()
        assertThat(dao.get("auto.mp3")).isNull()
        assertThat(autoFile.exists()).isFalse()
    }

    @Test
    fun keepIndefinitelySkipsTtlEvictionForUnpinned() = runBlocking {
        settings.keepIndefinitely = true
        val pinnedFile = File(root, "pin.mp3").apply { writeText("PIN") }
        val autoFile = File(root, "auto.mp3").apply { writeText("AUTO") }
        dao.upsert(
            media(
                "pin.mp3",
                pinned = true,
                audio = pinnedFile.absolutePath,
                cachedAt = clock.now() - OfflineCachePolicy.TTL_MS * 3,
                expiresAt = null,
            ),
        )
        dao.upsert(
            media(
                "auto.mp3",
                pinned = false,
                audio = autoFile.absolutePath,
                cachedAt = clock.now() - OfflineCachePolicy.TTL_MS - 5,
                expiresAt = clock.now() - 5,
            ),
        )
        repo.pruneExpired()
        assertThat(dao.get("pin.mp3")).isNotNull()
        assertThat(pinnedFile.exists()).isTrue()
        assertThat(dao.get("auto.mp3")).isNotNull()
        assertThat(autoFile.exists()).isTrue()
    }

    @Test
    fun pinningExistingAutoCacheRemovesExpiry() = runBlocking {
        val file = File(root, "cached.mp3").apply { writeText("CACHED") }
        dao.upsert(
            media(
                "x.mp3",
                pinned = false,
                audio = file.absolutePath,
                cachedAt = clock.now(),
                expiresAt = clock.now() + OfflineCachePolicy.TTL_MS,
            ),
        )
        repo.save("x.mp3", "Title", "Series", pin = true)
        val stored = dao.get("x.mp3")!!
        assertThat(stored.pinned).isTrue()
        assertThat(stored.expiresAt).isNull()
        assertThat(server.requestCount).isEqualTo(0)
    }

    @Test
    fun lruEvictsOldestUnpinnedWhenIncomingDownloadExceedsLimit() = runBlocking {
        settings.autoCacheLimitBytes = 500
        val oldFile = File(root, "old.mp3").apply { writeBytes(ByteArray(400)) }
        val keepFile = File(root, "keep.mp3").apply { writeBytes(ByteArray(50)) }
        dao.upsert(
            media("old.mp3", pinned = false, audio = oldFile.absolutePath, size = 400, lastAccess = 1),
        )
        dao.upsert(
            media("keep.mp3", pinned = true, audio = keepFile.absolutePath, size = 50, lastAccess = 2),
        )
        enqueuePlaybackAndAudio(ByteArray(200) { 7 })
        repo.save("new.mp3", "New", "Series", pin = false)
        assertThat(dao.get("old.mp3")).isNull()
        assertThat(oldFile.exists()).isFalse()
        assertThat(dao.get("keep.mp3")).isNotNull()
        assertThat(dao.get("new.mp3")!!.playable).isTrue()
        assertThat(dao.get("new.mp3")!!.pinned).isFalse()
        assertThat(dao.get("new.mp3")!!.audioVersion).isEqualTo("original")
    }

    @Test
    fun downloadUsesPlaybackFallbackAndStoresSrt() = runBlocking {
        server.enqueue(MockResponse().setBody(playbackJson(server)))
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setBody("MP3V1"))
        server.enqueue(MockResponse().setBody("1\n00:00:00,000 --> 00:00:01,000\nHello\n"))
        repo.save("1 Peter/a.mp3", "A", "1 Peter", pin = true)
        val stored = dao.get("1 Peter/a.mp3")!!
        assertThat(stored.pinned).isTrue()
        assertThat(stored.expiresAt).isNull()
        assertThat(File(stored.audioPath).readText()).isEqualTo("MP3V1")
        assertThat(File(stored.srtPath!!).readText()).contains("Hello")
        val paths = (0 until server.requestCount).map { server.takeRequest().path }
        assertThat(paths[0]).contains("/playback")
        assertThat(paths[1]).contains("/v2/")
        assertThat(paths[2]).contains("/v1/")
    }

    private fun enqueuePlaybackAndAudio(audio: ByteArray) {
        server.enqueue(MockResponse().setBody(playbackJson(server)))
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setBody(String(audio, Charsets.ISO_8859_1)))
        repeat(4) { server.enqueue(MockResponse().setResponseCode(404)) }
    }

    private fun media(
        path: String,
        pinned: Boolean,
        audio: String,
        cachedAt: Long = clock.now(),
        expiresAt: Long? = if (pinned) null else cachedAt + OfflineCachePolicy.TTL_MS,
        size: Long = File(audio).length(),
        lastAccess: Long = cachedAt,
        version: String = "original",
    ) = OfflineMediaEntity(
        mp3Path = path,
        title = path,
        seriesName = "Series",
        pinned = pinned,
        cachedAt = cachedAt,
        expiresAt = expiresAt,
        sizeBytes = size,
        audioPath = audio,
        srtPath = null,
        audioVersion = version,
        pending = false,
        downloadPercent = 100,
        lastAccessAt = lastAccess,
    )
}

private fun playbackJson(server: MockWebServer): String {
    val origin = server.url("/").toString().trimEnd('/')
    return """
        {
          "mode": "mp3",
          "mp3_path": "1 Peter/a.mp3",
          "path": "1 Peter/a.mp3",
          "v2_audio": true,
          "rendered_audio": true,
          "v2_audio_url": "$origin/file/v2/1%20Peter/a.mp3",
          "v1_audio_url": "$origin/file/v1/1%20Peter/a.mp3",
          "portal_audio_url": "$origin/collection/audio/1%20Peter/a.mp3",
          "audio_fallback": ["$origin/file/v1/1%20Peter/a.mp3", "$origin/collection/audio/1%20Peter/a.mp3"],
          "rendered_audio_fallback": ["$origin/file/v2/1%20Peter/a.mp3", "$origin/file/v1/1%20Peter/a.mp3", "$origin/collection/audio/1%20Peter/a.mp3"],
          "transcript_fallback": ["$origin/file/v2/transcripts/1%20Peter/a.srt", "$origin/collection/audio/1%20Peter/a.srt"],
          "srt_path": "1 Peter/a.srt"
        }
    """.trimIndent()
}

private class MutableClock(var value: Long) : EpochClock {
    override fun now(): Long = value
}

private class FakeOfflineMediaDao : OfflineMediaDao {
    private val items = LinkedHashMap<String, OfflineMediaEntity>()
    private val flow = MutableStateFlow<List<OfflineMediaEntity>>(emptyList())

    private fun key(mp3Path: String, language: String) = "$language|$mp3Path"

    private fun publish() {
        flow.value = items.values.toList()
    }

    override suspend fun get(mp3Path: String, language: String = "en"): OfflineMediaEntity? =
        items[key(mp3Path, language)]

    override suspend fun getAllForLecture(mp3Path: String): List<OfflineMediaEntity> =
        items.values.filter { it.mp3Path == mp3Path }

    override suspend fun getAll(): List<OfflineMediaEntity> = items.values.toList()

    override fun observeAll(): Flow<List<OfflineMediaEntity>> = flow

    override suspend fun getUnpinnedOldestFirst(): List<OfflineMediaEntity> =
        items.values.filter { !it.pinned }.sortedBy { it.lastAccessAt }

    override suspend fun totalBytes(): Long = items.values.sumOf { it.sizeBytes }

    override suspend fun readyCount(): Int = items.values.count { it.playable }

    override suspend fun upsert(item: OfflineMediaEntity) {
        items[key(item.mp3Path, item.language)] = item
        publish()
    }

    override suspend fun delete(mp3Path: String, language: String = "en") {
        items.remove(key(mp3Path, language))
        publish()
    }

    override suspend fun deleteUnpinned() {
        items.entries.removeIf { !it.value.pinned }
        publish()
    }

    override suspend fun deleteAll() {
        items.clear()
        publish()
    }
}
