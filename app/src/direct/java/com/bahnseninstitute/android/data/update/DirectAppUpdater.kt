package com.bahnseninstitute.android.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.bahnseninstitute.android.BuildConfig
import com.bahnseninstitute.android.R
import com.bahnseninstitute.android.util.rethrowIfCancellation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class DirectAppUpdater(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : AppUpdater {
    private val prefs = context.getSharedPreferences("apk_updates", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    override val state: Flow<UpdateUiState> = _state
    override val supported: Boolean = true

    private var currentRelease: LatestRelease? = null
    private var currentApk: File? = null

    override fun checkAsync(force: Boolean) {
        scope.launch { check(force) }
    }

    override fun downloadAsync() {
        scope.launch { download() }
    }

    override suspend fun check(force: Boolean) {
        if (!force) {
            val last = prefs.getLong(KEY_LAST_CHECK, 0L)
            if (System.currentTimeMillis() - last < CHECK_INTERVAL_MS &&
                _state.value !is UpdateUiState.Error
            ) {
                val cached = prefs.getString(KEY_CACHED_JSON, null)
                if (!cached.isNullOrBlank()) {
                    applyRelease(UpdateVerifier.parseLatestJson(cached), silent = true)
                }
                return
            }
        }
        _state.value = UpdateUiState.Checking
        try {
            val release = withContext(Dispatchers.IO) { fetchLatest() }
            prefs.edit()
                .putLong(KEY_LAST_CHECK, System.currentTimeMillis())
                .putString(KEY_CACHED_JSON, UpdateVerifier.json.encodeToString(LatestRelease.serializer(), release))
                .apply()
            applyRelease(release, silent = !force)
        } catch (t: Throwable) {
            _state.value = t.toUpdateUiError(context.getString(R.string.update_unable_check))
        }
    }

    private fun applyRelease(release: LatestRelease, silent: Boolean) {
        currentRelease = release
        val skipped = prefs.getInt(KEY_SKIPPED, -1).takeIf { it > 0 }
        val decision = UpdateVerifier.decide(
            release = release,
            localVersionCode = BuildConfig.VERSION_CODE,
            deviceMinSdk = Build.VERSION.SDK_INT,
            skippedVersionCode = skipped,
        )
        _state.value = when (decision) {
            UpdateDecision.UpToDate -> if (silent) UpdateUiState.Idle else UpdateUiState.UpToDate
            UpdateDecision.Skipped -> UpdateUiState.Idle
            is UpdateDecision.Available -> UpdateUiState.Available(decision.release)
            is UpdateDecision.Incompatible -> UpdateUiState.Error(
                context.getString(R.string.update_requires_api, decision.release.minSdk),
            )
        }
    }

    override suspend fun download() {
        val release = currentRelease ?: return
        val dir = File(context.filesDir, "updates").apply { mkdirs() }
        cleanupOld(dir, keep = null)
        val apk = File(dir, "bahnsen-${release.versionName}.apk")
        _state.value = UpdateUiState.Downloading(release, 0L, release.sizeBytes)
        try {
            withContext(Dispatchers.IO) {
                downloadResumable(release, apk)
                _state.value = UpdateUiState.Verifying(release)
                if (!UpdateVerifier.matchesSha256(apk, release.sha256)) {
                    apk.delete()
                    throw IllegalStateException(context.getString(R.string.update_sha_mismatch))
                }
            }
            currentApk = apk
            if (canInstall()) {
                _state.value = UpdateUiState.ReadyToInstall(release, apk)
            } else {
                _state.value = UpdateUiState.NeedsInstallPermission(release, apk)
            }
        } catch (t: Throwable) {
            _state.value = t.toUpdateUiError(context.getString(R.string.update_download_failed))
        }
    }

    override fun install() {
        val apk = currentApk ?: return
        val release = currentRelease ?: return
        if (!apk.exists()) {
            _state.value = UpdateUiState.Error(context.getString(R.string.update_apk_missing))
            return
        }
        if (!canInstall()) {
            _state.value = UpdateUiState.NeedsInstallPermission(release, apk)
            openUnknownSources()
            return
        }
        try {
            installWithPackageInstaller(apk)
        } catch (t: Throwable) {
            t.rethrowIfCancellation()
            try {
                installWithFileProvider(apk)
            } catch (inner: Throwable) {
                _state.value = inner.toUpdateUiError(context.getString(R.string.update_unable_installer))
            }
        }
    }

    override fun later() {
        _state.value = UpdateUiState.Idle
    }

    override fun skip() {
        currentRelease?.let { prefs.edit().putInt(KEY_SKIPPED, it.versionCode).apply() }
        _state.value = UpdateUiState.Idle
    }

    override fun dismissMessage() {
        if (_state.value is UpdateUiState.UpToDate || _state.value is UpdateUiState.Error) {
            _state.value = UpdateUiState.Idle
        }
    }

    fun openUnknownSources() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun canInstall(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    private fun fetchLatest(): LatestRelease {
        val apiUrl = "https://api.github.com/repos/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest"
        val body = httpGet(apiUrl)
        val github = UpdateVerifier.json.decodeFromString(GithubRelease.serializer(), body)
        val latestAsset = github.assets.firstOrNull { it.name.equals("latest.json", ignoreCase = true) }
            ?: throw IllegalStateException("latest.json is missing from the GitHub release.")
        val jsonBody = httpGet(latestAsset.browserDownloadUrl)
        return UpdateVerifier.parseLatestJson(jsonBody)
    }

    private fun downloadResumable(release: LatestRelease, dest: File) {
        dest.parentFile?.mkdirs()
        var existing = if (dest.exists()) dest.length() else 0L
        val requestBuilder = Request.Builder()
            .url(release.apkUrl)
            .header("User-Agent", "BahnsenAndroid/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/octet-stream")
        if (existing > 0) {
            requestBuilder.header("Range", "bytes=$existing-")
        }
        client.newCall(requestBuilder.build()).execute().use { response ->
            if (response.code == 416) {
                dest.delete()
                existing = 0
                downloadResumable(release, dest)
                return
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Download failed (HTTP ${response.code})")
            }
            val append = response.code == 206 && existing > 0
            val body = response.body ?: throw IllegalStateException("Empty response")
            val total = when {
                release.sizeBytes > 0 -> release.sizeBytes
                append -> existing + body.contentLength().coerceAtLeast(0)
                body.contentLength() > 0 -> body.contentLength()
                else -> -1L
            }
            body.byteStream().use { input ->
                FileOutputStream(dest, append).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var written = if (append) existing else 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        written += read
                        _state.value = UpdateUiState.Downloading(release, written, total)
                    }
                    output.flush()
                }
            }
        }
        if (release.sizeBytes > 0 && dest.length() != release.sizeBytes) {
            throw IllegalStateException("Download size mismatch (${dest.length()} vs ${release.sizeBytes})")
        }
    }

    private fun httpGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "BahnsenAndroid/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/vnd.github+json, application/json")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            return body
        }
    }

    private fun installWithPackageInstaller(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val callback = Intent(context, UpdateInstallReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            val pending = PendingIntent.getBroadcast(context, sessionId, callback, flags)
            session.commit(pending.intentSender)
        }
    }

    private fun installWithFileProvider(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun cleanupOld(dir: File, keep: File?) {
        dir.listFiles()?.forEach { file ->
            if (file != keep) file.delete()
        }
    }

    @Serializable
    private data class GithubRelease(
        val assets: List<GithubAsset> = emptyList(),
        @SerialName("tag_name") val tagName: String? = null,
    )

    @Serializable
    private data class GithubAsset(
        val name: String,
        @SerialName("browser_download_url") val browserDownloadUrl: String,
    )

    companion object {
        private const val KEY_LAST_CHECK = "last_check_at"
        private const val KEY_SKIPPED = "skipped_version_code"
        private const val KEY_CACHED_JSON = "cached_latest_json"
        private const val CHECK_INTERVAL_MS = 12 * 60 * 60 * 1000L
    }
}
