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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.bahnseninstitute.android.player.NowPlaying
import com.bahnseninstitute.android.ui.settings.SettingsScreen
import com.bahnseninstitute.android.ui.theme.DmSansFamily
import com.bahnseninstitute.android.ui.theme.LiterataFamily
import com.bahnseninstitute.android.ui.theme.Portal
import com.bahnseninstitute.android.ui.update.UpdateBanner
import com.bahnseninstitute.android.ui.util.HighlightHtml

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
    val openedLessons by vm.lessonsFor(ui.openedSeries).collectAsStateWithLifecycle()

    if (expandStage && !ui.stageExpanded) {
        vm.setStageExpanded(true)
        onExpandConsumed()
    }

    LibraryContent(
        ui = ui,
        series = series,
        history = history,
        nowPlaying = nowPlaying,
        openedLessons = openedLessons,
        actions = libraryActionsFrom(vm),
        updaterSlot = { UpdateBanner(vm.container.appUpdater) },
        settingsSheet = {
            if (ui.settingsOpen) {
                ModalBottomSheet(
                    onDismissRequest = { vm.setSettingsOpen(false) },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                ) {
                    SettingsScreen(
                        container = vm.container,
                        modifier = Modifier
                            .testTag(LibraryTags.SETTINGS_SHEET)
                            .navigationBarsPadding()
                            .imePadding(),
                    )
                }
            }
        },
        booksSheet = {
            if (ui.booksOpen) {
                ModalBottomSheet(
                    onDismissRequest = { vm.setBooksOpen(false) },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                ) {
                    BooksSheet(
                        ui = ui,
                        actions = libraryActionsFrom(vm),
                        modifier = Modifier.navigationBarsPadding().imePadding(),
                    )
                }
            }
        },
    )
}

@Composable
fun LibraryContent(
    ui: LibraryUiState,
    series: List<SeriesEntity>,
    history: List<ContinueItem>,
    nowPlaying: NowPlaying,
    openedLessons: List<LessonWithProgress>,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
    updaterSlot: @Composable () -> Unit = {},
    settingsSheet: @Composable () -> Unit = {},
    booksSheet: @Composable () -> Unit = {},
) {
    val paper = Brush.verticalGradient(listOf(Portal.PaperTop, Portal.Paper, Portal.PaperBottom))
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(paper)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag(LibraryTags.ROOT),
    ) {
        val availableWidth = maxWidth
        val compact = availableWidth < PortalBreakpoints.CompactSearch
        val wide = availableWidth >= PortalBreakpoints.WideSplit
        val splitColumns = ui.viewMode == LibraryViewMode.Split && wide
        val showFullStage = nowPlaying.hasMedia && (ui.stageExpanded || ui.viewMode == LibraryViewMode.Split)
        val showMiniDock = nowPlaying.hasMedia && !showFullStage

        Column(Modifier.fillMaxSize()) {
            TopBar(ui, actions, compactHeader = availableWidth < PortalBreakpoints.NarrowHeader)
            updaterSlot()
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .weight(1f),
            ) {
                SearchCard(ui, actions, compact)
                Spacer(Modifier.height(12.dp))
                if (splitColumns) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(0.42f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (history.isNotEmpty()) ContinueCard(history, nowPlaying.mp3Path, actions)
                            IndexCard(ui, series, openedLessons, nowPlaying.mp3Path, actions, Modifier.weight(1f))
                        }
                        StagePanel(
                            nowPlaying = nowPlaying,
                            ui = ui,
                            actions = actions,
                            modifier = Modifier.weight(0.58f).fillMaxHeight(),
                        )
                    }
                } else {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (history.isNotEmpty()) ContinueCard(history, nowPlaying.mp3Path, actions)
                        IndexCard(
                            ui,
                            series,
                            openedLessons,
                            nowPlaying.mp3Path,
                            actions,
                            Modifier
                                .weight(if (showFullStage) 0.38f else 1f)
                                .heightIn(min = 160.dp)
                                .fillMaxWidth(),
                        )
                        if (showFullStage) {
                            StagePanel(
                                nowPlaying = nowPlaying,
                                ui = ui,
                                actions = actions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.62f)
                                    .heightIn(min = 280.dp),
                            )
                        }
                    }
                }
            }
            if (showMiniDock) {
                MiniPlayerDock(nowPlaying, actions)
            }
        }
    }
    settingsSheet()
    booksSheet()
}

@Composable
private fun TopBar(ui: LibraryUiState, actions: LibraryActions, compactHeader: Boolean) {
    val showingIndex = !ui.searched && ui.openedSeries == null
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(Portal.Paper.copy(alpha = 0.92f))
            .padding(horizontal = 12.dp)
            .testTag(LibraryTags.HEADER),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painterResource(R.drawable.bahnsen_logo),
                contentDescription = "The Bahnsen Institute",
                modifier = Modifier.size(width = 32.dp, height = 34.dp).clip(RoundedCornerShape(4.dp)),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Bahnsen Library",
                fontFamily = LiterataFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compactHeader) 17.sp else 20.sp,
                color = Portal.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).testTag(LibraryTags.HEADER_TITLE),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "V5.1",
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                color = Portal.Muted,
                maxLines = 1,
                modifier = Modifier.testTag(LibraryTags.HEADER_VERSION),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ViewToggle(
                label = "List",
                pressed = showingIndex,
                onClick = actions.onShowIndex,
                compact = compactHeader,
                testTag = LibraryTags.HEADER_LIST,
            )
            ViewToggle(
                label = if (compactHeader) "Split" else "Split View",
                pressed = ui.viewMode == LibraryViewMode.Split,
                onClick = actions.onToggleViewMode,
                compact = compactHeader,
                testTag = LibraryTags.HEADER_SPLIT,
            )
            CompactCircleButton(
                onClick = actions.onToggleSaLinks,
                pressed = ui.saLinks,
                testTag = LibraryTags.HEADER_SA,
                contentDescription = if (ui.saLinks) "Hide SermonAudio links" else "Show SermonAudio links",
            ) {
                Image(
                    painterResource(R.drawable.ic_sermonaudio),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
            CompactCircleButton(
                onClick = actions.onOpenSettings,
                testTag = LibraryTags.HEADER_SETTINGS,
                contentDescription = "Settings",
            ) {
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = Portal.InkSoft,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchCard(ui: LibraryUiState, actions: LibraryActions, compact: Boolean) {
    PanelCard(Modifier.fillMaxWidth().testTag(LibraryTags.SEARCH_CARD)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Search · Listen · Read",
                fontFamily = LiterataFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                color = Portal.Ink,
            )
            Spacer(Modifier.height(10.dp))
            val field = @Composable {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            1.dp,
                            if (ui.query.isNotEmpty()) Portal.Crimson.copy(alpha = 0.35f) else Portal.Line,
                            RoundedCornerShape(10.dp),
                        )
                        .background(Color.White)
                        .padding(horizontal = 14.dp)
                        .testTag(LibraryTags.SEARCH_INPUT),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (ui.query.isEmpty()) {
                        Text(
                            "Try a phrase from a sermon…",
                            color = Portal.Muted,
                            fontFamily = DmSansFamily,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = ui.query,
                        onValueChange = actions.onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(color = Portal.Ink, fontFamily = DmSansFamily, fontSize = 15.sp),
                        cursorBrush = SolidColor(Portal.Crimson),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { actions.onSearch() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            val searchBtn = @Composable { mod: Modifier ->
                PortalButton(
                    "Search",
                    actions.onSearch,
                    modifier = mod,
                    minWidth = 96.dp,
                    height = 44.dp,
                    radius = 10.dp,
                    testTag = LibraryTags.SEARCH_SUBMIT,
                )
            }
            val clearBtn = @Composable { mod: Modifier ->
                PortalButton(
                    "CLEAR",
                    actions.onClearSearch,
                    modifier = mod,
                    background = Color.White,
                    contentColor = Portal.Ink,
                    border = Portal.ToggleBorder,
                    radius = 999.dp,
                    height = 44.dp,
                    testTag = LibraryTags.SEARCH_CLEAR,
                )
            }
            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    field()
                    searchBtn(Modifier.fillMaxWidth())
                    clearBtn(Modifier.fillMaxWidth())
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { field() }
                    searchBtn(Modifier)
                    clearBtn(Modifier)
                }
            }
            if (!ui.searchError.isNullOrBlank()) {
                Text(
                    ui.searchError,
                    color = Portal.Crimson,
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val suggestions = ui.suggestions
            if (!ui.searched && !suggestions.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                SuggestList(suggestions, actions)
            }
        }
    }
}

@Composable
private fun SuggestList(results: com.bahnseninstitute.android.data.remote.SearchResults, actions: LibraryActions) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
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
                    actions.onOpenSeries(hit.seriesName ?: hit.title)
                    actions.onQueryChange(hit.title)
                }
            }
        }
        if (results.lessons.isNotEmpty()) {
            header("Lessons")
            results.lessons.take(8).forEach { hit ->
                SuggestRow(hit.title, hit.seriesName) {
                    actions.play(hit.mp3Path.orEmpty(), hit.title, hit.seriesName.orEmpty(), hit.bibleText, hit.sermonPage)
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
        Text(
            title,
            fontFamily = DmSansFamily,
            fontSize = 14.sp,
            color = Portal.Ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!meta.isNullOrBlank()) {
            Text(meta, fontFamily = DmSansFamily, fontSize = 11.sp, color = Portal.Muted, modifier = Modifier.padding(start = 8.dp), maxLines = 1)
        }
    }
}

@Composable
private fun ContinueCard(items: List<ContinueItem>, playingPath: String, actions: LibraryActions) {
    PanelCard(Modifier.fillMaxWidth().testTag(LibraryTags.CONTINUE_CARD)) {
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
                        modifier = Modifier
                            .testTag(LibraryTags.CONTINUE_CLEAR)
                            .clickable(onClick = actions.onClearContinue)
                            .padding(4.dp),
                    )
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = ContinueMaxHeight)
                    .verticalScroll(rememberScrollState()),
            ) {
                items.forEach { item ->
                    ContinueRow(item, item.mp3Path == playingPath, actions)
                }
            }
        }
    }
}

private val ContinueMaxHeight: Dp = 220.dp

@Composable
private fun ContinueRow(item: ContinueItem, active: Boolean, actions: LibraryActions) {
    val clock = buildString {
        append(ListenHistory.formatClockMs(item.positionMs))
        if (item.durationMs > 0) {
            append(" / ")
            append(ListenHistory.formatClockMs(item.durationMs))
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (active) Portal.CrimsonSoft else Color.Transparent)
            .testTag(LibraryTags.CONTINUE_ROW)
            .clickable {
                actions.play(item.mp3Path, item.displayTitle, item.seriesName, item.bibleText, startAtMs = item.positionMs)
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                item.displayTitle,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = Portal.Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.seriesName,
                fontFamily = DmSansFamily,
                fontSize = 12.sp,
                color = Portal.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            clock,
            color = Portal.Crimson,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
        )
        Text(
            "×",
            color = Portal.Muted,
            fontSize = 18.sp,
            modifier = Modifier
                .testTag(LibraryTags.CONTINUE_REMOVE)
                .size(28.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable { actions.onRemoveContinue(item.mp3Path) }
                .padding(4.dp),
        )
    }
}

@Composable
private fun IndexCard(
    ui: LibraryUiState,
    series: List<SeriesEntity>,
    openedLessons: List<LessonWithProgress>,
    playingPath: String,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
) {
    val parents = remember(series) { series.filter { it.parentName == null } }
    val children = remember(series) { series.filter { it.parentName != null }.groupBy { it.parentName } }
    val lessonCount = parents.sumOf { it.lessonCount }
    PanelCard(modifier.fillMaxWidth().testTag(LibraryTags.INDEX_CARD)) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        if (ui.searched) "Matches" else if (ui.openedSeries != null) ui.openedSeries else "Index",
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 180.dp),
                    )
                    if (ui.openedSeries != null && !ui.searched) {
                        Text(
                            "  ← Series",
                            color = Portal.Crimson,
                            fontFamily = DmSansFamily,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .testTag(LibraryTags.INDEX_BACK)
                                .clickable(onClick = actions.onBackToIndex)
                                .padding(start = 8.dp),
                        )
                    }
                }
                val countLabel = when {
                    ui.searched -> ui.results.summaryLine()
                    ui.openedSeries != null -> {
                        val childCount = children[ui.openedSeries].orEmpty().size
                        if (childCount > 0) "$childCount series" else {
                            val n = series.firstOrNull { it.name == ui.openedSeries }?.lessonCount ?: openedLessons.size
                            "$n lessons"
                        }
                    }
                    else -> "${parents.size} series · $lessonCount lessons"
                }
                Text(countLabel, fontFamily = DmSansFamily, fontSize = 12.sp, color = Portal.Muted, maxLines = 1)
            }
            if (ui.searching) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Portal.Crimson, modifier = Modifier.size(28.dp))
                }
            }
            LazyColumn(Modifier.fillMaxSize()) {
                if (ui.searched) {
                    searchResults(ui, playingPath, actions)
                } else if (ui.openedSeries != null) {
                    val kids = children[ui.openedSeries].orEmpty()
                    if (kids.isNotEmpty()) {
                        items(kids, key = { it.name }) { child ->
                            SeriesIndexRow(child, actions, ui.openedSeries == child.name)
                        }
                    } else {
                        itemsIndexed(openedLessons, key = { _, item -> item.mp3Path }) { _, lesson ->
                            LessonIndexRow(lesson, playingPath, ui.saLinks, actions)
                        }
                    }
                } else {
                    items(parents, key = { it.name }) { item ->
                        SeriesIndexRow(item, actions, false)
                    }
                    item {
                        Text(
                            "Books",
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(LibraryTags.INDEX_BOOKS)
                                .clickable(onClick = actions.onOpenBooks)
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
    actions: LibraryActions,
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
                onClick = { actions.onOpenSeries(hit.seriesName ?: hit.title) },
                titleContent = {
                    Text(
                        HighlightHtml.toAnnotated(hit.highlightHtml, hit.title),
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
    if (results.lessons.isNotEmpty()) {
        section("Lessons")
        items(results.lessons, key = { "l-${it.mp3Path}" }) { hit ->
            SearchLessonRow(hit, playingPath, ui.saLinks, actions)
        }
    }
    if (results.books.isNotEmpty()) {
        section("Books")
        items(results.books, key = { "b-${it.bookId ?: it.title}" }) { hit ->
            ResultRow(hit.title, hit.seriesName ?: hit.bibleText, false, { actions.onOpenBooks() })
        }
    }
    results.keywords.groupBy { it.seriesName.orEmpty() }.forEach { (seriesName, hits) ->
        section(seriesName.ifBlank { "Keywords" })
        items(hits, key = { "k-${it.mp3Path}-${it.timestampSec}" }) { hit ->
            KeywordRow(hit, playingPath, actions)
        }
    }
}

@Composable
private fun SeriesIndexRow(item: SeriesEntity, actions: LibraryActions, active: Boolean) {
    ResultRow(
        title = item.name,
        subtitle = "${item.lessonCount} lessons",
        active = active,
        onClick = { actions.onOpenSeries(item.name) },
        modifier = Modifier.testTag(LibraryTags.INDEX_SERIES),
        compact = true,
    )
}

@Composable
private fun LessonIndexRow(lesson: LessonWithProgress, playingPath: String, saLinks: Boolean, actions: LibraryActions) {
    val context = LocalContext.current
    ResultRow(
        title = lesson.displayTitle,
        subtitle = lesson.seriesName,
        active = lesson.mp3Path == playingPath,
        onClick = {
            actions.play(lesson.mp3Path, lesson.displayTitle, lesson.seriesName, lesson.bibleText, lesson.sermonPage, preferRead = true)
        },
        modifier = Modifier.testTag(LibraryTags.INDEX_LESSON),
        compact = true,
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
                PortalButton(
                    "Play",
                    {
                        actions.play(lesson.mp3Path, lesson.displayTitle, lesson.seriesName, lesson.bibleText, lesson.sermonPage)
                    },
                    background = Portal.Ink,
                    height = 32.dp,
                    radius = 8.dp,
                    fontSize = 12.sp,
                )
            }
        },
    )
}

@Composable
private fun SearchLessonRow(hit: SearchHit, playingPath: String, saLinks: Boolean, actions: LibraryActions) {
    val context = LocalContext.current
    ResultRow(
        title = "",
        subtitle = listOfNotNull(hit.seriesName, hit.bibleText).joinToString(" · ").ifBlank { null },
        active = hit.mp3Path == playingPath,
        onClick = {
            actions.play(hit.mp3Path.orEmpty(), hit.title, hit.seriesName.orEmpty(), hit.bibleText, hit.sermonPage, preferRead = true)
        },
        titleContent = {
            Text(
                HighlightHtml.toAnnotated(hit.highlightHtml, hit.title),
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        compact = true,
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (saLinks && !hit.sermonPage.isNullOrBlank()) {
                    Text(
                        "SA",
                        color = Portal.Crimson,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hit.sermonPage)))
                        },
                    )
                }
                PortalButton(
                    "Play",
                    {
                        actions.play(hit.mp3Path.orEmpty(), hit.title, hit.seriesName.orEmpty(), hit.bibleText, hit.sermonPage)
                    },
                    background = Portal.Ink,
                    height = 32.dp,
                    radius = 8.dp,
                    fontSize = 12.sp,
                )
            }
        },
    )
}

@Composable
private fun KeywordRow(hit: SearchHit, playingPath: String, actions: LibraryActions) {
    val startMs = ((hit.timestampSec ?: 0.0) * 1000).toLong()
    ResultRow(
        title = "",
        subtitle = hit.seriesName,
        active = hit.mp3Path == playingPath,
        onClick = {
            actions.play(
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
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        },
        compact = true,
    )
}

@Composable
internal fun BooksSheet(ui: LibraryUiState, actions: LibraryActions, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(16.dp)) {
        Text("Bahnsen Books", fontFamily = LiterataFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
        Text(
            "Experimental study texts from the portal /books API.",
            color = Portal.Muted,
            fontFamily = DmSansFamily,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        ui.books.forEach { book ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { actions.onOpenBookChapter(book.id, 1, book.title) }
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
