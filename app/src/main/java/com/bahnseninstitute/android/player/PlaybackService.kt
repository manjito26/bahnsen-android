package com.bahnseninstitute.android.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.bahnseninstitute.android.BahnsenApplication
import com.bahnseninstitute.android.MainActivity
import com.bahnseninstitute.android.data.repo.ProgressRepository
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: ExoPlayer? = null
    private var session: MediaSession? = null
    private var sleepRunnable: Runnable? = null
    private var lastSavedAt = 0L

    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this))
            .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(15_000)
            .setSeekForwardIncrementMs(30_000)
            .build()
        exo.addListener(ProgressListener())
        player = exo

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, exo)
            .setCallback(SessionCallback())
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        persistProgress(force = true)
        sleepRunnable?.let { sleepHandler.removeCallbacks(it) }
        session?.release()
        player?.release()
        session = null
        player = null
        super.onDestroy()
    }

    private fun progressRepo(): ProgressRepository =
        (application as BahnsenApplication).container.progressRepository

    private fun persistProgress(force: Boolean) {
        val exo = player ?: return
        val mediaId = exo.currentMediaItem?.mediaId ?: return
        if (mediaId.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && now - lastSavedAt < 5_000) return
        lastSavedAt = now
        val position = exo.currentPosition
        val duration = exo.duration.coerceAtLeast(0)
        val completed = ProgressRepository.isCompleted(position, duration) ||
            exo.playbackState == Player.STATE_ENDED
        scope.launch(Dispatchers.IO) {
            if (force) {
                progressRepo().save(mediaId, position, duration, completed)
            } else {
                progressRepo().saveFrequent(mediaId, position, duration)
            }
        }
    }

    private inner class ProgressListener : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            persistProgress(force = true)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) persistProgress(force = true)
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (player.isPlaying) persistProgress(force = false)
        }
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val available = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_SLEEP_TIMER, android.os.Bundle.EMPTY))
                .add(SessionCommand(CMD_CANCEL_SLEEP, android.os.Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(available)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: android.os.Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CMD_SLEEP_TIMER -> {
                    val delayMs = args.getLong(EXTRA_SLEEP_MS, 0L)
                    scheduleSleep(delayMs)
                }
                CMD_CANCEL_SLEEP -> scheduleSleep(0L)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            return Futures.immediateFuture(mediaItems)
        }
    }

    private val sleepHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private fun scheduleSleep(delayMs: Long) {
        val exo = player ?: return
        sleepRunnable?.let { sleepHandler.removeCallbacks(it) }
        sleepRunnable = null
        if (delayMs <= 0) return
        val runnable = Runnable { exo.pause() }
        sleepRunnable = runnable
        sleepHandler.postDelayed(runnable, delayMs)
    }

    companion object {
        const val CMD_SLEEP_TIMER = "sleep_timer"
        const val CMD_CANCEL_SLEEP = "cancel_sleep"
        const val EXTRA_SLEEP_MS = "sleep_ms"
    }
}
