package com.bahnseninstitute.android.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.bahnseninstitute.android.R
import com.bahnseninstitute.android.data.local.LessonEntity
import com.bahnseninstitute.android.data.offline.AutoCacheTracker
import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.EnhanceStatus
import com.bahnseninstitute.android.data.remote.MediaLang
import com.bahnseninstitute.android.data.remote.PlaybackFallback
import com.bahnseninstitute.android.data.remote.PlaybackMode
import com.bahnseninstitute.android.data.remote.PlaybackResolution
import com.bahnseninstitute.android.ui.language.AppLanguage
import com.bahnseninstitute.android.data.remote.SourceFallbackWalker
import com.bahnseninstitute.android.data.repo.OfflineRepository
import com.bahnseninstitute.android.data.repo.ProgressRepository
import com.bahnseninstitute.android.data.repo.TranscriptCachePolicy
import com.bahnseninstitute.android.data.repo.TranscriptRepository
import com.bahnseninstitute.android.data.srt.SrtCue
import com.bahnseninstitute.android.data.srt.TranscriptPositionMatcher
import com.bahnseninstitute.android.util.rethrowIfCancellation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

data class NowPlaying(
    val mp3Path: String = "",
    val title: String = "",
    val seriesName: String = "",
    val bibleText: String? = null,
    val sermonPage: String? = null,
    val lessonIndex: Int? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val speed: Float = 1f,
    val bufferedMs: Long = 0,
    val error: String? = null,
    val hasMedia: Boolean = false,
    val sleepUntilEpochMs: Long? = null,
    val enhanceEnabled: Boolean = false,
    val enhancePending: Boolean = false,
    val enhanceAvailable: Boolean = false,
    val enhanceLatencySec: Double = 0.06,
    val highlightAtMs: Long? = null,
    val usingStream: Boolean = false,
    val v2AudioAvailable: Boolean = false,
    val renderedAudioEnabled: Boolean = false,
    val transcriptFallback: List<String> = emptyList(),
    val mediaLang: String = MediaLang.EN,
    val spanishVoice: Boolean = false,
) {
    val captionPositionMs: Long
        get() = if (enhanceEnabled && usingStream) {
            (positionMs - (enhanceLatencySec * 1000).toLong()).coerceAtLeast(0)
        } else {
            positionMs
        }
}

class PlayerController(
    context: Context,
    private val api: BahnsenApi,
    private val progressRepository: ProgressRepository,
    private val offlineRepository: OfflineRepository,
    private val transcriptRepository: TranscriptRepository,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var ticker: Job? = null
    private val _nowPlaying = MutableStateFlow(NowPlaying())
    val nowPlaying: StateFlow<NowPlaying> = _nowPlaying
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy
    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage
    private val _enhance = MutableStateFlow<EnhanceStatus?>(null)
    val enhance: StateFlow<EnhanceStatus?> = _enhance

    private var lastMeta: LessonPlayRequest? = null
    private var lastResolution: PlaybackResolution? = null
    private val sourceWalker = SourceFallbackWalker()
    private var handlingFallback = false
    private val autoCacheTracker = AutoCacheTracker()

    init {
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener(
            {
                val c = runCatching { future.get() }.getOrNull() ?: return@addListener
                controller = c
                c.addListener(Listener())
                publish(c)
                startTicker()
            },
            ContextCompat.getMainExecutor(appContext),
        )
        scope.launch(Dispatchers.IO) {
            runCatching { api.enhanceStatus() }.onSuccess { _enhance.value = it }
        }
    }

    fun clearMessage() {
        _userMessage.value = null
    }

    fun playPause() {
        val c = controller
        if (c == null) {
            _userMessage.value = appContext.getString(R.string.player_still_starting)
            return
        }
        if (!_nowPlaying.value.hasMedia) {
            _userMessage.value = appContext.getString(R.string.pick_a_lecture)
            return
        }
        if (c.isPlaying) c.pause() else c.play()
    }

    fun seekBy(deltaMs: Long) {
        val current = _nowPlaying.value.positionMs
        seekTo((current + deltaMs).coerceAtLeast(0))
    }

    fun seekBack() = seekBy(-SKIP_MS)

    fun seekForward() = seekBy(SKIP_MS)

    fun seekTo(positionMs: Long) {
        val np = _nowPlaying.value
        if (np.enhanceEnabled && np.usingStream) {
            val req = lastMeta ?: return
            playInternal(req.copy(startAtMs = positionMs.coerceAtLeast(0), preserveEnhance = true))
            return
        }
        controller?.seekTo(positionMs.coerceAtLeast(0))
    }

    fun setSpeed(speed: Float) {
        val clamped = nearestSpeed(speed)
        controller?.playbackParameters = PlaybackParameters(clamped, 1.0f)
        appContext.getSharedPreferences("playback", Context.MODE_PRIVATE)
            .edit()
            .putFloat("speed", clamped)
            .apply()
        _nowPlaying.value = _nowPlaying.value.copy(speed = clamped)
    }

    fun setSleepTimer(durationMs: Long) {
        val c = controller ?: return
        val args = Bundle().apply { putLong(PlaybackService.EXTRA_SLEEP_MS, durationMs) }
        val cmd = if (durationMs <= 0) PlaybackService.CMD_CANCEL_SLEEP else PlaybackService.CMD_SLEEP_TIMER
        c.sendCustomCommand(SessionCommand(cmd, Bundle.EMPTY), args)
        val until = if (durationMs <= 0) null else System.currentTimeMillis() + durationMs
        _nowPlaying.value = _nowPlaying.value.copy(sleepUntilEpochMs = until)
        if (until != null) {
            scope.launch {
                delay(durationMs + 250)
                _nowPlaying.value = _nowPlaying.value.copy(sleepUntilEpochMs = null)
            }
        }
    }

    fun toggleEnhance() {
        if (AppLanguage.isSpanish()) return
        if (_nowPlaying.value.renderedAudioEnabled) return
        val next = !_nowPlaying.value.enhanceEnabled
        playbackPrefs().edit().putBoolean(PREF_ENHANCE, next).apply()
        val req = lastMeta
        if (req == null) {
            _userMessage.value = appContext.getString(R.string.play_first_enhance)
            return
        }
        playInternal(
            req.copy(
                startAtMs = _nowPlaying.value.positionMs,
                enhance = next,
                preserveEnhance = true,
            ),
        )
    }

    fun toggleRenderedAudio() {
        if (AppLanguage.isSpanish()) return
        if (!_nowPlaying.value.v2AudioAvailable) return
        val next = !_nowPlaying.value.renderedAudioEnabled
        playbackPrefs().edit().putBoolean(PREF_RENDERED, next).apply()
        val req = lastMeta
        val np = _nowPlaying.value
        if (req == null) {
            _nowPlaying.value = np.copy(
                renderedAudioEnabled = next,
                enhanceEnabled = if (next) false else np.enhanceEnabled,
                enhancePending = if (next) false else np.enhancePending,
            )
            _userMessage.value = appContext.getString(R.string.play_first_audio)
            return
        }
        val wasPlaying = controller?.isPlaying ?: np.isPlaying
        val positionMs = np.positionMs
        val durationMs = np.durationMs
        val sourceUrls = np.transcriptFallback
        val mp3Path = np.mp3Path
        scope.launch {
            val mappedStart = mapRenderedTogglePosition(
                mp3Path = mp3Path,
                sourceUrls = sourceUrls,
                preferRendered = next,
                positionMs = positionMs,
                durationMs = durationMs,
            )
            playInternal(
                req.copy(
                    startAtMs = mappedStart,
                    preferRendered = next,
                    enhance = if (next) false else np.enhanceEnabled,
                    preserveEnhance = true,
                    playWhenReady = wasPlaying,
                ),
            )
        }
    }

    fun shareLectureText() {
        val path = _nowPlaying.value.mp3Path
        if (path.isBlank()) {
            _userMessage.value = appContext.getString(R.string.no_file_download_text)
            return
        }
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { api.fetchLectureText(path) }
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, _nowPlaying.value.title)
                    putExtra(Intent.EXTRA_TEXT, text)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(
                    Intent.createChooser(send, appContext.getString(R.string.download_text_chooser))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (t: Throwable) {
                t.rethrowIfCancellation()
                val url = api.downloadTxtWebUrl(path)
                val view = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { appContext.startActivity(view) }
                    .onFailure { _userMessage.value = t.message ?: appContext.getString(R.string.unable_download_text) }
            }
        }
    }

    fun playLesson(lesson: LessonEntity, startAtMs: Long? = null, highlightAtMs: Long? = null) {
        playInternal(
            LessonPlayRequest(
                mp3Path = lesson.mp3Path,
                title = lesson.displayTitle(),
                seriesName = lesson.seriesName,
                bibleText = lesson.bibleText,
                sermonPage = lesson.sermonPage,
                lessonIndex = lesson.indexInSeries.takeIf { it > 0 },
                startAtMs = startAtMs,
                highlightAtMs = highlightAtMs,
            ),
        )
    }

    fun playLesson(
        mp3Path: String,
        title: String,
        seriesName: String,
        bibleText: String?,
        sermonPage: String? = null,
        lessonIndex: Int? = null,
        startAtMs: Long? = null,
        highlightAtMs: Long? = null,
    ) {
        playInternal(
            LessonPlayRequest(
                mp3Path = mp3Path,
                title = title,
                seriesName = seriesName,
                bibleText = bibleText,
                sermonPage = sermonPage,
                lessonIndex = lessonIndex,
                startAtMs = startAtMs,
                highlightAtMs = highlightAtMs,
            ),
        )
    }

    fun reapplyLanguage() {
        val req = lastMeta ?: return
        if (!_nowPlaying.value.hasMedia) return
        playInternal(
            req.copy(
                startAtMs = _nowPlaying.value.positionMs,
                playWhenReady = controller?.isPlaying ?: _nowPlaying.value.isPlaying,
                enhance = null,
                preferRendered = null,
            ),
        )
    }

    private fun playInternal(request: LessonPlayRequest) {
        scope.launch {
            _busy.value = true
            val savedRendered = playbackPrefs().getBoolean(PREF_RENDERED, true)
            val savedEnhance = playbackPrefs().getBoolean(PREF_ENHANCE, false)
            val preferRendered = request.preferRendered ?: savedRendered
            val knownHasRendered = lastResolution?.takeIf { it.mp3Path == request.mp3Path }?.hasRenderedAudio == true
                || (_nowPlaying.value.mp3Path == request.mp3Path && _nowPlaying.value.v2AudioAvailable)
            val requestedEnhance = request.enhance ?: savedEnhance
            var enhanceOn = requestedEnhance && !(preferRendered && knownHasRendered)
            if (request.preserveEnhance || requestedEnhance || enhanceOn) {
                _nowPlaying.value = _nowPlaying.value.copy(enhancePending = enhanceOn, enhanceEnabled = enhanceOn)
            }
            try {
                var latency = _enhance.value?.e3LatencySec ?: 0.06
                val startAt = request.startAtMs ?: withContext(Dispatchers.IO) {
                    val resume = progressRepository.get(request.mp3Path)
                    when {
                        resume == null -> 0L
                        resume.completed -> 0L
                        else -> resume.positionMs
                    }
                }
                val storedSpeed = playbackPrefs().getFloat("speed", 1f)
                val speed = nearestSpeed(storedSpeed)

                val mediaLang = AppLanguage.mediaCode()
                val spanish = MediaLang.isSpanish(mediaLang)
                val resolution = lastResolution?.takeIf {
                    it.mp3Path == request.mp3Path && it.mediaLang == mediaLang
                } ?: withContext(Dispatchers.IO) {
                    runCatching { api.resolvePlayback(request.mp3Path, mediaLang) }.getOrNull()
                }
                if (resolution != null) lastResolution = resolution
                val useRendered = !spanish && PlaybackSourcePolicy.useRendered(preferRendered, resolution)
                enhanceOn = !spanish && requestedEnhance && !useRendered

                val local = if (!enhanceOn) {
                    withContext(Dispatchers.IO) { offlineRepository.localMedia(request.mp3Path, mediaLang) }
                } else {
                    null
                }
                val playLocal = PlaybackSourcePolicy.shouldPlayLocal(
                    enhanceOn = enhanceOn,
                    resolution = resolution,
                    localVersion = local?.audioVersion,
                    useRendered = useRendered,
                )
                if (playLocal && local != null) {
                    val localFile = File(local.audioPath)
                    sourceWalker.reset(emptyList())
                    lastMeta = request.copy(
                        enhance = requestedEnhance,
                        startAtMs = startAt,
                        preferRendered = preferRendered,
                    )
                    val c = awaitController()
                    applyMediaItem(
                        request,
                        Uri.fromFile(localFile).toString(),
                        MimeTypes.AUDIO_MPEG,
                        startAt,
                        usingStream = false,
                        c,
                    )
                    c.playbackParameters = PlaybackParameters(speed, 1.0f)
                    c.prepare()
                    applyPlayWhenReady(c, request.playWhenReady)
                    val transcriptFallback = if (resolution != null && resolution.hasAudio) {
                        transcriptUrls(resolution, request.mp3Path, useRendered)
                    } else {
                        emptyList()
                    }
                    val localSpanishVoice = local.audioVersion == MediaLang.AUDIO_ES
                    _nowPlaying.value = _nowPlaying.value.copy(
                        mp3Path = request.mp3Path,
                        title = request.title,
                        seriesName = request.seriesName,
                        bibleText = request.bibleText,
                        sermonPage = request.sermonPage,
                        lessonIndex = request.lessonIndex,
                        hasMedia = true,
                        error = null,
                        speed = speed,
                        enhanceEnabled = false,
                        enhancePending = false,
                        enhanceAvailable = _enhance.value?.e3Available == true,
                        enhanceLatencySec = latency,
                        highlightAtMs = request.highlightAtMs,
                        usingStream = false,
                        positionMs = startAt,
                        v2AudioAvailable = PlaybackSourcePolicy.v2AudioAvailable(
                            resolution,
                            local.audioVersion,
                        ),
                        renderedAudioEnabled = !spanish && PlaybackSourcePolicy.renderedAudioEnabled(
                            resolution = resolution,
                            preferRendered = preferRendered,
                            localVersion = local.audioVersion,
                            playingLocal = true,
                        ),
                        transcriptFallback = transcriptFallback,
                        mediaLang = mediaLang,
                        spanishVoice = spanish && (localSpanishVoice || resolution?.spanishVoice == true),
                    )
                    return@launch
                }

                if (resolution == null) {
                    _userMessage.value = appContext.getString(R.string.unable_start_playback)
                    return@launch
                }
                if (enhanceOn) {
                    runCatching {
                        withContext(Dispatchers.IO) { api.enhanceLatency("e3", recalibrate = true) }
                    }.onSuccess { latency = it }
                }
                val transcriptFallback = transcriptUrls(resolution, request.mp3Path, useRendered)

                val (uri, mime, usingStream) = if (enhanceOn) {
                    sourceWalker.reset(emptyList())
                    Triple(
                        api.streamUrl(request.mp3Path, startAt / 1000.0, "e3").toString(),
                        MimeTypes.AUDIO_MPEG,
                        true,
                    )
                } else if (resolution.mode == PlaybackMode.STREAM &&
                    PlaybackFallback.audioChain(resolution, useRendered).isEmpty()
                ) {
                    sourceWalker.reset(emptyList())
                    Triple(
                        api.streamUrl(request.mp3Path, startAt / 1000.0, null).toString(),
                        MimeTypes.AUDIO_MPEG,
                        true,
                    )
                } else {
                    if (!resolution.hasAudio) {
                        _userMessage.value = appContext.getString(R.string.audio_not_available)
                        return@launch
                    }
                    val portalMedia = resolution.mediaPath?.let { api.audioUrl(it).toString() }
                    val urls = PlaybackFallback.audioChain(resolution, useRendered, portalMedia)
                    if (urls.isEmpty()) {
                        _userMessage.value = appContext.getString(R.string.audio_not_available)
                        return@launch
                    }
                    sourceWalker.reset(urls)
                    val first = sourceWalker.current()!!
                    Triple(first, mimeForUrl(first), false)
                }

                lastMeta = request.copy(
                    enhance = requestedEnhance,
                    startAtMs = startAt,
                    preferRendered = preferRendered,
                )
                val c = awaitController()
                applyMediaItem(request, uri, mime, startAt, usingStream, c)
                c.playbackParameters = PlaybackParameters(speed, 1.0f)
                c.prepare()
                applyPlayWhenReady(c, request.playWhenReady)
                _nowPlaying.value = _nowPlaying.value.copy(
                    mp3Path = request.mp3Path,
                    title = request.title,
                    seriesName = request.seriesName,
                    bibleText = request.bibleText,
                    sermonPage = request.sermonPage,
                    lessonIndex = request.lessonIndex,
                    hasMedia = true,
                    error = null,
                    speed = speed,
                    enhanceEnabled = enhanceOn,
                    enhancePending = enhanceOn,
                    enhanceAvailable = _enhance.value?.e3Available == true,
                    enhanceLatencySec = latency,
                    highlightAtMs = request.highlightAtMs,
                    usingStream = usingStream,
                    positionMs = startAt,
                    v2AudioAvailable = !spanish && resolution.hasRenderedAudio,
                    renderedAudioEnabled = useRendered,
                    transcriptFallback = transcriptFallback,
                    mediaLang = mediaLang,
                    spanishVoice = spanish && (
                        resolution.spanishVoice || PlaybackFallback.audioVersionOf(uri) == MediaLang.AUDIO_ES
                    ),
                )
            } catch (t: Throwable) {
                t.rethrowIfCancellation()
                _userMessage.value = t.message ?: appContext.getString(R.string.unable_start_playback)
            } finally {
                _busy.value = false
            }
        }
    }

    private suspend fun awaitController(): MediaController {
        var attempts = 0
        while (controller == null && attempts < 50) {
            delay(50)
            attempts++
        }
        return controller ?: error("Media session is not ready yet.")
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                controller?.let { publish(it) }
                val np = _nowPlaying.value
                if (autoCacheTracker.onTick(np.mp3Path, np.isPlaying, SystemClock.elapsedRealtime())) {
                    val path = np.mp3Path
                    val title = np.title
                    val series = np.seriesName
                    launch(Dispatchers.IO) {
                        runCatching { offlineRepository.autoCache(path, title, series) }
                    }
                }
                delay(250)
            }
        }
    }

    private fun publish(c: MediaController) {
        val item = c.currentMediaItem
        val meta = item?.mediaMetadata
        val playing = c.isPlaying
        _nowPlaying.value = _nowPlaying.value.copy(
            mp3Path = item?.mediaId.orEmpty().ifBlank { _nowPlaying.value.mp3Path },
            title = meta?.title?.toString() ?: _nowPlaying.value.title,
            seriesName = meta?.albumTitle?.toString() ?: _nowPlaying.value.seriesName,
            bibleText = meta?.subtitle?.toString() ?: _nowPlaying.value.bibleText,
            isPlaying = playing,
            positionMs = if (_nowPlaying.value.usingStream && _nowPlaying.value.enhanceEnabled) {
                val base = lastMeta?.startAtMs ?: 0L
                base + c.currentPosition.coerceAtLeast(0)
            } else {
                c.currentPosition.coerceAtLeast(0)
            },
            durationMs = if (c.duration > 0) c.duration else _nowPlaying.value.durationMs,
            speed = c.playbackParameters.speed,
            bufferedMs = c.bufferedPosition.coerceAtLeast(0),
            hasMedia = item != null,
            error = if (handlingFallback) null else c.playerError?.message,
            enhancePending = _nowPlaying.value.enhancePending && !playing && c.playbackState == Player.STATE_BUFFERING,
        )
        if (playing && _nowPlaying.value.enhancePending) {
            _nowPlaying.value = _nowPlaying.value.copy(enhancePending = false)
        }
    }

    private inner class Listener : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val c = controller ?: return
            publish(c)
        }

        override fun onPlayerError(error: PlaybackException) {
            val nextUrl = sourceWalker.advanceOnFailure()
            if (nextUrl == null) {
                _userMessage.value = error.message ?: appContext.getString(R.string.unable_play_lecture)
                return
            }
            val req = lastMeta ?: return
            val position = fallbackPositionMs()
            handlingFallback = true
            try {
                val c = controller ?: return
                applyMediaItem(req, nextUrl, mimeForUrl(nextUrl), position, usingStream = false, c)
                c.prepare()
                c.play()
                _nowPlaying.value = _nowPlaying.value.copy(
                    error = null,
                    usingStream = false,
                    positionMs = position,
                )
            } finally {
                handlingFallback = false
            }
        }
    }

    private fun applyMediaItem(
        request: LessonPlayRequest,
        uri: String,
        mime: String,
        positionMs: Long,
        usingStream: Boolean,
        c: MediaController,
    ) {
        val item = MediaItem.Builder()
            .setMediaId(request.mp3Path)
            .setUri(uri)
            .setMimeType(mime)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(request.title)
                    .setArtist("Greg L. Bahnsen")
                    .setAlbumTitle(request.seriesName)
                    .setSubtitle(request.bibleText)
                    .setDescription(request.bibleText)
                    .setWriter(request.seriesName)
                    .build(),
            )
            .build()
        val resumePosition = if (usingStream) 0L else positionMs.coerceAtLeast(0)
        c.setMediaItem(item, resumePosition)
    }

    private fun fallbackPositionMs(): Long {
        val live = controller?.currentPosition?.takeIf { it > 0 }
        if (live != null) return live
        val published = _nowPlaying.value.positionMs.takeIf { it > 0 }
        if (published != null) return published
        return lastMeta?.startAtMs?.coerceAtLeast(0) ?: 0L
    }

    private fun mimeForUrl(url: String): String =
        if (PlaybackFallback.isHls(url)) MimeTypes.APPLICATION_M3U8 else MimeTypes.AUDIO_MPEG

    private fun playbackPrefs() =
        appContext.getSharedPreferences("playback", Context.MODE_PRIVATE)

    private fun transcriptUrls(
        resolution: PlaybackResolution,
        mp3Path: String,
        preferRendered: Boolean,
    ): List<String> {
        val srtPath = resolution.srtPath
            ?: mp3Path.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".srt")
        return PlaybackFallback.transcriptChain(
            resolution,
            api.audioUrl(srtPath).toString(),
            preferRendered = preferRendered && resolution.hasRenderedAudio,
        )
    }

    private suspend fun mapRenderedTogglePosition(
        mp3Path: String,
        sourceUrls: List<String>,
        preferRendered: Boolean,
        positionMs: Long,
        durationMs: Long,
    ): Long {
        val resolution = lastResolution?.takeIf { it.mp3Path == mp3Path }
        val mapped = withTimeoutOrNull(CUE_MATCH_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                val sourceCues = loadCues(mp3Path, sourceUrls)
                val targetUrls = if (resolution != null) {
                    transcriptUrls(resolution, mp3Path, preferRendered)
                } else {
                    emptyList()
                }
                val targetCues = loadCues(mp3Path, targetUrls).let { loaded ->
                    // Room holds one SRT per lecture. If the target fetch failed, cuesFor
                    // may return the source transcript as stale — treat that as missing.
                    val sourcePreferred = TranscriptCachePolicy.preferredUrl(sourceUrls)
                    val targetPreferred = TranscriptCachePolicy.preferredUrl(targetUrls)
                    if (sourcePreferred != null &&
                        targetPreferred != null &&
                        sourcePreferred != targetPreferred &&
                        loaded == sourceCues
                    ) {
                        emptyList()
                    } else {
                        loaded
                    }
                }
                TranscriptPositionMatcher.mapPositionMs(
                    sourceCues = sourceCues,
                    sourcePositionMs = positionMs,
                    targetCues = targetCues,
                    sourceDurationMs = durationMs.takeIf { it > 0L },
                )
            }
        }
        return mapped ?: positionMs.coerceAtLeast(0L)
    }

    private suspend fun loadCues(mp3Path: String, urls: List<String>): List<SrtCue> {
        if (mp3Path.isBlank() || urls.isEmpty()) return emptyList()
        return runCatching { transcriptRepository.cuesFor(mp3Path, urls).getOrNull() }
            .getOrNull()
            .orEmpty()
    }

    private fun applyPlayWhenReady(c: MediaController, playWhenReady: Boolean) {
        if (playWhenReady) c.play() else c.pause()
    }

    private data class LessonPlayRequest(
        val mp3Path: String,
        val title: String,
        val seriesName: String,
        val bibleText: String?,
        val sermonPage: String? = null,
        val lessonIndex: Int? = null,
        val startAtMs: Long? = null,
        val highlightAtMs: Long? = null,
        val enhance: Boolean? = null,
        val preserveEnhance: Boolean = false,
        val preferRendered: Boolean? = null,
        val playWhenReady: Boolean = true,
    )

    companion object {
        const val SKIP_MS = 5_000L
        private const val PREF_RENDERED = "prefer_rendered"
        private const val PREF_ENHANCE = "prefer_enhance"
        private const val CUE_MATCH_TIMEOUT_MS = 2_000L
        val SPEED_PRESETS = listOf(0.75f, 0.8f, 1.0f, 1.25f, 1.5f)

        fun nearestSpeed(value: Float): Float =
            SPEED_PRESETS.minBy { kotlin.math.abs(it - value) }

        fun speedLabel(value: Float): String = "${(nearestSpeed(value) * 100).toInt()}%"
    }
}

private fun LessonEntity.displayTitle(): String = saTitle?.takeIf { it.isNotBlank() } ?: title
