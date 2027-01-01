package com.bahnseninstitute.android.data.offline

import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException

enum class ConnectivityPhase {
    Online,
    Suspected,
    Offline,
}

/**
 * Optimistic connectivity: start and resume online, and only show offline after
 * repeated real network failures or a sustained "no network" report.
 */
class ConnectivityStateMachine(
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val consecutiveFailuresToOffline: Int = 2,
    private val noNetworkMs: Long = NO_NETWORK_MS,
    private val resumeTimeoutGraceMs: Long = RESUME_TIMEOUT_GRACE_MS,
) {
    var phase: ConnectivityPhase = ConnectivityPhase.Online
        private set
    var consecutiveFailures: Int = 0
        private set

    private var noNetworkSince: Long? = null
    private var lastForegroundAt: Long = clock()

    val isOffline: Boolean get() = phase == ConnectivityPhase.Offline
    val isSuspected: Boolean get() = phase == ConnectivityPhase.Suspected

    fun onColdStart() = onForeground()

    fun onProcessRestore() = onForeground()

    /** ON_START / ON_RESUME: presume online and let the user browse immediately. */
    fun onForeground() {
        consecutiveFailures = 0
        noNetworkSince = null
        lastForegroundAt = clock()
        phase = ConnectivityPhase.Online
    }

    /**
     * ConnectivityManager updates never flip us offline by themselves.
     * Missing VALIDATED is ignored — [present] is "has any internet-capable network".
     */
    fun onSystemNetworkPresent(present: Boolean) {
        if (present) {
            noNetworkSince = null
        } else if (noNetworkSince == null) {
            noNetworkSince = clock()
        }
        tick()
    }

    fun tick(now: Long = clock()) {
        val since = noNetworkSince ?: return
        if (now - since >= noNetworkMs) {
            phase = ConnectivityPhase.Offline
        }
    }

    fun onRequestSuccess() {
        consecutiveFailures = 0
        noNetworkSince = null
        phase = ConnectivityPhase.Online
    }

    fun onRequestFailure(error: Throwable, now: Long = clock()) {
        if (isCancellation(error)) return
        if (!isNetworkEvidence(error, now)) return
        consecutiveFailures += 1
        phase = if (consecutiveFailures >= consecutiveFailuresToOffline) {
            ConnectivityPhase.Offline
        } else {
            ConnectivityPhase.Suspected
        }
    }

    private fun isNetworkEvidence(error: Throwable, now: Long): Boolean {
        val root = unwrap(error)
        if (root is SocketTimeoutException) {
            if (now - lastForegroundAt < resumeTimeoutGraceMs) return false
            return true
        }
        return root is UnknownHostException ||
            root is ConnectException ||
            root is NoRouteToHostException
    }

    companion object {
        const val NO_NETWORK_MS = 5_000L
        const val RESUME_TIMEOUT_GRACE_MS = 5_000L
        const val BANNER_MAX_DELAY_MS = 5_000L

        fun isCancellation(error: Throwable): Boolean {
            var t: Throwable? = error
            val seen = HashSet<Throwable>()
            while (t != null && seen.add(t)) {
                if (t is CancellationException) return true
                val msg = t.message.orEmpty()
                if (t is InterruptedIOException &&
                    (msg.contains("Canceled", ignoreCase = true) ||
                        msg.contains("cancelled", ignoreCase = true))
                ) {
                    return true
                }
                if (t is IOException && msg.equals("Canceled", ignoreCase = true)) return true
                t = t.cause
            }
            return false
        }

        private fun unwrap(error: Throwable): Throwable {
            var t = error
            val seen = HashSet<Throwable>()
            while (t.cause != null && t.cause !== t && seen.add(t)) {
                t = t.cause!!
            }
            return t
        }
    }
}
