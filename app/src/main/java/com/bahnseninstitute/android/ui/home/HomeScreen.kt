package com.bahnseninstitute.android.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.AppContainer
import com.bahnseninstitute.android.data.local.ContinueItem
import com.bahnseninstitute.android.data.local.SeriesEntity
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenSeries: (String) -> Unit,
    onOpenNowPlaying: () -> Unit,
) {
    val continueItems by container.progressRepository.observeContinue().collectAsStateWithLifecycle(emptyList())
    val recent by container.progressRepository.observeRecent().collectAsStateWithLifecycle(emptyList())
    val series by container.catalogRepository.observeSeries().collectAsStateWithLifecycle(emptyList())
    val refreshing by container.catalogRepository.isRefreshing.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val topSeries = series.filter { it.parentName == null }.sortedByDescending { it.lessonCount }.take(12)

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { scope.launch { container.catalogRepository.refresh(force = true) } },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                TopAppBar(title = { Text("Bahnsen Institute") })
                Text(
                    "Lectures, debates, and courses by Greg L. Bahnsen",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(12.dp))
            }
            if (continueItems.isNotEmpty()) {
                item {
                    SectionTitle("Continue listening")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(continueItems, key = { it.mp3Path }) { item ->
                            ContinueCard(item) {
                                container.playerController.playLesson(
                                    mp3Path = item.mp3Path,
                                    title = item.displayTitle,
                                    seriesName = item.seriesName,
                                    bibleText = item.bibleText,
                                )
                                onOpenNowPlaying()
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            if (recent.isNotEmpty()) {
                item { SectionTitle("Recently played") }
                items(recent.take(8), key = { "r-${it.mp3Path}" }) { item ->
                    RecentRow(item) {
                        container.playerController.playLesson(
                            mp3Path = item.mp3Path,
                            title = item.displayTitle,
                            seriesName = item.seriesName,
                            bibleText = item.bibleText,
                        )
                    }
                }
            }
            item { SectionTitle("Browse series") }
            items(topSeries, key = { it.name }) { item ->
                SeriesRow(item, onOpenSeries)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun ContinueCard(item: ContinueItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(280.dp).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp).fillMaxWidth()) {
            Text(item.seriesName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.displayTitle, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            val fraction = if (item.durationMs > 0) (item.positionMs.toFloat() / item.durationMs).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun RecentRow(item: ContinueItem, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(item.displayTitle, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(item.seriesName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SeriesRow(item: SeriesEntity, onOpenSeries: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onOpenSeries(item.name) }.padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(item.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 2)
        Text("${item.lessonCount}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
