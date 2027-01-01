package com.bahnseninstitute.android

import android.content.Context
import com.bahnseninstitute.android.data.brand.BrandRepository
import com.bahnseninstitute.android.data.local.AppDatabase
import com.bahnseninstitute.android.data.offline.ConnectivityMonitor
import com.bahnseninstitute.android.data.offline.ConnectivityTracker
import com.bahnseninstitute.android.data.offline.OfflineSettings
import com.bahnseninstitute.android.data.remote.BahnsenApi
import kotlinx.coroutines.CoroutineScope
import com.bahnseninstitute.android.data.repo.CatalogRepository
import com.bahnseninstitute.android.data.repo.OfflineRepository
import com.bahnseninstitute.android.data.repo.ProgressRepository
import com.bahnseninstitute.android.data.repo.SearchRepository
import com.bahnseninstitute.android.data.repo.StudyRepository
import com.bahnseninstitute.android.data.repo.TranscriptRepository
import com.bahnseninstitute.android.data.update.AppUpdater
import com.bahnseninstitute.android.data.update.createAppUpdater
import com.bahnseninstitute.android.player.PlayerController
import com.bahnseninstitute.android.ui.language.AppLanguage
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val connectivity = ConnectivityTracker()
    val database: AppDatabase = AppDatabase.create(appContext)
    val api: BahnsenApi = BahnsenApi(client = BahnsenApi.defaultClient(connectivity))
    val catalogRepository = CatalogRepository(database, api)
    val progressRepository = ProgressRepository(database)
    val offlineSettings = OfflineSettings(appContext)
    val offlineRepository = OfflineRepository.create(appContext, database, api, offlineSettings)
    val transcriptRepository = TranscriptRepository(
        database,
        api,
        offlineRepository,
        mediaLanguage = { AppLanguage.mediaCode() },
    )
    val searchRepository = SearchRepository(api)
    val studyRepository = StudyRepository(api)
    val brandRepository = BrandRepository(api, File(appContext.filesDir, "brand"))
    val playerController = PlayerController(
        appContext,
        api,
        progressRepository,
        offlineRepository,
        transcriptRepository,
    )
    val appUpdater: AppUpdater = createAppUpdater(appContext)
    private var connectivityMonitor: ConnectivityMonitor? = null

    fun startConnectivity(scope: CoroutineScope) {
        connectivity.onColdStart()
        if (connectivityMonitor == null) {
            connectivityMonitor = ConnectivityMonitor(appContext, scope, connectivity).also { it.start() }
        }
    }

    fun notifyForeground() {
        connectivity.onForeground()
    }
}
