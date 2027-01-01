package com.bahnseninstitute.android.data.offline

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

class ConnectivityTracker(
    clock: () -> Long = { System.currentTimeMillis() },
) {
    private val machine = ConnectivityStateMachine(clock)
    private val _phase = MutableStateFlow(ConnectivityPhase.Online)
    val phase: StateFlow<ConnectivityPhase> = _phase

    val interceptor: Interceptor = Interceptor { chain ->
        try {
            val response = chain.proceed(chain.request())
            onRequestSuccess()
            response
        } catch (e: IOException) {
            onRequestFailure(e)
            throw e
        }
    }

    @Synchronized
    fun onColdStart() {
        machine.onColdStart()
        publish()
    }

    @Synchronized
    fun onForeground() {
        machine.onForeground()
        publish()
    }

    @Synchronized
    fun onSystemNetworkPresent(present: Boolean) {
        machine.onSystemNetworkPresent(present)
        publish()
    }

    @Synchronized
    fun tick() {
        machine.tick()
        publish()
    }

    @Synchronized
    fun onRequestSuccess() {
        machine.onRequestSuccess()
        publish()
    }

    @Synchronized
    fun onRequestFailure(error: Throwable) {
        machine.onRequestFailure(error)
        publish()
    }

    private fun publish() {
        _phase.value = machine.phase
    }
}
