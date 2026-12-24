package com.bahnseninstitute.android.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bahnseninstitute.android.AppContainer
import com.bahnseninstitute.android.data.remote.SearchHit
import com.bahnseninstitute.android.data.remote.SearchResults
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    container: AppContainer,
    onOpenSeries: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf(SearchResults(emptyList(), emptyList())) }
    var suggestions by remember { mutableStateOf(SearchResults(emptyList(), emptyList())) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var suggestJob by remember { mutableStateOf<Job?>(null) }

    fun runSearch(value: String) {
        scope.launch {
            loading = true
            error = null
            searched = true
            container.searchRepository.search(value)
                .onSuccess { results = it }
                .onFailure { error = it.message }
            loading = false
        }
    }

    LaunchedEffect(query) {
        suggestJob?.cancel()
        if (query.length < 2) {
            suggestions = SearchResults(emptyList(), emptyList())
            return@LaunchedEffect
        }
        suggestJob = scope.launch {
            delay(280)
            container.searchRepository.suggest(query).onSuccess { suggestions = it }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Search") })
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true,
            placeholder = { Text("Search lectures and series") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
        )
        if (loading) {
            CircularProgressIndicator(Modifier.padding(16.dp))
        }
        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            val showSuggestions = !searched && (suggestions.series.isNotEmpty() || suggestions.lessons.isNotEmpty())
            if (showSuggestions) {
                item { Section("Suggestions") }
                items(suggestions.series) { hit ->
                    SeriesHit(hit, onOpenSeries)
                }
                items(suggestions.lessons) { hit ->
                    LessonHit(hit, container)
                }
            }
            if (searched) {
                if (results.series.isNotEmpty()) {
                    item { Section("Series") }
                    items(results.series) { SeriesHit(it, onOpenSeries) }
                }
                if (results.lessons.isNotEmpty()) {
                    item { Section("Lectures") }
                    items(results.lessons, key = { it.mp3Path ?: it.title }) { LessonHit(it, container) }
                }
                if (results.series.isEmpty() && results.lessons.isEmpty() && !loading) {
                    item {
                        Text("No results", modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

@Composable
private fun SeriesHit(hit: SearchHit, onOpenSeries: (String) -> Unit) {
    val name = hit.seriesName ?: hit.title
    Column(Modifier.fillMaxWidth().clickable { onOpenSeries(name) }.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(hit.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val count = hit.lessonCount
        if (count != null) {
            Text("$count lectures", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LessonHit(hit: SearchHit, container: AppContainer) {
    Column(
        Modifier.fillMaxWidth().clickable {
            val path = hit.mp3Path ?: return@clickable
            container.playerController.playLesson(
                mp3Path = path,
                title = hit.title,
                seriesName = hit.seriesName.orEmpty(),
                bibleText = hit.bibleText,
            )
        }.padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(hit.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            listOfNotNull(hit.seriesName, hit.bibleText).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
