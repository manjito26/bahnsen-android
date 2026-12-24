package com.bahnseninstitute.android.ui.series

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.AppContainer
import com.bahnseninstitute.android.data.local.LessonWithProgress
import com.bahnseninstitute.android.data.local.SeriesEntity

private enum class SeriesSort { Name, Lessons }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesBrowserScreen(
    container: AppContainer,
    onOpenSeries: (String) -> Unit,
) {
    val all by container.catalogRepository.observeSeries().collectAsStateWithLifecycle(emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(SeriesSort.Name) }
    var expanded by rememberSaveable { mutableStateOf(setOf<String>()) }

    val parents = all.filter { it.parentName == null }
    val children = all.filter { it.parentName != null }.groupBy { it.parentName }
    val filtered = parents.filter { it.name.contains(query, ignoreCase = true) }.let { list ->
        when (sort) {
            SeriesSort.Name -> list.sortedBy { it.name.lowercase() }
            SeriesSort.Lessons -> list.sortedByDescending { it.lessonCount }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Series") })
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true,
            placeholder = { Text("Filter series") },
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = sort == SeriesSort.Name, onClick = { sort = SeriesSort.Name }, label = { Text("A–Z") })
            FilterChip(selected = sort == SeriesSort.Lessons, onClick = { sort = SeriesSort.Lessons }, label = { Text("Lesson count") })
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(filtered, key = { it.name }) { series ->
                val kids = children[series.name].orEmpty()
                SeriesListRow(
                    series = series,
                    hasChildren = kids.isNotEmpty(),
                    expanded = series.name in expanded,
                    onClick = {
                        if (kids.isNotEmpty()) {
                            expanded = if (series.name in expanded) expanded - series.name else expanded + series.name
                        } else {
                            onOpenSeries(series.name)
                        }
                    },
                    onOpen = { onOpenSeries(series.name) },
                )
                if (series.name in expanded) {
                    kids.forEach { child ->
                        SeriesListRow(
                            series = child,
                            indented = true,
                            onClick = { onOpenSeries(child.name) },
                            onOpen = { onOpenSeries(child.name) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesListRow(
    series: SeriesEntity,
    hasChildren: Boolean = false,
    expanded: Boolean = false,
    indented: Boolean = false,
    onClick: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = if (indented) 32.dp else 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
            Text(series.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "${series.lessonCount} lecture${if (series.lessonCount == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (hasChildren) {
            Icon(Icons.Outlined.ExpandMore, contentDescription = if (expanded) "Collapse" else "Expand")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesDetailScreen(
    seriesName: String,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenChild: (String) -> Unit,
) {
    val lessons by container.catalogRepository.observeLessons(seriesName).collectAsStateWithLifecycle(emptyList())
    val allSeries by container.catalogRepository.observeSeries().collectAsStateWithLifecycle(emptyList())
    val children = allSeries.filter { it.parentName == seriesName }.sortedBy { it.childIndex ?: 0 }
    val series = allSeries.firstOrNull { it.name == seriesName }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(seriesName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
            },
        )
        Text(
            "${series?.lessonCount ?: lessons.size} lectures",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (children.isNotEmpty()) {
                items(children, key = { "c-${it.name}" }) { child ->
                    SeriesListRow(child, onClick = { onOpenChild(child.name) }, onOpen = { onOpenChild(child.name) })
                }
            }
            items(lessons, key = { it.mp3Path }) { lesson ->
                LessonRow(lesson) {
                    val entity = com.bahnseninstitute.android.data.local.LessonEntity(
                        mp3Path = lesson.mp3Path,
                        seriesName = lesson.seriesName,
                        indexInSeries = lesson.indexInSeries,
                        title = lesson.title,
                        saTitle = lesson.saTitle,
                        bibleText = lesson.bibleText,
                        sermonPage = lesson.sermonPage,
                    )
                    container.playerController.playLesson(entity)
                }
            }
        }
    }
}

@Composable
private fun LessonRow(lesson: LessonWithProgress, onPlay: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                lesson.displayTitle,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (lesson.completed == true) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = "Completed", tint = MaterialTheme.colorScheme.primary)
            }
        }
        val bible = lesson.bibleText
        if (!bible.isNullOrBlank()) {
            Text(bible, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        if (lesson.inProgress) {
            LinearProgressIndicator(progress = { lesson.progressFraction }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        }
    }
}
