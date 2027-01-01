package com.bahnseninstitute.android.data.offline

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Test

class ConnectivityMonitorStartTest {
    @Test
    fun startsOnlineEvenWhenSystemReportsNoNetwork() {
        runBlocking {
            val tracker = ConnectivityTracker()
            val monitor = ConnectivityMonitor(
                scope = this,
                tracker = tracker,
                internetCapable = { false },
            )
            assertThat(tracker.phase.value).isEqualTo(ConnectivityPhase.Online)
            monitor.start()
            assertThat(tracker.phase.value).isEqualTo(ConnectivityPhase.Online)
            monitor.stop()
        }
    }

    @Test
    fun unknownSnapshotStaysOnline() {
        runBlocking {
            val tracker = ConnectivityTracker()
            val monitor = ConnectivityMonitor(
                scope = this,
                tracker = tracker,
                internetCapable = { null },
            )
            monitor.start()
            assertThat(tracker.phase.value).isEqualTo(ConnectivityPhase.Online)
            monitor.stop()
        }
    }

    @Test
    fun lostCallbackDoesNotGoOfflineBeforeGrace() {
        runBlocking {
            val lost = CompletableDeferred<ConnectivityMonitor.Callbacks>()
            val tracker = ConnectivityTracker()
            val monitor = ConnectivityMonitor(
                scope = this,
                tracker = tracker,
                internetCapable = { false },
                bind = { callbacks ->
                    lost.complete(callbacks)
                    ({})
                },
            )
            monitor.start()
            lost.await().onLost()
            assertThat(tracker.phase.value).isEqualTo(ConnectivityPhase.Online)
            monitor.stop()
        }
    }
}
