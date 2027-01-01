package com.bahnseninstitute.android.data.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Watches [ConnectivityManager] for "no network at all" and ticks the
 * [ConnectivityTracker] grace timer. Callbacks never flip the UI offline
 * by themselves — that takes [ConnectivityStateMachine.NO_NETWORK_MS] of
 * continuous absence, or two real request failures.
 */
class ConnectivityMonitor(
    private val scope: CoroutineScope,
    private val tracker: ConnectivityTracker,
    private val internetCapable: () -> Boolean?,
    private val bind: ((Callbacks) -> () -> Unit)? = null,
) {
    class Callbacks(
        val onAvailable: () -> Unit,
        val onLost: () -> Unit,
    )

    private var ticker: Job? = null
    private var unbind: (() -> Unit)? = null

    constructor(
        context: Context,
        scope: CoroutineScope,
        tracker: ConnectivityTracker,
    ) : this(
        scope = scope,
        tracker = tracker,
        internetCapable = {
            val cm = context.applicationContext
                .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            snapshotInternetCapable(cm)
        },
        bind = { callbacks -> bindAndroid(context.applicationContext, callbacks) },
    )

    fun start() {
        if (unbind == null) {
            unbind = bind?.invoke(
                Callbacks(
                    onAvailable = { tracker.onSystemNetworkPresent(true) },
                    onLost = {
                        tracker.onSystemNetworkPresent(internetCapable() == true)
                    },
                ),
            )
        }
        val capable = internetCapable()
        if (capable == false) {
            tracker.onSystemNetworkPresent(false)
        } else if (capable == true) {
            tracker.onSystemNetworkPresent(true)
        }
        if (ticker == null) {
            ticker = scope.launch {
                while (isActive) {
                    delay(TICK_MS)
                    when (internetCapable()) {
                        true -> tracker.onSystemNetworkPresent(true)
                        false -> tracker.onSystemNetworkPresent(false)
                        null -> Unit
                    }
                    tracker.tick()
                }
            }
        }
    }

    fun stop() {
        ticker?.cancel()
        ticker = null
        unbind?.invoke()
        unbind = null
    }

    companion object {
        const val TICK_MS = 250L

        internal fun snapshotInternetCapable(cm: ConnectivityManager): Boolean? {
            val active = cm.activeNetwork ?: return null
            val caps = cm.getNetworkCapabilities(active) ?: return null
            return hasInternet(caps)
        }

        internal fun hasInternet(caps: NetworkCapabilities): Boolean =
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

private fun bindAndroid(context: Context, callbacks: ConnectivityMonitor.Callbacks): () -> Unit {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            callbacks.onAvailable()
        }

        override fun onLost(network: Network) {
            callbacks.onLost()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            if (ConnectivityMonitor.hasInternet(networkCapabilities)) {
                callbacks.onAvailable()
            }
        }
    }
    val request = NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()
    runCatching { cm.registerNetworkCallback(request, callback) }
    return { runCatching { cm.unregisterNetworkCallback(callback) } }
}
