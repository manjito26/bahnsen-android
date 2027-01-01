package com.bahnseninstitute.android.data.offline

import com.google.common.truth.Truth.assertThat
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import org.junit.Test

class ConnectivityStateMachineTest {
    private class Clock(start: Long = 0L) {
        var now: Long = start
        fun advance(ms: Long) {
            now += ms
        }
    }

    private fun machine(clock: Clock = Clock()) =
        ConnectivityStateMachine(clock = { clock.now })

    @Test
    fun startsOnline() {
        val sm = machine()
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
        assertThat(sm.isOffline).isFalse()
    }

    @Test
    fun resumeResetsToOnline() {
        val clock = Clock()
        val sm = machine(clock)
        sm.onRequestFailure(UnknownHostException())
        sm.onRequestFailure(UnknownHostException())
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Offline)
        sm.onForeground()
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
        assertThat(sm.consecutiveFailures).isEqualTo(0)
    }

    @Test
    fun oneFailureDoesNotGoOffline() {
        val sm = machine()
        sm.onRequestFailure(UnknownHostException())
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Suspected)
        assertThat(sm.isOffline).isFalse()
    }

    @Test
    fun twoFailuresGoOffline() {
        val sm = machine()
        sm.onRequestFailure(ConnectException("failed to connect"))
        sm.onRequestFailure(UnknownHostException())
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Offline)
    }

    @Test
    fun successClearsOffline() {
        val sm = machine()
        sm.onRequestFailure(UnknownHostException())
        sm.onRequestFailure(UnknownHostException())
        sm.onRequestSuccess()
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
        assertThat(sm.consecutiveFailures).isEqualTo(0)
    }

    @Test
    fun cancellationExceptionIsIgnored() {
        val sm = machine()
        sm.onRequestFailure(CancellationException("job cancelled"))
        sm.onRequestFailure(CancellationException("job cancelled"))
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
        assertThat(sm.consecutiveFailures).isEqualTo(0)
    }

    @Test
    fun cancelledIoExceptionIsIgnored() {
        val sm = machine()
        sm.onRequestFailure(java.io.IOException("Canceled"))
        sm.onRequestFailure(java.io.IOException("Canceled"))
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
    }

    @Test
    fun timeoutDuringResumeGraceIsIgnored() {
        val clock = Clock(1_000)
        val sm = machine(clock)
        sm.onForeground()
        clock.advance(1_000)
        sm.onRequestFailure(SocketTimeoutException("timeout"), now = clock.now)
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
        clock.advance(5_000)
        sm.onRequestFailure(SocketTimeoutException("timeout"), now = clock.now)
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Suspected)
        sm.onRequestFailure(SocketTimeoutException("timeout"), now = clock.now)
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Offline)
    }

    @Test
    fun connectivityCallbackDoesNotFlipOfflineImmediately() {
        val clock = Clock()
        val sm = machine(clock)
        sm.onSystemNetworkPresent(false)
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
        clock.advance(4_999)
        sm.tick(clock.now)
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
        clock.advance(2)
        sm.tick(clock.now)
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Offline)
    }

    @Test
    fun networkReturningBeforeGraceKeepsOnline() {
        val clock = Clock()
        val sm = machine(clock)
        sm.onSystemNetworkPresent(false)
        clock.advance(3_000)
        sm.tick(clock.now)
        sm.onSystemNetworkPresent(true)
        clock.advance(10_000)
        sm.tick(clock.now)
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
    }

    @Test
    fun resumeWhileNoNetworkStaysOnlineUntilGraceAgain() {
        val clock = Clock()
        val sm = machine(clock)
        sm.onSystemNetworkPresent(false)
        clock.advance(6_000)
        sm.tick(clock.now)
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Offline)
        sm.onForeground()
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
        sm.onSystemNetworkPresent(false)
        clock.advance(4_999)
        sm.tick(clock.now)
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
        clock.advance(2)
        sm.tick(clock.now)
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Offline)
    }

    @Test
    fun coldStartAndProcessRestoreAreOnline() {
        val sm = machine()
        sm.onRequestFailure(UnknownHostException())
        sm.onRequestFailure(UnknownHostException())
        sm.onColdStart()
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
        sm.onRequestFailure(UnknownHostException())
        sm.onRequestFailure(UnknownHostException())
        sm.onProcessRestore()
        assertThat(sm.phase).isEqualTo(ConnectivityPhase.Online)
    }
}
