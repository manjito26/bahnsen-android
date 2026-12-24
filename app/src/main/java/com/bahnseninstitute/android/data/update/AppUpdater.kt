package com.bahnseninstitute.android.data.update

import kotlinx.coroutines.flow.Flow
import java.io.File

sealed class UpdateUiState {
    data object Idle : UpdateUiState()
    data object Checking : UpdateUiState()
    data object UpToDate : UpdateUiState()
    data class Available(val release: LatestRelease) : UpdateUiState()
    data class Downloading(val release: LatestRelease, val downloaded: Long, val total: Long) : UpdateUiState()
    data class Verifying(val release: LatestRelease) : UpdateUiState()
    data class ReadyToInstall(val release: LatestRelease, val apk: File) : UpdateUiState()
    data class NeedsInstallPermission(val release: LatestRelease, val apk: File) : UpdateUiState()
    data class Error(val message: String) : UpdateUiState()
    data object Unsupported : UpdateUiState()
}

interface AppUpdater {
    val supported: Boolean
    val state: Flow<UpdateUiState>
    /** Launch a check on the updater-owned scope. Safe to call from UI click handlers. */
    fun checkAsync(force: Boolean = false)
    /** Launch a download on the updater-owned scope. Safe to call from UI click handlers. */
    fun downloadAsync()
    suspend fun check(force: Boolean = false)
    suspend fun download()
    fun install()
    fun later()
    fun skip()
    fun dismissMessage()
}

class NoOpAppUpdater : AppUpdater {
    override val supported: Boolean = false
    override val state: Flow<UpdateUiState> = kotlinx.coroutines.flow.flowOf(UpdateUiState.Unsupported)
    override fun checkAsync(force: Boolean) = Unit
    override fun downloadAsync() = Unit
    override suspend fun check(force: Boolean) = Unit
    override suspend fun download() = Unit
    override fun install() = Unit
    override fun later() = Unit
    override fun skip() = Unit
    override fun dismissMessage() = Unit
}
