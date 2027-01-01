package com.bahnseninstitute.android

import android.app.Application
import com.bahnseninstitute.android.util.runCatchingNonCancellation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BahnsenApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.startConnectivity(scope)
        scope.launch {
            runCatchingNonCancellation { container.brandRepository.refresh() }
        }
        scope.launch {
            runCatchingNonCancellation { container.catalogRepository.refresh(force = false) }
            runCatchingNonCancellation { container.offlineRepository.pruneExpired() }
            runCatchingNonCancellation { container.appUpdater.check(force = false) }
        }
    }

    fun notifyForeground() {
        container.notifyForeground()
        scope.launch {
            runCatchingNonCancellation { container.catalogRepository.refresh(force = false) }
        }
    }
}
