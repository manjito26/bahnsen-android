package com.bahnseninstitute.android.data.offline

/**
 * Portal offline / Saved-filter transitions.
 *
 * - Device has no network (or the portal is unreachable) → force the Offline library,
 *   disable search, show the offline pill.
 * - User can still toggle the Offline / Saved filter while online.
 * - Coming back online restores browse unless the user left the filter on.
 */
data class OfflineModeState(
    val networkAvailable: Boolean = true,
    val filterEnabled: Boolean = false,
) {
    val deviceOffline: Boolean get() = !networkAvailable
    val showingOfflineLibrary: Boolean get() = deviceOffline || filterEnabled
    val searchEnabled: Boolean get() = !deviceOffline
    val listLabel: String get() = if (deviceOffline) "Offline" else "List"
}

object OfflineMode {
    fun reduce(
        current: OfflineModeState,
        networkAvailable: Boolean = current.networkAvailable,
        toggleFilter: Boolean? = null,
        setFilter: Boolean? = null,
    ): OfflineModeState {
        val filter = when {
            setFilter != null -> setFilter
            toggleFilter == true -> !current.filterEnabled
            else -> current.filterEnabled
        }
        return OfflineModeState(
            networkAvailable = networkAvailable,
            filterEnabled = if (!networkAvailable) true else filter,
        )
    }
}

class AutoCacheTracker(
    private val thresholdMs: Long = OfflineCachePolicy.LISTEN_THRESHOLD_MS,
) {
    private var path: String = ""
    private var accumulatedMs: Long = 0
    private var lastSampleAt: Long = 0
    private var triggered: Boolean = false

    fun reset(mp3Path: String) {
        if (path == mp3Path) return
        path = mp3Path
        accumulatedMs = 0
        lastSampleAt = 0
        triggered = false
    }

    /**
     * @return true once when accumulated listen time crosses the portal's 8-second threshold.
     */
    fun onTick(mp3Path: String, playing: Boolean, nowElapsedMs: Long): Boolean {
        if (mp3Path.isBlank()) {
            lastSampleAt = 0
            return false
        }
        reset(mp3Path)
        if (!playing) {
            lastSampleAt = 0
            return false
        }
        if (lastSampleAt > 0) {
            accumulatedMs += (nowElapsedMs - lastSampleAt).coerceAtLeast(0)
        }
        lastSampleAt = nowElapsedMs
        if (!triggered && accumulatedMs >= thresholdMs) {
            triggered = true
            return true
        }
        return false
    }

    fun accumulatedMs(): Long = accumulatedMs
    fun hasTriggered(): Boolean = triggered
}
