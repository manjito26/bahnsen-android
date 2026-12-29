package com.bahnseninstitute.android.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.AppContainer
import com.bahnseninstitute.android.BuildConfig
import com.bahnseninstitute.android.R
import com.bahnseninstitute.android.data.offline.AutoCacheLimit
import com.bahnseninstitute.android.data.offline.formatLectureCount
import com.bahnseninstitute.android.data.offline.formatStorage
import com.bahnseninstitute.android.data.update.AppUpdater
import com.bahnseninstitute.android.data.update.UpdateUiState
import com.bahnseninstitute.android.ui.library.LibraryTags
import com.bahnseninstitute.android.ui.library.ViewToggle
import com.bahnseninstitute.android.ui.theme.Portal
import com.bahnseninstitute.android.ui.update.downloadLabel
import com.bahnseninstitute.android.ui.update.progressFraction
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        TopAppBar(title = { Text("Settings") })
        SettingsAboutHeader(
            versionLabel = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        )
        ListItem(
            headlineContent = { Text("Distribution") },
            supportingContent = {
                Text(if (BuildConfig.IN_APP_UPDATES) "Direct APK / Obtainium" else "Play Store")
            },
        )
        SettingsLibraryHostItem()
        if (container.appUpdater.supported) {
            SettingsUpdateSection(container.appUpdater)
        }
        SettingsOfflineStorageSection(container)
    }
}

internal fun libraryHostLabel(baseUrl: String): String =
    baseUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')

@Composable
internal fun SettingsLibraryHostItem(
    hostLabel: String = libraryHostLabel(BuildConfig.API_BASE_URL),
    modifier: Modifier = Modifier,
) {
    ListItem(
        headlineContent = { Text("Library") },
        supportingContent = { Text(hostLabel) },
        modifier = modifier.testTag(LibraryTags.SETTINGS_LIBRARY),
    )
}

@Composable
internal fun SettingsAboutHeader(
    versionLabel: String,
    modifier: Modifier = Modifier,
    appName: String = stringResource(R.string.app_name),
) {
    ListItem(
        leadingContent = {
            Image(
                painterResource(R.drawable.logo_shield_gold),
                contentDescription = "The Bahnsen Institute",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(width = 28.dp, height = 38.dp),
            )
        },
        headlineContent = { Text(appName) },
        supportingContent = { Text(versionLabel) },
        modifier = modifier.testTag(LibraryTags.SETTINGS_ABOUT),
    )
}

@Composable
internal fun SettingsOfflineStorageSection(container: AppContainer, modifier: Modifier = Modifier) {
    val items by container.offlineRepository.observeAll().collectAsStateWithLifecycle(emptyList())
    val settings = container.offlineSettings
    var autoCache by remember { mutableStateOf(settings.autoCacheEnabled) }
    var keepIndefinitely by remember { mutableStateOf(settings.keepIndefinitely) }
    var limit by remember { mutableStateOf(settings.autoCacheLimit) }
    val scope = rememberCoroutineScope()
    val ready = items.count { it.playable }
    val bytes = items.sumOf { it.sizeBytes }
    SettingsOfflineStorageCard(
        usageLabel = "${formatLectureCount(ready)} · ${formatStorage(bytes)}",
        autoCache = autoCache,
        keepIndefinitely = keepIndefinitely,
        limit = limit,
        onAutoCacheChange = {
            autoCache = it
            settings.autoCacheEnabled = it
        },
        onKeepIndefinitelyChange = {
            keepIndefinitely = it
            settings.keepIndefinitely = it
        },
        onLimitChange = {
            limit = it
            settings.autoCacheLimit = it
        },
        onClearAutoCache = { scope.launch { container.offlineRepository.clearAutoCache() } },
        onClearAll = { scope.launch { container.offlineRepository.clearAll() } },
        modifier = modifier,
    )
}

@Composable
internal fun SettingsOfflineStorageCard(
    usageLabel: String,
    autoCache: Boolean,
    keepIndefinitely: Boolean,
    limit: AutoCacheLimit,
    onAutoCacheChange: (Boolean) -> Unit,
    onKeepIndefinitelyChange: (Boolean) -> Unit,
    onLimitChange: (AutoCacheLimit) -> Unit,
    onClearAutoCache: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .testTag(LibraryTags.SETTINGS_OFFLINE)
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text("Offline storage", style = MaterialTheme.typography.titleMedium, color = Portal.Ink)
            Text(
                usageLabel,
                style = MaterialTheme.typography.bodySmall,
                color = Portal.Muted,
                modifier = Modifier.testTag(LibraryTags.SETTINGS_OFFLINE_USAGE),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Auto-cache while listening",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Portal.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Keeps the last 7 days",
                    style = MaterialTheme.typography.bodySmall,
                    color = Portal.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = autoCache,
                onCheckedChange = onAutoCacheChange,
                modifier = Modifier.testTag(LibraryTags.SETTINGS_OFFLINE_AUTO),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Keep cached lectures indefinitely",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Portal.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (keepIndefinitely) {
                        "Cached lectures never expire automatically"
                    } else {
                        "Cached lectures expire after 7 days"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Portal.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = keepIndefinitely,
                onCheckedChange = onKeepIndefinitelyChange,
                modifier = Modifier.testTag(LibraryTags.SETTINGS_OFFLINE_KEEP),
            )
        }
        Text(
            "Auto-cache limit",
            style = MaterialTheme.typography.bodySmall,
            color = Portal.Ink,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag(LibraryTags.SETTINGS_OFFLINE_LIMIT),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AutoCacheLimit.entries.forEach { option ->
                ViewToggle(
                    label = option.label,
                    pressed = limit == option,
                    onClick = { onLimitChange(option) },
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        OutlinedButton(
            onClick = onClearAutoCache,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(40.dp)
                .testTag(LibraryTags.SETTINGS_OFFLINE_CLEAR_CACHE),
        ) {
            Text("Clear auto-cache", fontSize = 13.sp)
        }
        Button(
            onClick = onClearAll,
            colors = ButtonDefaults.buttonColors(
                containerColor = Portal.Crimson,
                contentColor = Color.White,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(40.dp)
                .testTag(LibraryTags.SETTINGS_OFFLINE_CLEAR_ALL),
        ) {
            Text("Clear all downloads", fontSize = 13.sp)
        }
    }
}

@Composable
internal fun SettingsUpdateSection(updater: AppUpdater, modifier: Modifier = Modifier) {
    val updateState by updater.state.collectAsStateWithLifecycle(UpdateUiState.Idle)
    val busy = updateState is UpdateUiState.Checking ||
        updateState is UpdateUiState.Downloading ||
        updateState is UpdateUiState.Verifying

    Column(modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text("In-app updates") },
            supportingContent = { Text(settingsUpdateStatus(updateState)) },
        )
        Button(
            onClick = { updater.checkAsync(force = true) },
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag(LibraryTags.SETTINGS_CHECK),
        ) {
            Text("Check for updates")
        }
        when (val s = updateState) {
            is UpdateUiState.Available -> {
                Spacer(Modifier.height(8.dp))
                CrimsonAction(
                    "Update now",
                    onClick = { updater.downloadAsync() },
                    testTag = LibraryTags.SETTINGS_UPDATE_NOW,
                )
            }
            is UpdateUiState.Downloading -> {
                SettingsProgress(
                    label = downloadLabel(s.downloaded, s.total),
                    progress = progressFraction(s.downloaded, s.total),
                )
            }
            is UpdateUiState.Verifying -> {
                SettingsProgress(label = "Verifying SHA-256…", progress = null)
            }
            is UpdateUiState.ReadyToInstall -> {
                Spacer(Modifier.height(8.dp))
                CrimsonAction(
                    "Install now",
                    onClick = { updater.install() },
                    testTag = LibraryTags.SETTINGS_INSTALL,
                )
            }
            is UpdateUiState.NeedsInstallPermission -> {
                Spacer(Modifier.height(8.dp))
                CrimsonAction(
                    "Allow unknown apps",
                    onClick = { updater.install() },
                    testTag = LibraryTags.SETTINGS_ALLOW_UNKNOWN,
                )
            }
            else -> Unit
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CrimsonAction(label: String, onClick: () -> Unit, testTag: String) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = Portal.Crimson,
            contentColor = Color.White,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag(testTag),
    ) {
        Text(label)
    }
}

@Composable
private fun SettingsProgress(label: String, progress: Float?) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(LibraryTags.SETTINGS_UPDATE_PROGRESS),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = Portal.Ink,
        )
        Spacer(Modifier.height(8.dp))
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                color = Portal.Crimson,
                trackColor = Portal.Line,
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                color = Portal.Crimson,
                trackColor = Portal.Line,
            )
        }
    }
}

internal fun settingsUpdateStatus(state: UpdateUiState): String = when (state) {
    UpdateUiState.Checking -> "Checking…"
    UpdateUiState.UpToDate -> "You are up to date"
    is UpdateUiState.Available -> "Version ${state.release.versionName} is available"
    is UpdateUiState.Downloading -> downloadLabel(state.downloaded, state.total)
    is UpdateUiState.Verifying -> "Verifying SHA-256…"
    is UpdateUiState.ReadyToInstall -> "Ready to install ${state.release.versionName}"
    is UpdateUiState.NeedsInstallPermission -> "Allow installing unknown apps to continue"
    is UpdateUiState.Error -> state.message
    else -> "Checks GitHub Releases at most once every 12 hours"
}
