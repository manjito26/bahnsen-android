package com.bahnseninstitute.android.player

import com.bahnseninstitute.android.data.remote.PlaybackFallback
import com.bahnseninstitute.android.data.remote.PlaybackResolution

/**
 * Decides whether a locally auto-cached MP3 may be used for the requested
 * Original/Rendered mode, and which transcript URLs go with it.
 */
object PlaybackSourcePolicy {
    fun shouldPlayLocal(
        enhanceOn: Boolean,
        resolution: PlaybackResolution?,
        localVersion: String?,
        useRendered: Boolean,
    ): Boolean {
        if (enhanceOn || localVersion == null) return false
        if (resolution == null || !resolution.hasAudio) return true
        return PlaybackFallback.matchesRequestedVersion(localVersion, useRendered)
    }

    fun useRendered(preferRendered: Boolean, resolution: PlaybackResolution?): Boolean =
        preferRendered && resolution?.hasRenderedAudio == true

    fun v2AudioAvailable(resolution: PlaybackResolution?, localVersion: String?): Boolean =
        resolution?.hasRenderedAudio == true ||
            (localVersion != null && PlaybackFallback.isRenderedVersion(localVersion))

    fun renderedAudioEnabled(
        resolution: PlaybackResolution?,
        preferRendered: Boolean,
        localVersion: String?,
        playingLocal: Boolean,
    ): Boolean {
        if (resolution != null && resolution.hasAudio) {
            return preferRendered && resolution.hasRenderedAudio
        }
        if (playingLocal && localVersion != null) {
            return PlaybackFallback.isRenderedVersion(localVersion)
        }
        return false
    }
}
