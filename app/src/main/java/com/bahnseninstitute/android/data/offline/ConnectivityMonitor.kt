package com.bahnseninstitute.android.data.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

object ConnectivityPolicy {
    const val PING_TIMEOUT_MS = 3_500L

    /**
     * Cold start: unknown (`null`) and an internet-capable network (`true`) are
     * online. Only an explicit "no internet-capable network" (`false`) starts offline.
     */
    fun initialOnline(internetCapable: Boolean?): Boolean = internetCapable != false

    /** After `onLost`, stay online only if another internet-capable network remains. */
    fun onlineAfterLost(internetCapable: Boolean?): Boolean = internetCapable == true
}

class ConnectivityMonitor(
    private val scope: CoroutineScope,
    private val internetCapable: () -> Boolean?,
    private val ping: suspend () -> Boolean,
    private val bind: ((Callbacks) -> () -> Unit)? = null,
    private val pingDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    class Callbacks(
        val onAvailable: () -> Unit,
        val onLost: () -> Unit,
        val onInternetAvailable: () -> Unit,
    )

    private val _online = MutableStateFlow(ConnectivityPolicy.initialOnline(internetCapable()))
    val online: StateFlow<Boolean> = _online
    private var pingJob: Job? = null
    private var unbind: (() -> Unit)? = null

    constructor(
        context: Context,
        scope: CoroutineScope,
        ping: suspend () -> Boolean,
    ) : this(
        scope = scope,
        internetCapable = {
            val cm = context.applicationContext
                .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            snapshotInternetCapable(cm)
        },
        ping = ping,
        bind = { callbacks -> bindAndroid(context.applicationContext, callbacks) },
    )

    fun start() {
        if (unbind == null) {
            unbind = bind?.invoke(
                Callbacks(
                    onAvailable = { schedulePing() },
                    onLost = { onLinkLost() },
                    onInternetAvailable = { schedulePing() },
                ),
            )
        }
        if (internetCapable() == false) {
            _online.value = false
        } else {
            schedulePing()
        }
    }

    fun stop() {
        pingJob?.cancel()
        pingJob = null
        unbind?.invoke()
        unbind = null
    }

    private fun onLinkLost() {
        pingJob?.cancel()
        pingJob = null
        _online.value = ConnectivityPolicy.onlineAfterLost(internetCapable())
    }

    private fun schedulePing() {
        if (internetCapable() == false) {
            _online.value = false
            return
        }
        pingJob?.cancel()
        pingJob = scope.launch(pingDispatcher) {
            val reachable = withTimeoutOrNull(ConnectivityPolicy.PING_TIMEOUT_MS) {
                runCatching { ping() }.getOrDefault(false)
            } ?: false
            _online.value = reachable
        }
    }

    companion object {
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
                callbacks.onInternetAvailable()
            }
        }
    }
    val request = NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()
    runCatching { cm.registerNetworkCallback(request, callback) }
    return { runCatching { cm.unregisterNetworkCallback(callback) } }
}
