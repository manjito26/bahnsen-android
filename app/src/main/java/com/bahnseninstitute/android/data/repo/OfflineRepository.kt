package com.bahnseninstitute.android.data.repo

import android.content.Context
import com.bahnseninstitute.android.R
import com.bahnseninstitute.android.data.local.AppDatabase
import com.bahnseninstitute.android.data.local.OfflineMediaDao
import com.bahnseninstitute.android.data.local.OfflineMediaEntity
import com.bahnseninstitute.android.data.local.TranscriptCacheEntity
import com.bahnseninstitute.android.data.offline.OfflineCachePolicy
import com.bahnseninstitute.android.data.offline.OfflinePreferences
import com.bahnseninstitute.android.data.offline.OfflineSettings
import com.bahnseninstitute.android.data.offline.formatLectureCount
import com.bahnseninstitute.android.data.offline.formatStorage
import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.MediaLang
import com.bahnseninstitute.android.data.remote.PlaybackFallback
import com.bahnseninstitute.android.ui.language.AppLanguage as AppLanguageSetting
import com.bahnseninstitute.android.util.runCatchingNonCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

fun interface EpochClock {
    fun now(): Long
}

class OfflineRepository(
    private val dao: OfflineMediaDao,
    private val api: BahnsenApi,
    private val settings: OfflinePreferences,
    private val mediaRoot: File,
    private val clock: EpochClock = EpochClock { System.currentTimeMillis() },
    private val transcriptCache: (suspend (mp3Path: String, srt: String, sourceUrl: String, language: String, isFallback: Boolean) -> Unit)? = null,
    private val preferRendered: () -> Boolean = { true },
    private val mediaLanguage: () -> String = { MediaLang.EN },
    private val appContext: Context? = null,
) {
    private val mutex = Mutex()
    private val inFlight = mutableSetOf<String>()
    private val _progress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val progress: StateFlow<Map<String, Int>> = _progress
    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status

    fun observeAll(): Flow<List<OfflineMediaEntity>> = dao.observeAll()

    suspend fun get(mp3Path: String, language: String = mediaLanguage()): OfflineMediaEntity? =
        dao.get(mp3Path, MediaLang.normalize(language))

    suspend fun localMedia(mp3Path: String, language: String = mediaLanguage()): OfflineMediaEntity? =
        withContext(Dispatchers.IO) {
            pruneExpired()
            val entry = dao.get(mp3Path, MediaLang.normalize(language)) ?: return@withContext null
            val file = File(entry.audioPath)
            if (!OfflineCachePolicy.isLocallyPlayable(entry, file.exists(), file.length())) {
                return@withContext null
            }
            touch(entry)
            entry
        }

    suspend fun localAudioFile(mp3Path: String, preferRendered: Boolean? = null, language: String = mediaLanguage()): File? =
        withContext(Dispatchers.IO) {
            val entry = localMedia(mp3Path, language) ?: return@withContext null
            if (preferRendered != null &&
                !MediaLang.isSpanish(language) &&
                !PlaybackFallback.matchesRequestedVersion(entry.audioVersion, preferRendered)
            ) {
                return@withContext null
            }
            File(entry.audioPath)
        }

    suspend fun localSrtText(mp3Path: String, language: String = mediaLanguage()): String? =
        withContext(Dispatchers.IO) {
            val entry = dao.get(mp3Path, MediaLang.normalize(language)) ?: return@withContext null
            val path = entry.srtPath ?: return@withContext null
            val file = File(path)
            if (!file.exists() || file.length() <= 0L) return@withContext null
            file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() }
        }

    suspend fun usageLabel(): String = withContext(Dispatchers.IO) {
        val ready = dao.getAll().count { it.playable }
        val bytes = dao.totalBytes()
        "${formatLectureCount(ready)} · ${formatStorage(bytes)}"
    }

    suspend fun autoCache(mp3Path: String, title: String, seriesName: String) {
        if (!settings.autoCacheEnabled) return
        if (mp3Path.isBlank()) return
        save(mp3Path, title, seriesName, pin = false)
    }

    suspend fun save(
        mp3Path: String,
        title: String,
        seriesName: String,
        pin: Boolean,
        onProgress: ((Int) -> Unit)? = null,
    ) = withContext(Dispatchers.IO) {
        val language = MediaLang.normalize(mediaLanguage())
        val flightKey = "$language|$mp3Path"
        mutex.withLock {
            if (flightKey in inFlight) return@withContext
            val existing = dao.get(mp3Path, language)
            val audio = existing?.let { File(it.audioPath) }
            if (existing != null &&
                OfflineCachePolicy.isLocallyPlayable(existing, audio?.exists() == true, audio?.length() ?: 0L)
            ) {
                if (pin && !existing.pinned) {
                    dao.upsert(
                        existing.copy(
                            pinned = true,
                            expiresAt = null,
                            lastAccessAt = clock.now(),
                        ),
                    )
                }
                return@withContext
            }
            inFlight += flightKey
        }
        try {
            downloadInternal(mp3Path, title, seriesName, pin, onProgress, language)
        } finally {
            mutex.withLock { inFlight -= flightKey }
            setProgress(mp3Path, null)
            if (_status.value.startsWith("Saving") || _status.value.startsWith("Guardando")) _status.value = ""
        }
    }

    suspend fun remove(mp3Path: String) = withContext(Dispatchers.IO) {
        deleteEntry(dao.get(mp3Path, MediaLang.normalize(mediaLanguage())))
    }

    suspend fun togglePinOrDownload(
        mp3Path: String,
        title: String,
        seriesName: String,
    ) {
        val existing = get(mp3Path)
        val audio = existing?.let { File(it.audioPath) }
        if (existing != null &&
            OfflineCachePolicy.isLocallyPlayable(existing, audio?.exists() == true, audio?.length() ?: 0L)
        ) {
            remove(mp3Path)
        } else {
            save(mp3Path, title, seriesName, pin = true)
        }
    }

    suspend fun clearAutoCache() = withContext(Dispatchers.IO) {
        dao.getUnpinnedOldestFirst().forEach { deleteEntry(it) }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.getAll().forEach { deleteEntry(it) }
    }

    suspend fun pruneExpired() = withContext(Dispatchers.IO) {
        val now = clock.now()
        OfflineCachePolicy.expiredUnpinned(
            dao.getAll(),
            now,
            keepIndefinitely = settings.keepIndefinitely,
        ).forEach { deleteEntry(it) }
    }

    private suspend fun downloadInternal(
        mp3Path: String,
        title: String,
        seriesName: String,
        pin: Boolean,
        onProgress: ((Int) -> Unit)?,
        language: String,
    ) {
        val now = clock.now()
        val dir = lectureDir(mp3Path, language)
        dir.mkdirs()
        val audioDest = File(dir, "audio.mp3")
        val srtDest = File(dir, "transcript.srt")
        dao.upsert(
            OfflineMediaEntity(
                mp3Path = mp3Path,
                title = title.ifBlank { mp3Path },
                seriesName = seriesName,
                pinned = pin,
                cachedAt = now,
                expiresAt = OfflineCachePolicy.expiresAt(pin, now),
                sizeBytes = 0,
                audioPath = audioDest.absolutePath,
                srtPath = null,
                audioVersion = "",
                pending = true,
                downloadPercent = 0,
                lastAccessAt = now,
                language = language,
            ),
        )
        setProgress(mp3Path, 0)
        _status.value = savingStatus(0)
        try {
            val resolution = api.resolvePlayback(mp3Path, language)
            val portalMedia = resolution.mediaPath?.let { api.audioUrl(it).toString() }
                ?: api.audioUrl(mp3Path).toString()
            val spanish = MediaLang.isSpanish(language)
            val audioUrls = PlaybackFallback.mp3DownloadChain(
                resolution,
                preferRendered = !spanish && preferRendered() && resolution.hasRenderedAudio,
                portalMediaUrl = portalMedia,
            )
            if (audioUrls.isEmpty()) {
                error(appContext?.getString(R.string.audio_not_available) ?: "Audio is not available for this lecture.")
            }
            val downloaded = api.downloadFirstSuccessful(audioUrls, audioDest) { got, total ->
                val pct = if (total != null && total > 0) {
                    ((got * 100) / total).toInt().coerceIn(0, 99)
                } else {
                    0
                }
                setProgress(mp3Path, pct)
                onProgress?.invoke(pct)
                _status.value = savingStatus(pct)
            }
            evictForIncoming(downloaded.bytes, keepPath = mp3Path)
            var srtPath: String? = null
            val srtRel = resolution.srtPath
                ?: mp3Path.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".srt")
            val useRendered = !spanish && preferRendered() && resolution.hasRenderedAudio
            val srtUrls = PlaybackFallback.transcriptChain(
                resolution,
                api.audioUrl(srtRel).toString(),
                preferRendered = useRendered,
            )
            runCatchingNonCancellation {
                val fetched = api.fetchTranscriptWithSource(mp3Path, srtUrls)
                if (fetched.srtText.isNotBlank()) {
                    srtDest.writeText(fetched.srtText, Charsets.UTF_8)
                    srtPath = srtDest.absolutePath
                    transcriptCache?.invoke(mp3Path, fetched.srtText, fetched.actualUrl, language, fetched.isFallback)
                }
            }
            val doneAt = clock.now()
            dao.upsert(
                OfflineMediaEntity(
                    mp3Path = mp3Path,
                    title = title.ifBlank { mp3Path },
                    seriesName = seriesName,
                    pinned = pin,
                    cachedAt = doneAt,
                    expiresAt = OfflineCachePolicy.expiresAt(pin, doneAt),
                    sizeBytes = audioDest.length() + (srtDest.takeIf { it.exists() }?.length() ?: 0L),
                    audioPath = audioDest.absolutePath,
                    srtPath = srtPath,
                    audioVersion = downloaded.version,
                    pending = false,
                    downloadPercent = 100,
                    lastAccessAt = doneAt,
                    language = language,
                ),
            )
            setProgress(mp3Path, 100)
            _status.value = ""
        } catch (t: Throwable) {
            audioDest.delete()
            File(audioDest.parentFile, audioDest.name + ".part").delete()
            srtDest.delete()
            dao.delete(mp3Path)
            dir.delete()
            throw t
        }
    }

    private suspend fun evictForIncoming(incomingBytes: Long, keepPath: String) {
        pruneExpired()
        val limit = settings.autoCacheLimitBytes
        val entries = dao.getAll().filter { it.mp3Path != keepPath }
        OfflineCachePolicy.lruVictims(entries, limit, incomingBytes).forEach { deleteEntry(it) }
    }

    private suspend fun touch(entry: OfflineMediaEntity) {
        dao.upsert(entry.copy(lastAccessAt = clock.now()))
    }

    private suspend fun deleteEntry(entry: OfflineMediaEntity?) {
        if (entry == null) return
        runCatching { File(entry.audioPath).delete() }
        runCatching { File(entry.audioPath + ".part").delete() }
        entry.srtPath?.let { runCatching { File(it).delete() } }
        File(entry.audioPath).parentFile?.delete()
        dao.delete(entry.mp3Path, entry.language)
    }

    private fun lectureDir(mp3Path: String, language: String = MediaLang.EN): File {
        val digest = MessageDigest.getInstance("SHA-1")
            .digest(mp3Path.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(File(mediaRoot, digest), MediaLang.normalize(language))
    }

    private fun savingStatus(percent: Int): String =
        appContext?.getString(R.string.saving_offline_percent, percent) ?: "Saving offline… $percent%"

    private fun setProgress(mp3Path: String, percent: Int?) {
        val next = _progress.value.toMutableMap()
        if (percent == null) next.remove(mp3Path) else next[mp3Path] = percent
        _progress.value = next
    }

    companion object {
        const val MEDIA_DIR = "offline_media"

        fun create(
            context: Context,
            db: AppDatabase,
            api: BahnsenApi,
            settings: OfflineSettings,
        ): OfflineRepository {
            val root = File(context.applicationContext.filesDir, MEDIA_DIR)
            root.mkdirs()
            return OfflineRepository(
                dao = db.offlineMediaDao(),
                api = api,
                settings = settings,
                mediaRoot = root,
                transcriptCache = { path, srt, sourceUrl, language, isFallback ->
                    db.transcriptDao().upsert(
                        TranscriptCacheEntity(
                            mp3Path = path,
                            srtText = srt,
                            fetchedAt = System.currentTimeMillis(),
                            sourceUrl = sourceUrl,
                            language = language,
                            isFallback = isFallback,
                        ),
                    )
                },
                preferRendered = {
                    context.applicationContext
                        .getSharedPreferences("playback", Context.MODE_PRIVATE)
                        .getBoolean("prefer_rendered", true)
                },
                mediaLanguage = { AppLanguageSetting.mediaCode() },
                appContext = context.applicationContext,
            )
        }
    }
}
