package com.bahnseninstitute.android.ui.library

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bahnseninstitute.android.R
import com.bahnseninstitute.android.data.listen.ListenHistory
import com.bahnseninstitute.android.data.local.ContinueItem
import com.bahnseninstitute.android.data.local.LessonWithProgress
import com.bahnseninstitute.android.data.local.SeriesEntity
import com.bahnseninstitute.android.data.remote.SearchHit
import com.bahnseninstitute.android.ui.settings.SettingsScreen
import com.bahnseninstitute.android.ui.theme.DmSansFamily
import com.bahnseninstitute.android.ui.theme.LiterataFamily
import com.bahnseninstitute.android.ui.theme.Portal
import com.bahnseninstitute.android.ui.update.UpdateBanner
import com.bahnseninstitute.android.ui.util.HighlightHtml
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    expandStage: Boolean,
    onExpandConsumed: () -> Unit,
    vm: LibraryViewModel = viewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val series by vm.series.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val nowPlaying by vm.nowPlaying.collectAsStateWithLifecycle()
    val context = LocalContext.current

    if (expandStage && !ui.stageExpanded) {
        vm.setStageExpanded(true)
        onExpandConsumed()
    }

    val paper = Brush.verticalGradient(listOf(Portal.PaperTop, Portal.Paper, Portal.PaperBottom))
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(paper)
            .statusBarsPadding()
            .imePadding(),
    ) {
        val wide = maxWidth >= 720.dp
        val split = ui.viewMode == LibraryViewMode.Split && wide
        Column(Modifier.fillMaxSize()) {
            TopBar(ui, vm)
            UpdateBanner(vm.container.appUpdater)
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).weight(1f)) {
                SearchCard(ui, vm)
                Spacer(Modifier.height(12.dp))
                if (split) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(0.42f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (history.isNotEmpty()) ContinueCard(history, nowPlaying.mp3Path, vm)
                            IndexCard(ui, series, nowPlaying.mp3Path, vm, Modifier.weight(1f))
                        }
                        StagePanel(nowPlaying, ui, vm, Modifier.weight(0.58f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (history.isNotEmpty()) ContinueCard(history, nowPlaying.mp3Path, vm)
                        IndexCard(ui, series, nowPlaying.mp3Path, vm, Modifier.weight(1f))
                        if (ui.viewMode == LibraryViewMode.Split || ui.stageExpanded || nowPlaying.hasMedia) {
                            StagePanel(
                                nowPlaying,
                                ui,
                                vm,
                                Modifier
                                    .fillMaxWidth()
                                    .height(if (ui.stageExpanded) 520.dp else 280.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (ui.settingsOpen) {
        ModalBottomSheet(
            onDismissRequest = { vm.setSettingsOpen(false) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            SettingsScreen(vm.container)
        }
    }
    if (ui.booksOpen) {
        ModalBottomSheet(
            onDismissRequest = { vm.setBooksOpen(false) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            BooksSheet(ui, vm)
        }
    }
}

@Composable
private fun TopBar(ui: LibraryUiState, vm: LibraryViewModel) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(Portal.Paper.copy(alpha = 0.92f))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painterResource(R.drawable.bahnsen_logo),
                contentDescription = "The Bahnsen Institute",
                modifier = Modifier.size(width = 36.dp, height = 38.dp).clip(RoundedCornerShape(4.dp)),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Bahnsen Library",
                fontFamily = LiterataFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = Portal.Ink,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "V5.1",
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                color = Portal.Muted,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ViewToggle("List", ui.viewMode == LibraryViewMode.List, { vm.toggleViewMode() })
            ViewToggle("Split View", ui.viewMode == LibraryViewMode.Split, { vm.toggleViewMode() })
            Box(
                Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (ui.saLinks) Portal.CrimsonSoft else Color.White)
                    .border(1.dp, if (ui.saLinks) Color(0x388B0000) else Portal.ToggleBorder, RoundedCornerShape(999.dp))
                    .clickable { vm.toggleSaLinks() }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_sermonaudio), contentDescription = "SermonAudio links", modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = { vm.setSettingsOpen(true) }) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = Portal.InkSoft)
            }
        }
    }
}

@Composable
private fun SearchCard(ui: LibraryUiState, vm: LibraryViewModel) {
    PanelCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Search · Listen · Read",
                fontFamily = LiterataFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                color = Portal.Ink,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, if (ui.query.isNotEmpty()) Portal.Crimson.copy(alpha = 0.35f) else Portal.Line, RoundedCornerShape(10.dp))
                        .background(androidx.compose.ui.graphics.Color.White)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (ui.query.isEmpty()) {
                        Text("Try a phrase from a sermon…", color = Portal.Muted, fontFamily = DmSansFamily, fontSize = 15.sp)
                    }
                    BasicTextField(
                        value = ui.query,
                        onValueChange = vm::setQuery,
                        singleLine = true,
                        textStyle = TextStyle(color = Portal.Ink, fontFamily = DmSansFamily, fontSize = 15.sp),
                        cursorBrush = SolidColor(Portal.Crimson),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { vm.search() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                PortalButton("Search", { vm.search() }, minWidth = 96.dp)
                PortalButton(
                    "CLEAR",
                    { vm.clearSearch() },
                    background = androidx.compose.ui.graphics.Color.White,
                    contentColor = Portal.Ink,
                    border = Portal.ToggleBorder,
                    radius = 999.dp,
                )
            }
            val suggestions = ui.suggestions
            if (!ui.searched && !suggestions.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                SuggestList(suggestions, vm)
            }
        }
    }
}

@Composable
private fun SuggestList(results: com.bahnseninstitute.android.data.remote.SearchResults, vm: LibraryViewModel) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(androidx.compose.ui.graphics.Color.White)
            .border(1.dp, Portal.Line, RoundedCornerShape(12.dp)),
    ) {
        @Composable
        fun header(label: String) {
            Text(
                label.uppercase(),
                modifier = Modifier.fillMaxWidth().background(Portal.SuggestHeader).padding(horizontal = 12.dp, vertical = 6.dp),
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = Portal.Muted,
            )
        }
        if (results.series.isNotEmpty()) {
            header("Series")
            results.series.take(8).forEach { hit ->
                SuggestRow(hit.title, "${hit.lessonCount ?: 0} lessons") {
                    vm.openSeries(hit.seriesName ?: hit.title)
                    vm.setQuery(hit.title)
                }
            }
        }
        if (results.lessons.isNotEmpty()) {
            header("Lessons")
            results.lessons.take(8).forEach { hit ->
                SuggestRow(hit.title, hit.seriesName) {
                    vm.playPath(hit.mp3Path.orEmpty(), hit.title, hit.seriesName.orEmpty(), hit.bibleText, hit.sermonPage)
                }
            }
        }
    }
}

@Composable
private fun SuggestRow(title: String, meta: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, fontFamily = DmSansFamily, fontSize = 14.sp, color = Portal.Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!meta.isNullOrBlank()) {
            Text(meta, fontFamily = DmSansFamily, fontSize = 11.sp, color = Portal.Muted, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun ContinueCard(items: List<ContinueItem>, playingPath: String, vm: LibraryViewModel) {
    val scope = rememberCoroutineScope()
    PanelCard(Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Continue Listening", fontFamily = DmSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Portal.Ink)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${items.size} lecture${if (items.size == 1) "" else "s"}",
                        fontFamily = DmSansFamily,
                        fontSize = 12.sp,
                        color = Portal.Muted,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Clear",
                        color = Portal.Muted,
                        fontFamily = DmSansFamily,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { scope.launch { vm.container.progressRepository.clear() } },
                    )
                }
            }
            items.take(6).forEach { item ->
                val active = item.mp3Path == playingPath
                ResultRow(
                    title = item.displayTitle,
                    subtitle = item.seriesName,
                    active = active,
                    onClick = {
                        vm.playPath(item.mp3Path, item.displayTitle, item.seriesName, item.bibleText, startAtMs = item.positionMs)
                    },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${ListenHistory.formatClockMs(item.positionMs)}${if (item.durationMs > 0) " / ${ListenHistory.formatClockMs(item.durationMs)}" else ""}",
                                color = Portal.Crimson,
                                fontFamily = DmSansFamily,
                                fontSize = 12.sp,
                            )
                            Text(
                                " ×",
                                color = Portal.Muted,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .clickable { scope.launch { vm.container.progressRepository.remove(item.mp3Path) } },
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun IndexCard(
    ui: LibraryUiState,
    series: List<SeriesEntity>,
    playingPath: String,
    vm: LibraryViewModel,
    modifier: Modifier = Modifier,
) {
    val parents = remember(series) { series.filter { it.parentName == null } }
    val children = remember(series) { series.filter { it.parentName != null }.groupBy { it.parentName } }
    val lessonCount = parents.sumOf { it.lessonCount }
    val openedLessons by vm.lessonsFor(ui.openedSeries).collectAsStateWithLifecycle()
    PanelCard(modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (ui.searched) "Matches" else if (ui.openedSeries != null) ui.openedSeries else "Index",
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                    if (ui.openedSeries != null && !ui.searched) {
                        Text(
                            "  ← Series",
                            color = Portal.Crimson,
                            fontFamily = DmSansFamily,
                            fontSize = 13.sp,
                            modifier = Modifier.clickable { vm.backToIndex() }.padding(start = 8.dp),
                        )
                    }
                }
                val countLabel = when {
                    ui.searched -> ui.results.summaryLine()
                    ui.openedSeries != null -> {
                        val childCount = children[ui.openedSeries].orEmpty().size
                        if (childCount > 0) "$childCount series" else {
                            val n = series.firstOrNull { it.name == ui.openedSeries }?.lessonCount ?: 0
                            "$n lessons"
                        }
                    }
                    else -> "${parents.size} series · $lessonCount lessons"
                }
                Text(countLabel, fontFamily = DmSansFamily, fontSize = 12.sp, color = Portal.Muted)
            }
            if (ui.searching) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Portal.Crimson, modifier = Modifier.size(28.dp))
                }
            }
            LazyColumn(Modifier.fillMaxSize()) {
                if (ui.searched) {
                    searchResults(ui, playingPath, vm)
                } else if (ui.openedSeries != null) {
                    val kids = children[ui.openedSeries].orEmpty()
                    if (kids.isNotEmpty()) {
                        items(kids, key = { it.name }) { child ->
                            SeriesIndexRow(child, playingPath, vm)
                        }
                    } else {
                        itemsIndexed(openedLessons, key = { _, item -> item.mp3Path }) { _, lesson ->
                            LessonIndexRow(lesson, playingPath, ui.saLinks, vm)
                        }
                    }
                } else {
                    items(parents, key = { it.name }) { item ->
                        SeriesIndexRow(item, playingPath, vm)
                    }
                    item {
                        Text(
                            "Books",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.setBooksOpen(true) }
                                .padding(16.dp),
                            fontFamily = DmSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = Portal.Crimson,
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.searchResults(
    ui: LibraryUiState,
    playingPath: String,
    vm: LibraryViewModel,
) {
    fun section(label: String) {
        item("h-$label") {
            Text(
                label.uppercase(),
                modifier = Modifier.fillMaxWidth().background(Portal.SectionHeader).padding(horizontal = 16.dp, vertical = 6.dp),
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = Portal.Muted,
            )
        }
    }
    val results = ui.results
    if (results.series.isNotEmpty()) {
        section("Series")
        items(results.series, key = { "s-${it.title}" }) { hit ->
            ResultRow(
                title = "",
                subtitle = "${hit.lessonCount ?: 0} lessons",
                active = false,
                onClick = { vm.openSeries(hit.seriesName ?: hit.title) },
                titleContent = {
                    Text(
                        HighlightHtml.toAnnotated(hit.highlightHtml, hit.title),
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                },
            )
        }
    }
    if (results.lessons.isNotEmpty()) {
        section("Lessons")
        items(results.lessons, key = { "l-${it.mp3Path}" }) { hit ->
            SearchLessonRow(hit, playingPath, ui.saLinks, vm)
        }
    }
    if (results.books.isNotEmpty()) {
        section("Books")
        items(results.books, key = { "b-${it.bookId ?: it.title}" }) { hit ->
            ResultRow(hit.title, hit.seriesName ?: hit.bibleText, false, {
                vm.setBooksOpen(true)
            })
        }
    }
    results.keywords.groupBy { it.seriesName.orEmpty() }.forEach { (seriesName, hits) ->
        section(seriesName.ifBlank { "Keywords" })
        items(hits, key = { "k-${it.mp3Path}-${it.timestampSec}" }) { hit ->
            KeywordRow(hit, playingPath, vm)
        }
    }
}

@Composable
private fun SeriesIndexRow(item: SeriesEntity, playingPath: String, vm: LibraryViewModel) {
    ResultRow(
        title = item.name,
        subtitle = "${item.lessonCount} lessons",
        active = false,
        onClick = { vm.openSeries(item.name) },
    )
}

@Composable
private fun LessonIndexRow(lesson: LessonWithProgress, playingPath: String, saLinks: Boolean, vm: LibraryViewModel) {
    val context = LocalContext.current
    ResultRow(
        title = lesson.displayTitle,
        subtitle = lesson.seriesName,
        active = lesson.mp3Path == playingPath,
        onClick = {
            vm.playPath(lesson.mp3Path, lesson.displayTitle, lesson.seriesName, lesson.bibleText, lesson.sermonPage, preferRead = true)
        },
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (saLinks && !lesson.sermonPage.isNullOrBlank()) {
                    Text(
                        "SA",
                        color = Portal.Crimson,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lesson.sermonPage)))
                        },
                    )
                }
                PortalButton("Play", {
                    vm.playPath(lesson.mp3Path, lesson.displayTitle, lesson.seriesName, lesson.bibleText, lesson.sermonPage)
                }, background = Portal.Ink, height = 32.dp, radius = 8.dp, fontSize = 12.sp)
            }
        },
    )
}

@Composable
private fun SearchLessonRow(hit: SearchHit, playingPath: String, saLinks: Boolean, vm: LibraryViewModel) {
    val context = LocalContext.current
    ResultRow(
        title = "",
        subtitle = listOfNotNull(hit.seriesName, hit.bibleText).joinToString(" · ").ifBlank { null },
        active = hit.mp3Path == playingPath,
        onClick = {
            vm.playPath(hit.mp3Path.orEmpty(), hit.title, hit.seriesName.orEmpty(), hit.bibleText, hit.sermonPage, preferRead = true)
        },
        titleContent = {
            Text(
                HighlightHtml.toAnnotated(hit.highlightHtml, hit.title),
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
            )
        },
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (saLinks && !hit.sermonPage.isNullOrBlank()) {
                    Text("SA", color = Portal.Crimson, fontSize = 11.sp, modifier = Modifier.clickable {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hit.sermonPage)))
                    })
                }
                PortalButton("Play", {
                    vm.playPath(hit.mp3Path.orEmpty(), hit.title, hit.seriesName.orEmpty(), hit.bibleText, hit.sermonPage)
                }, background = Portal.Ink, height = 32.dp, radius = 8.dp, fontSize = 12.sp)
            }
        },
    )
}

@Composable
private fun KeywordRow(hit: SearchHit, playingPath: String, vm: LibraryViewModel) {
    val startMs = ((hit.timestampSec ?: 0.0) * 1000).toLong()
    ResultRow(
        title = "",
        subtitle = hit.seriesName,
        active = hit.mp3Path == playingPath,
        onClick = {
            vm.playPath(
                hit.mp3Path.orEmpty(),
                hit.title.ifBlank { hit.seriesName.orEmpty() },
                hit.seriesName.orEmpty(),
                hit.bibleText,
                hit.sermonPage,
                startAtMs = startMs,
                highlightAtMs = startMs,
                preferRead = true,
            )
        },
        titleContent = {
            Text(
                HighlightHtml.toAnnotated(hit.highlightHtml, hit.text ?: hit.title),
                fontFamily = DmSansFamily,
                fontSize = 14.sp,
            )
        },
    )
}

@Composable
private fun BooksSheet(ui: LibraryUiState, vm: LibraryViewModel) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text("Bahnsen Books", fontFamily = LiterataFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
        Text("Experimental study texts from the portal /books API.", color = Portal.Muted, fontFamily = DmSansFamily, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
        ui.books.forEach { book ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        scope.launch {
                            vm.container.studyRepository.book(book.id).onSuccess { detail ->
                                val first = detail.chapters.firstOrNull()?.n ?: 1
                                vm.openBookChapter(book.id, first, book.title)
                            }
                        }
                    }
                    .padding(vertical = 10.dp),
            ) {
                Text(book.title, fontFamily = DmSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(
                    listOfNotNull(book.author, "${book.chapterCount} chapters").joinToString(" · "),
                    color = Portal.Muted,
                    fontSize = 12.sp,
                )
            }
        }
    }
}
