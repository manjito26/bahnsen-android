package com.bahnseninstitute.android.data.offline

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test

class ConnectivityPolicyTest {
    @Test
    fun unknownOrPresentNetworkStartsOnline() {
        assertThat(ConnectivityPolicy.initialOnline(null)).isTrue()
        assertThat(ConnectivityPolicy.initialOnline(true)).isTrue()
    }

    @Test
    fun explicitNoInternetStartsOffline() {
        assertThat(ConnectivityPolicy.initialOnline(false)).isFalse()
    }

    @Test
    fun onLostStaysOnlineOnlyIfAnotherInternetNetworkRemains() {
        assertThat(ConnectivityPolicy.onlineAfterLost(true)).isTrue()
        assertThat(ConnectivityPolicy.onlineAfterLost(false)).isFalse()
        assertThat(ConnectivityPolicy.onlineAfterLost(null)).isFalse()
    }
}

class ConnectivityMonitorTest {
    @Test
    fun startsOnlineBeforePingFinishesWhenNetworkIsPresent() {
        runBlocking {
            val pingEntered = CompletableDeferred<Unit>()
            val releasePing = CompletableDeferred<Boolean>()
            val monitor = ConnectivityMonitor(
                scope = this,
                internetCapable = { true },
                ping = {
                    pingEntered.complete(Unit)
                    releasePing.await()
                },
                pingDispatcher = Dispatchers.Unconfined,
            )
            assertThat(monitor.online.value).isTrue()
            monitor.start()
            pingEntered.await()
            assertThat(monitor.online.value).isTrue()
            monitor.stop()
            releasePing.complete(true)
        }
    }

    @Test
    fun unknownSnapshotStartsOnlineNotOffline() {
        runBlocking {
            val monitor = ConnectivityMonitor(
                scope = this,
                internetCapable = { null },
                ping = { error("ping must not run before start") },
            )
            assertThat(monitor.online.value).isTrue()
        }
    }

    @Test
    fun pingFailureFlipsOfflineAfterStart() {
        runBlocking {
            val pingEntered = CompletableDeferred<Unit>()
            val monitor = ConnectivityMonitor(
                scope = this,
                internetCapable = { true },
                ping = {
                    pingEntered.complete(Unit)
                    false
                },
                pingDispatcher = Dispatchers.Unconfined,
            )
            monitor.start()
            pingEntered.await()
            assertThat(monitor.online.value).isFalse()
            monitor.stop()
        }
    }
}
