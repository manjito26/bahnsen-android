package com.bahnseninstitute.android.ui.transcript

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.AppContainer
import com.bahnseninstitute.android.data.srt.SrtCue
import com.bahnseninstitute.android.data.srt.SrtParser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranscriptScreen(
    mp3Path: String,
    container: AppContainer,
    onBack: () -> Unit,
) {
    val nowPlaying by container.playerController.nowPlaying.collectAsStateWithLifecycle()
    var cues by remember { mutableStateOf<List<SrtCue>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableIntStateOf(-1) }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val title = nowPlaying.title.ifBlank { mp3Path.substringAfterLast('/') }

    LaunchedEffect(mp3Path) {
        container.transcriptRepository.cuesFor(mp3Path)
            .onSuccess { cues = it }
            .onFailure { error = it.message }
    }

    val active = SrtParser.activeIndex(cues, nowPlaying.positionMs)
    val filtered = if (query.isBlank()) cues else cues.filter { it.contains(query) }

    LaunchedEffect(active, query) {
        if (query.isBlank() && active >= 0) {
            runCatching { listState.animateScrollToItem(active.coerceAtMost(cues.lastIndex.coerceAtLeast(0))) }
        }
    }

    fun quoteFor(cue: SrtCue): String {
        val stamp = SrtParser.formatTimestamp(cue.startMs)
        return "“${cue.text}”\n— Greg L. Bahnsen, $title @$stamp"
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Transcript", maxLines = 1) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
            },
            actions = {
                val cue = cues.getOrNull(selected).takeIf { selected >= 0 } ?: cues.getOrNull(active)
                if (cue != null) {
                    IconButton(onClick = { clipboard.setText(AnnotatedString(quoteFor(cue))) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy quote")
                    }
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, quoteFor(cue))
                        }
                        context.startActivity(Intent.createChooser(send, "Share quote"))
                    }) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share quote")
                    }
                }
            },
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            singleLine = true,
            placeholder = { Text("Search in transcript") },
        )
        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
        } else if (cues.isEmpty()) {
            Text("No transcript is available for this lecture.", modifier = Modifier.padding(16.dp))
        } else {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                itemsIndexed(filtered, key = { _, cue -> "${cue.index}-${cue.startMs}" }) { _, cue ->
                    val originalIndex = cues.indexOf(cue)
                    val isActive = originalIndex == active
                    val isSelected = originalIndex == selected
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                when {
                                    isActive -> MaterialTheme.colorScheme.primaryContainer
                                    isSelected -> MaterialTheme.colorScheme.surfaceVariant
                                    else -> MaterialTheme.colorScheme.background
                                },
                            )
                            .clickable {
                                selected = originalIndex
                                container.playerController.seekTo(cue.startMs)
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            SrtParser.formatTimestamp(cue.startMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(cue.text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
