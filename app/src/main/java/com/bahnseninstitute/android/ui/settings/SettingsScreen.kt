package com.bahnseninstitute.android.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import com.bahnseninstitute.android.data.offline.formatStorage
import com.bahnseninstitute.android.data.update.AppUpdater
import com.bahnseninstitute.android.data.update.UpdateUiState
import com.bahnseninstitute.android.ui.language.AppLanguage
import com.bahnseninstitute.android.ui.language.AppLanguageOption
import com.bahnseninstitute.android.ui.library.LibraryTags
import com.bahnseninstitute.android.ui.library.ViewToggle
import com.bahnseninstitute.android.ui.library.lectureCountLabel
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
        TopAppBar(title = { Text(stringResource(R.string.settings)) })
        SettingsAboutHeader(
            versionLabel = stringResource(
                R.string.settings_version,
                BuildConfig.VERSION_NAME,
                BuildConfig.VERSION_CODE,
            ),
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_distribution)) },
            supportingContent = {
                Text(
                    stringResource(
                        if (BuildConfig.IN_APP_UPDATES) {
                            R.string.settings_distribution_direct
                        } else {
                            R.string.settings_distribution_play
                        },
                    ),
                )
            },
        )
        SettingsLibraryHostItem()
        SettingsLanguageSection()
        if (container.appUpdater.supported) {
            SettingsUpdateSection(container.appUpdater)
        }
        SettingsOfflineStorageSection(container)
    }
}

@Composable
internal fun SettingsLanguageSection(modifier: Modifier = Modifier) {
    val selected = AppLanguage.currentOption()
    Column(
        modifier
            .fillMaxWidth()
            .testTag(LibraryTags.SETTINGS_LANGUAGE)
            .padding(bottom = 8.dp),
    ) {
        Text(
            stringResource(R.string.settings_language),
            style = MaterialTheme.typography.titleMedium,
            color = Portal.Ink,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LanguageOptionRow(
            label = stringResource(R.string.language_system),
            selected = selected == AppLanguageOption.System,
            onClick = { AppLanguage.apply(AppLanguageOption.System) },
        )
        LanguageOptionRow(
            label = stringResource(R.string.language_english),
            selected = selected == AppLanguageOption.English,
            onClick = { AppLanguage.apply(AppLanguageOption.English) },
        )
        LanguageOptionRow(
            label = stringResource(R.string.language_spanish),
            selected = selected == AppLanguageOption.Spanish,
            onClick = { AppLanguage.apply(AppLanguageOption.Spanish) },
        )
    }
}

@Composable
private fun LanguageOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        trailingContent = {
            ViewToggle(
                label = if (selected) "●" else "○",
                pressed = selected,
                onClick = onClick,
                compact = true,
            )
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

internal fun libraryHostLabel(baseUrl: String): String =
    baseUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')

@Composable
internal fun SettingsLibraryHostItem(
    hostLabel: String = libraryHostLabel(BuildConfig.API_BASE_URL),
    modifier: Modifier = Modifier,
) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_library)) },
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
                contentDescription = stringResource(R.string.brand_title),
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
        usageLabel = "${lectureCountLabel(ready)} · ${formatStorage(bytes)}",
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
            Text(stringResource(R.string.offline_storage), style = MaterialTheme.typography.titleMedium, color = Portal.Ink)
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
                    stringResource(R.string.auto_cache_while_listening),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Portal.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.keeps_last_7_days),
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
                    stringResource(R.string.keep_indefinitely),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Portal.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(
                        if (keepIndefinitely) R.string.keep_indefinitely_on else R.string.keep_indefinitely_off,
                    ),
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
            stringResource(R.string.auto_cache_limit),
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
                    label = autoCacheLimitLabel(option),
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
            Text(stringResource(R.string.clear_auto_cache), fontSize = 13.sp)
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
            Text(stringResource(R.string.clear_all_downloads), fontSize = 13.sp)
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
            headlineContent = { Text(stringResource(R.string.in_app_updates)) },
            supportingContent = { Text(localizedUpdateStatus(updateState)) },
        )
        Button(
            onClick = { updater.checkAsync(force = true) },
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag(LibraryTags.SETTINGS_CHECK),
        ) {
            Text(stringResource(R.string.check_for_updates))
        }
        when (val s = updateState) {
            is UpdateUiState.Available -> {
                Spacer(Modifier.height(8.dp))
                CrimsonAction(
                    stringResource(R.string.update_now),
                    onClick = { updater.downloadAsync() },
                    testTag = LibraryTags.SETTINGS_UPDATE_NOW,
                )
            }
            is UpdateUiState.Downloading -> {
                SettingsProgress(
                    label = localizedDownloadLabel(s.downloaded, s.total),
                    progress = progressFraction(s.downloaded, s.total),
                )
            }
            is UpdateUiState.Verifying -> {
                SettingsProgress(label = stringResource(R.string.update_verifying), progress = null)
            }
            is UpdateUiState.ReadyToInstall -> {
                Spacer(Modifier.height(8.dp))
                CrimsonAction(
                    stringResource(R.string.install_now),
                    onClick = { updater.install() },
                    testTag = LibraryTags.SETTINGS_INSTALL,
                )
            }
            is UpdateUiState.NeedsInstallPermission -> {
                Spacer(Modifier.height(8.dp))
                CrimsonAction(
                    stringResource(R.string.allow_unknown_apps),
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

@Composable
private fun autoCacheLimitLabel(limit: AutoCacheLimit): String = when (limit) {
    AutoCacheLimit.MB_500 -> stringResource(R.string.limit_500_mb)
    AutoCacheLimit.GB_1 -> stringResource(R.string.limit_1_gb)
    AutoCacheLimit.GB_2 -> stringResource(R.string.limit_2_gb)
    AutoCacheLimit.Unlimited -> stringResource(R.string.limit_unlimited)
}

@Composable
internal fun localizedUpdateStatus(state: UpdateUiState): String = when (state) {
    UpdateUiState.Checking -> stringResource(R.string.update_checking)
    UpdateUiState.UpToDate -> stringResource(R.string.update_up_to_date)
    is UpdateUiState.Available -> stringResource(R.string.update_version_available, state.release.versionName)
    is UpdateUiState.Downloading -> localizedDownloadLabel(state.downloaded, state.total)
    is UpdateUiState.Verifying -> stringResource(R.string.update_verifying)
    is UpdateUiState.ReadyToInstall -> stringResource(R.string.update_ready_to_install, state.release.versionName)
    is UpdateUiState.NeedsInstallPermission -> stringResource(R.string.update_needs_unknown)
    is UpdateUiState.Error -> state.message
    else -> stringResource(R.string.update_idle_hint)
}

@Composable
private fun localizedDownloadLabel(downloaded: Long, total: Long): String {
    val percent = if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 100) else null
    return if (percent != null) {
        stringResource(R.string.update_downloading_percent, percent)
    } else {
        stringResource(R.string.update_downloading)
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
