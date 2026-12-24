package com.bahnseninstitute.android.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.AppContainer
import com.bahnseninstitute.android.BuildConfig
import com.bahnseninstitute.android.data.update.AppUpdater
import com.bahnseninstitute.android.data.update.UpdateUiState
import com.bahnseninstitute.android.ui.library.LibraryTags
import com.bahnseninstitute.android.ui.theme.Portal
import com.bahnseninstitute.android.ui.update.downloadLabel
import com.bahnseninstitute.android.ui.update.progressFraction
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopAppBar(title = { Text("Settings") })
        ListItem(
            headlineContent = { Text("Version") },
            supportingContent = { Text("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})") },
        )
        ListItem(
            headlineContent = { Text("Distribution") },
            supportingContent = {
                Text(if (BuildConfig.IN_APP_UPDATES) "Direct APK / Obtainium" else "Play Store")
            },
        )
        ListItem(
            headlineContent = { Text("Library") },
            supportingContent = { Text("portal.ascensionkirk.com/bahnsen") },
        )
        if (container.appUpdater.supported) {
            SettingsUpdateSection(container.appUpdater)
        }
        Text(
            "Audio is resolved through GET /playback so lectures served as MP3 or HLS both play. " +
                "Progress, completion, and transcripts are stored on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
internal fun SettingsUpdateSection(updater: AppUpdater, modifier: Modifier = Modifier) {
    val updateState by updater.state.collectAsStateWithLifecycle(UpdateUiState.Idle)
    val scope = rememberCoroutineScope()
    val busy = updateState is UpdateUiState.Checking ||
        updateState is UpdateUiState.Downloading ||
        updateState is UpdateUiState.Verifying

    Column(modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text("In-app updates") },
            supportingContent = { Text(settingsUpdateStatus(updateState)) },
        )
        Button(
            onClick = { scope.launch { updater.check(force = true) } },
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
                    onClick = { scope.launch { updater.download() } },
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
