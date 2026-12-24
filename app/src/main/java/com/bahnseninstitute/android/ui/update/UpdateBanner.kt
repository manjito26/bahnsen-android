package com.bahnseninstitute.android.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.data.update.AppUpdater
import com.bahnseninstitute.android.data.update.UpdateUiState
import kotlinx.coroutines.launch

@Composable
fun UpdateBanner(updater: AppUpdater) {
    if (!updater.supported) return
    val state by updater.state.collectAsStateWithLifecycle(UpdateUiState.Idle)
    val scope = rememberCoroutineScope()
    when (val s = state) {
        is UpdateUiState.Available -> Banner(s.release.versionName, s.release.releaseNotes) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { updater.skip() }) { Text("Skip") }
                TextButton(onClick = { updater.later() }) { Text("Later") }
                Button(onClick = { scope.launch { updater.download() } }) { Text("Update") }
            }
        }
        is UpdateUiState.Downloading -> Banner("Downloading ${s.release.versionName}", null) {
            val total = s.total
            if (total > 0) {
                LinearProgressIndicator(
                    progress = { (s.downloaded.toFloat() / total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }
        is UpdateUiState.ReadyToInstall -> Banner("Ready to install ${s.release.versionName}", s.release.releaseNotes) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { updater.later() }) { Text("Later") }
                Button(onClick = { updater.install() }) { Text("Install") }
            }
        }
        is UpdateUiState.NeedsInstallPermission -> Banner(
            "Allow installing updates",
            "Android needs permission to install APKs from this app.",
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { updater.later() }) { Text("Later") }
                Button(onClick = { updater.install() }) { Text("Open settings") }
            }
        }
        is UpdateUiState.Error -> Banner("Update error", s.message) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { updater.dismissMessage() }) { Text("Dismiss") }
            }
        }
        UpdateUiState.UpToDate -> Banner("You're up to date", null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { updater.dismissMessage() }) { Text("OK") }
            }
        }
        else -> Unit
    }
}

@Composable
private fun Banner(title: String, notes: String?, actions: @Composable () -> Unit) {
    Surface(tonalElevation = 2.dp, color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (!notes.isNullOrBlank()) {
                Text(notes, style = MaterialTheme.typography.bodySmall, maxLines = 6)
            }
            actions()
        }
    }
}
