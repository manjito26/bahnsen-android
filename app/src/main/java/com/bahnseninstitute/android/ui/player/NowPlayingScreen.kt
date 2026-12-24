package com.bahnseninstitute.android.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Forward30
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.AppContainer
import com.bahnseninstitute.android.data.srt.SrtParser

private val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.25f, 2.5f)
private val sleepOptions = listOf(
    0L to "Off",
    15 * 60_000L to "15 min",
    30 * 60_000L to "30 min",
    45 * 60_000L to "45 min",
    60 * 60_000L to "1 hour",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenTranscript: (String) -> Unit,
) {
    val state by container.playerController.nowPlaying.collectAsStateWithLifecycle()
    var scrubbing by remember { mutableStateOf(false) }
    var scrub by remember { mutableFloatStateOf(0f) }
    var speedMenu by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }
    val duration = state.durationMs.coerceAtLeast(0)
    val position = if (scrubbing) scrub.toLong() else state.positionMs

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Now playing") },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
            },
        )
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(24.dp))
                Surface(
                    modifier = Modifier.size(220.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Column(
                        Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            state.seriesName.ifBlank { "Bahnsen Institute" },
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(state.title.ifBlank { "Nothing playing" }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (!state.bibleText.isNullOrBlank()) {
                    Text(
                        state.bibleText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            Column(Modifier.fillMaxWidth()) {
                Slider(
                    value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                    onValueChange = {
                        scrubbing = true
                        scrub = it
                    },
                    onValueChangeFinished = {
                        container.playerController.seekTo(scrub.toLong())
                        scrubbing = false
                    },
                    valueRange = 0f..(duration.takeIf { it > 0 }?.toFloat() ?: 1f),
                    enabled = duration > 0,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(SrtParser.formatTimestamp(position), style = MaterialTheme.typography.labelMedium)
                    Text(SrtParser.formatTimestamp(duration), style = MaterialTheme.typography.labelMedium)
                }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { container.playerController.seekBack() }) {
                        Icon(Icons.Outlined.Replay, contentDescription = "Back 15 seconds")
                    }
                    IconButton(onClick = { container.playerController.playPause() }, modifier = Modifier.size(84.dp)) {
                        Icon(
                            if (state.isPlaying) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(84.dp),
                        )
                    }
                    IconButton(onClick = { container.playerController.seekForward() }) {
                        Icon(Icons.Outlined.Forward30, contentDescription = "Forward 30 seconds")
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    AssistChip(
                        onClick = { speedMenu = true },
                        label = { Text("${state.speed}×") },
                    )
                    DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                        speeds.forEach { speed ->
                            DropdownMenuItem(
                                text = { Text("${speed}×") },
                                onClick = {
                                    container.playerController.setSpeed(speed)
                                    speedMenu = false
                                },
                            )
                        }
                    }
                    AssistChip(
                        onClick = { sleepMenu = true },
                        label = { Text(if (state.sleepUntilEpochMs != null) "Sleep on" else "Sleep") },
                        leadingIcon = { Icon(Icons.Outlined.Timer, contentDescription = null) },
                    )
                    DropdownMenu(expanded = sleepMenu, onDismissRequest = { sleepMenu = false }) {
                        sleepOptions.forEach { (ms, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    container.playerController.setSleepTimer(ms)
                                    sleepMenu = false
                                },
                            )
                        }
                    }
                    AssistChip(
                        onClick = { if (state.mp3Path.isNotBlank()) onOpenTranscript(state.mp3Path) },
                        enabled = state.mp3Path.isNotBlank(),
                        label = { Text("Transcript") },
                        leadingIcon = { Icon(Icons.Outlined.Subtitles, contentDescription = null) },
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
