package com.bahnseninstitute.android.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.AppContainer
import com.bahnseninstitute.android.BuildConfig
import com.bahnseninstitute.android.data.update.UpdateUiState
import com.bahnseninstitute.android.ui.library.LibraryTags
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, modifier: Modifier = Modifier) {
    val updateState by container.appUpdater.state.collectAsStateWithLifecycle(UpdateUiState.Idle)
    val scope = rememberCoroutineScope()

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
            ListItem(
                headlineContent = { Text("In-app updates") },
                supportingContent = {
                    Text(
                        when (val s = updateState) {
                            UpdateUiState.Checking -> "Checking…"
                            UpdateUiState.UpToDate -> "You are up to date"
                            is UpdateUiState.Available -> "Version ${s.release.versionName} is available"
                            is UpdateUiState.Downloading -> "Downloading…"
                            is UpdateUiState.ReadyToInstall -> "Ready to install ${s.release.versionName}"
                            is UpdateUiState.NeedsInstallPermission -> "Allow installing unknown apps to continue"
                            is UpdateUiState.Error -> s.message
                            else -> "Checks GitHub Releases at most once every 12 hours"
                        },
                    )
                },
            )
            Button(
                onClick = { scope.launch { container.appUpdater.check(force = true) } },
                enabled = updateState !is UpdateUiState.Checking && updateState !is UpdateUiState.Downloading,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag(LibraryTags.SETTINGS_CHECK),
            ) {
                Text("Check for updates")
            }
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
