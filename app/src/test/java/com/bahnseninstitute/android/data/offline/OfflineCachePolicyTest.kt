package com.bahnseninstitute.android.data.offline

import com.bahnseninstitute.android.data.local.OfflineMediaEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OfflineCachePolicyTest {
    private val now = 1_700_000_000_000L

    @Test
    fun pinnedNeverGetsExpiry() {
        assertThat(OfflineCachePolicy.expiresAt(pinned = true, cachedAt = now)).isNull()
        val pinned = entry("a", pinned = true, cachedAt = now - OfflineCachePolicy.TTL_MS * 3)
        assertThat(OfflineCachePolicy.isExpired(pinned, now)).isFalse()
        assertThat(OfflineCachePolicy.expiredUnpinned(listOf(pinned), now)).isEmpty()
    }

    @Test
    fun autoCacheExpiresAfterSevenDays() {
        val fresh = entry("fresh", pinned = false, cachedAt = now - 1_000)
        val stale = entry(
            "stale",
            pinned = false,
            cachedAt = now - OfflineCachePolicy.TTL_MS - 1,
            expiresAt = now - 1,
        )
        assertThat(OfflineCachePolicy.isExpired(fresh, now)).isFalse()
        assertThat(OfflineCachePolicy.isExpired(stale, now)).isTrue()
        assertThat(OfflineCachePolicy.isExpired(stale, now, keepIndefinitely = false)).isTrue()
        assertThat(OfflineCachePolicy.expiredUnpinned(listOf(fresh, stale), now).map { it.mp3Path })
            .containsExactly("stale")
    }

    @Test
    fun keepIndefinitelySkipsTtlForUnpinned() {
        val stale = entry(
            "stale",
            pinned = false,
            cachedAt = now - OfflineCachePolicy.TTL_MS - 1,
            expiresAt = now - 1,
        )
        assertThat(OfflineCachePolicy.isExpired(stale, now, keepIndefinitely = true)).isFalse()
        assertThat(OfflineCachePolicy.expiredUnpinned(listOf(stale), now, keepIndefinitely = true))
            .isEmpty()
        assertThat(
            OfflineCachePolicy.readyEntries(listOf(stale), now, keepIndefinitely = true)
                .map { it.mp3Path },
        ).containsExactly("stale")
    }

    @Test
    fun lruEvictsOldestUnpinnedUntilUnderLimit() {
        val pinned = entry("pin", pinned = true, size = 400, lastAccess = 1)
        val old = entry("old", pinned = false, size = 300, lastAccess = 10)
        val mid = entry("mid", pinned = false, size = 200, lastAccess = 20)
        val young = entry("young", pinned = false, size = 100, lastAccess = 30)
        val victims = OfflineCachePolicy.lruVictims(
            listOf(pinned, old, mid, young),
            limitBytes = 500,
            incomingBytes = 50,
        )
        // used 1000 + 50, need to drop until <= 500. Pinned stays. Drop old (300) -> 750, mid (200) -> 550, young (100) -> 450.
        assertThat(victims.map { it.mp3Path }).containsExactly("old", "mid", "young").inOrder()
    }

    @Test
    fun lruNeverPicksPinnedEvenIfOverLimit() {
        val pinned = entry("pin", pinned = true, size = 800, lastAccess = 1)
        val unpinned = entry("auto", pinned = false, size = 50, lastAccess = 2)
        val victims = OfflineCachePolicy.lruVictims(listOf(pinned, unpinned), limitBytes = 100)
        assertThat(victims.map { it.mp3Path }).containsExactly("auto")
        assertThat(victims.none { it.pinned }).isTrue()
    }

    @Test
    fun keepIndefinitelyDoesNotBypassLruLimit() {
        val old = entry("old", pinned = false, size = 300, lastAccess = 10)
        val young = entry("young", pinned = false, size = 300, lastAccess = 30)
        val victims = OfflineCachePolicy.lruVictims(
            listOf(old, young),
            limitBytes = 400,
        )
        assertThat(victims.map { it.mp3Path }).containsExactly("old")
        assertThat(OfflineCachePolicy.isExpired(old, now, keepIndefinitely = true)).isFalse()
    }

    @Test
    fun unlimitedSkipsLru() {
        val entries = listOf(entry("a", size = 9_000), entry("b", size = 9_000))
        assertThat(OfflineCachePolicy.lruVictims(entries, limitBytes = null)).isEmpty()
    }

    @Test
    fun localFirstRequiresReadyFileOnDisk() {
        val ready = entry("x", pending = false, percent = 100)
        assertThat(OfflineCachePolicy.isLocallyPlayable(ready, audioExists = true, audioSizeBytes = 12)).isTrue()
        assertThat(OfflineCachePolicy.isLocallyPlayable(ready, audioExists = false, audioSizeBytes = 0)).isFalse()
        assertThat(OfflineCachePolicy.isLocallyPlayable(null, audioExists = true, audioSizeBytes = 12)).isFalse()
        val pending = entry("y", pending = true, percent = 40)
        assertThat(OfflineCachePolicy.isLocallyPlayable(pending, audioExists = true, audioSizeBytes = 4)).isFalse()
    }

    @Test
    fun readyEntriesSkipExpiredAndPending() {
        val ready = entry("ok", cachedAt = now, lastAccess = 50)
        val pending = entry("pend", pending = true, percent = 10, lastAccess = 90)
        val stale = entry("old", expiresAt = now - 1, lastAccess = 80)
        val list = OfflineCachePolicy.readyEntries(listOf(pending, stale, ready), now)
        assertThat(list.map { it.mp3Path }).containsExactly("ok")
    }

    private fun entry(
        id: String,
        pinned: Boolean = false,
        cachedAt: Long = now,
        expiresAt: Long? = if (pinned) null else cachedAt + OfflineCachePolicy.TTL_MS,
        size: Long = 10,
        lastAccess: Long = cachedAt,
        pending: Boolean = false,
        percent: Int = if (pending) 0 else 100,
    ) = OfflineMediaEntity(
        mp3Path = id,
        title = id,
        seriesName = "Series",
        pinned = pinned,
        cachedAt = cachedAt,
        expiresAt = expiresAt,
        sizeBytes = size,
        audioPath = "/tmp/$id.mp3",
        srtPath = null,
        audioVersion = "v1",
        pending = pending,
        downloadPercent = percent,
        lastAccessAt = lastAccess,
    )
}

class OfflineModeTest {
    @Test
    fun networkDropForcesOfflineLibraryAndDisablesSearch() {
        val online = OfflineModeState(networkAvailable = true, filterEnabled = false)
        val offline = OfflineMode.reduce(online, networkAvailable = false)
        assertThat(offline.deviceOffline).isTrue()
        assertThat(offline.showingOfflineLibrary).isTrue()
        assertThat(offline.searchEnabled).isFalse()
        assertThat(offline.listLabel).isEqualTo("Offline")
        assertThat(offline.filterEnabled).isTrue()
    }

    @Test
    fun userCanToggleSavedFilterWhileOnline() {
        val start = OfflineModeState(networkAvailable = true, filterEnabled = false)
        val filtered = OfflineMode.reduce(start, toggleFilter = true)
        assertThat(filtered.showingOfflineLibrary).isTrue()
        assertThat(filtered.searchEnabled).isTrue()
        assertThat(filtered.deviceOffline).isFalse()
        val back = OfflineMode.reduce(filtered, toggleFilter = true)
        assertThat(back.showingOfflineLibrary).isFalse()
    }

    @Test
    fun comingBackOnlineKeepsExplicitFilter() {
        val filtered = OfflineModeState(networkAvailable = true, filterEnabled = true)
        val dropped = OfflineMode.reduce(filtered, networkAvailable = false)
        val restored = OfflineMode.reduce(dropped, networkAvailable = true, setFilter = true)
        assertThat(restored.deviceOffline).isFalse()
        assertThat(restored.showingOfflineLibrary).isTrue()
        assertThat(restored.searchEnabled).isTrue()
    }

    @Test
    fun comingBackOnlineWithoutFilterReturnsToBrowse() {
        val offline = OfflineMode.reduce(
            OfflineModeState(networkAvailable = true, filterEnabled = false),
            networkAvailable = false,
        )
        val online = OfflineMode.reduce(offline, networkAvailable = true, setFilter = false)
        assertThat(online.showingOfflineLibrary).isFalse()
        assertThat(online.searchEnabled).isTrue()
        assertThat(online.listLabel).isEqualTo("List")
    }
}

class AutoCacheTrackerTest {
    @Test
    fun firesOnceAfterEightSecondsOfPlayback() {
        val tracker = AutoCacheTracker()
        assertThat(tracker.onTick("a.mp3", playing = true, nowElapsedMs = 1_000)).isFalse()
        assertThat(tracker.onTick("a.mp3", playing = true, nowElapsedMs = 5_000)).isFalse()
        assertThat(tracker.onTick("a.mp3", playing = true, nowElapsedMs = 9_200)).isTrue()
        assertThat(tracker.onTick("a.mp3", playing = true, nowElapsedMs = 20_000)).isFalse()
        assertThat(tracker.hasTriggered()).isTrue()
        assertThat(tracker.accumulatedMs()).isAtLeast(8_000)
    }

    @Test
    fun pausedTimeDoesNotCountAndPathChangeResets() {
        val tracker = AutoCacheTracker()
        tracker.onTick("a.mp3", playing = true, nowElapsedMs = 1_000)
        tracker.onTick("a.mp3", playing = true, nowElapsedMs = 4_000)
        assertThat(tracker.onTick("a.mp3", playing = false, nowElapsedMs = 40_000)).isFalse()
        tracker.onTick("a.mp3", playing = true, nowElapsedMs = 41_000)
        assertThat(tracker.onTick("a.mp3", playing = true, nowElapsedMs = 44_000)).isFalse()
        assertThat(tracker.onTick("b.mp3", playing = true, nowElapsedMs = 50_000)).isFalse()
        assertThat(tracker.hasTriggered()).isFalse()
        assertThat(tracker.accumulatedMs()).isEqualTo(0)
    }
}
