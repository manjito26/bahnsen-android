package com.bahnseninstitute.android.player

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.bahnseninstitute.android.data.local.LessonEntity
import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.PlaybackMode
import com.bahnseninstitute.android.data.repo.ProgressRepository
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

data class NowPlaying(
    val mp3Path: String = "",
    val title: String = "",
    val seriesName: String = "",
    val bibleText: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val speed: Float = 1f,
    val bufferedMs: Long = 0,
    val error: String? = null,
    val hasMedia: Boolean = false,
    val sleepUntilEpochMs: Long? = null,
)

class PlayerController(
    context: Context,
    private val api: BahnsenApi,
    private val progressRepository: ProgressRepository,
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
    }

    fun clearMessage() {
        _userMessage.value = null
    }

    fun playPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun seekBack() {
        controller?.seekBack()
    }

    fun seekForward() {
        controller?.seekForward()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0))
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 2.5f)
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

    fun playLesson(lesson: LessonEntity) {
        scope.launch { playLesson(lesson.mp3Path, lesson.displayTitle(), lesson.seriesName, lesson.bibleText) }
    }

    fun playLesson(mp3Path: String, title: String, seriesName: String, bibleText: String?) {
        scope.launch {
            _busy.value = true
            try {
                val resolution = withContext(Dispatchers.IO) { api.resolvePlayback(mp3Path) }
                if (!resolution.hasAudio) {
                    _userMessage.value = "Audio is not available for this lecture."
                    return@launch
                }
                val mime = when (resolution.mode) {
                    PlaybackMode.HLS -> MimeTypes.APPLICATION_M3U8
                    PlaybackMode.MP3 -> MimeTypes.AUDIO_MPEG
                    PlaybackMode.UNAVAILABLE -> return@launch
                }
                val uri = api.audioUrl(resolution.mediaPath!!).toString()
                val resume = withContext(Dispatchers.IO) { progressRepository.get(mp3Path) }
                val startAt = when {
                    resume == null -> 0L
                    resume.completed -> 0L
                    else -> resume.positionMs
                }
                val storedSpeed = appContext.getSharedPreferences("playback", Context.MODE_PRIVATE)
                    .getFloat("speed", 1f)
                val item = MediaItem.Builder()
                    .setMediaId(mp3Path)
                    .setUri(uri)
                    .setMimeType(mime)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(title)
                            .setArtist("Greg L. Bahnsen")
                            .setAlbumTitle(seriesName)
                            .setSubtitle(bibleText)
                            .setDescription(bibleText)
                            .setWriter(seriesName)
                            .build(),
                    )
                    .build()
                val c = awaitController()
                c.setMediaItem(item, startAt.coerceAtLeast(0))
                c.playbackParameters = PlaybackParameters(storedSpeed.coerceIn(0.75f, 2.5f), 1.0f)
                c.prepare()
                c.play()
                _nowPlaying.value = _nowPlaying.value.copy(
                    mp3Path = mp3Path,
                    title = title,
                    seriesName = seriesName,
                    bibleText = bibleText,
                    hasMedia = true,
                    error = null,
                    speed = storedSpeed,
                )
            } catch (t: Throwable) {
                _userMessage.value = t.message ?: "Unable to start playback."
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
                delay(500)
            }
        }
    }

    private fun publish(c: MediaController) {
        val item = c.currentMediaItem
        val meta = item?.mediaMetadata
        _nowPlaying.value = _nowPlaying.value.copy(
            mp3Path = item?.mediaId.orEmpty().ifBlank { _nowPlaying.value.mp3Path },
            title = meta?.title?.toString() ?: _nowPlaying.value.title,
            seriesName = meta?.albumTitle?.toString() ?: _nowPlaying.value.seriesName,
            bibleText = meta?.subtitle?.toString() ?: _nowPlaying.value.bibleText,
            isPlaying = c.isPlaying,
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = if (c.duration > 0) c.duration else _nowPlaying.value.durationMs,
            speed = c.playbackParameters.speed,
            bufferedMs = c.bufferedPosition.coerceAtLeast(0),
            hasMedia = item != null,
            error = c.playerError?.message,
        )
    }

    private inner class Listener : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val c = controller ?: return
            publish(c)
        }
    }
}

private fun LessonEntity.displayTitle(): String = saTitle?.takeIf { it.isNotBlank() } ?: title
