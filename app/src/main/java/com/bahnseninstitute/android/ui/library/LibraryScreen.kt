package com.bahnseninstitute.android.ui.library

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
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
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
import com.bahnseninstitute.android.data.local.OfflineMediaEntity
import com.bahnseninstitute.android.data.local.SeriesEntity
import com.bahnseninstitute.android.data.offline.formatLectureCount
import com.bahnseninstitute.android.data.remote.SearchHit
import com.bahnseninstitute.android.player.NowPlaying
import com.bahnseninstitute.android.ui.settings.SettingsScreen
import com.bahnseninstitute.android.ui.theme.ApplySystemBars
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

    if (expandStage && ui.phoneTab != PhoneTab.Player) {
        vm.setPhoneTab(PhoneTab.Player)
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
                    containerColor = Portal.Paper,
                ) {
                    Column {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(Portal.HeaderSolid)
                                .statusBarsPadding(),
                        )
                        SettingsScreen(
                            container = vm.container,
                            modifier = Modifier
                                .testTag(LibraryTags.SETTINGS_SHEET)
                                .navigationBarsPadding()
                                .imePadding(),
                        )
                    }
                }
            }
        },
        bibleSheet = {
            if (ui.bibleExpanded) {
                ModalBottomSheet(
                    onDismissRequest = { vm.setBibleExpanded(false) },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                ) {
                    BiblePassageSheet(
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
    bibleSheet: @Composable () -> Unit = {},
) {
    val paper = Brush.verticalGradient(listOf(Portal.PaperTop, Portal.PaperMid, Portal.PaperBottom))
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(paper)
            .imePadding()
            .testTag(LibraryTags.ROOT),
    ) {
        val availableWidth = maxWidth
        val wide = availableWidth >= PortalBreakpoints.WideSplit
        val splitColumns = ui.viewMode == LibraryViewMode.Split && wide
        val phoneLayout = !wide
        val showPlayerTab = phoneLayout && ui.phoneTab == PhoneTab.Player
        val showMiniDock = phoneLayout && ui.phoneTab == PhoneTab.Search && nowPlaying.hasMedia
        ApplySystemBars(lightNavigationIcons = !showPlayerTab && !showMiniDock)

        Column(Modifier.fillMaxSize()) {
            TopBar(
                ui = ui,
                actions = actions,
                phoneLayout = phoneLayout,
            )
            if (ui.networkOffline) {
                OfflineBanner(ui)
            }
            updaterSlot()
            if (showPlayerTab) {
                StagePanel(
                    nowPlaying = nowPlaying,
                    ui = ui,
                    actions = actions,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    flush = true,
                    isWide = false,
                )
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .weight(1f),
                ) {
                    if (splitColumns) {
                        SearchCard(ui, actions)
                        Spacer(Modifier.height(12.dp))
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(0.42f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (history.isNotEmpty()) ContinueCard(history, nowPlaying.mp3Path, actions)
                                IndexCard(ui, series, openedLessons, nowPlaying.mp3Path, actions, Modifier.weight(1f), nestedScroll = true)
                            }
                            StagePanel(
                                nowPlaying = nowPlaying,
                                ui = ui,
                                actions = actions,
                                modifier = Modifier.weight(0.58f).fillMaxHeight(),
                                isWide = true,
                            )
                        }
                    } else {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SearchCard(ui, actions)
                            if (history.isNotEmpty()) ContinueCard(history, nowPlaying.mp3Path, actions)
                            IndexCard(
                                ui,
                                series,
                                openedLessons,
                                nowPlaying.mp3Path,
                                actions,
                                Modifier.fillMaxWidth(),
                                nestedScroll = false,
                            )
                        }
                    }
                }
            }
            if (showMiniDock) {
                MiniPlayerDock(nowPlaying, actions, insetNav = true)
            } else if (!showPlayerTab) {
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
    settingsSheet()
    bibleSheet()
}

@Composable
private fun OfflineBanner(ui: LibraryUiState) {
    val ready = ui.offlineLectures.count { it.playable }
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF3D3530))
            .testTag(LibraryTags.OFFLINE_BANNER)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OfflinePill()
        Text(
            "${formatLectureCount(ready)} saved on this device",
            color = Color(0xFFF5EBE6),
            fontFamily = DmSansFamily,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TopBar(
    ui: LibraryUiState,
    actions: LibraryActions,
    phoneLayout: Boolean,
    modifier: Modifier = Modifier,
) {
    val showingIndex = !ui.searched && ui.openedSeries == null
    val nav: @Composable () -> Unit = {
        if (phoneLayout) {
            SearchPlayerToggle(
                selected = ui.phoneTab,
                onSelect = actions.onSelectPhoneTab,
            )
        }
        ViewToggle(
            label = if (ui.networkOffline) "Offline" else "List",
            pressed = showingIndex && (!phoneLayout || ui.phoneTab == PhoneTab.Search),
            onClick = actions.onShowIndex,
            danger = ui.networkOffline,
            compact = true,
            dark = true,
            testTag = LibraryTags.HEADER_LIST,
        )
        if (!phoneLayout) {
            ViewToggle(
                label = "Split View",
                pressed = ui.viewMode == LibraryViewMode.Split,
                onClick = actions.onToggleViewMode,
                compact = true,
                dark = true,
                testTag = LibraryTags.HEADER_SPLIT,
            )
        }
        CompactCircleButton(
            onClick = actions.onOpenSettings,
            testTag = LibraryTags.HEADER_SETTINGS,
            contentDescription = "Settings",
            containerColor = Portal.HeaderNavBg,
            borderColor = Portal.HeaderNavBorder,
        ) {
            Icon(
                Icons.Outlined.Settings,
                contentDescription = null,
                tint = Portal.HeaderNavText,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .background(Portal.HeaderSolid)
            .statusBarsPadding()
            .testTag(LibraryTags.HEADER),
    ) {
        val titleSize = if (phoneLayout) 16.sp else 18.sp
        val subtitleSize = if (phoneLayout) 10.sp else 11.5.sp
        val logoHeight = if (phoneLayout) 36.dp else 44.dp
        val density = LocalDensity.current
        val measurer = rememberTextMeasurer()
        val titleWidth = with(density) {
            measurer.measure(
                text = "The Bahnsen Institute",
                style = TextStyle(
                    fontFamily = LiterataFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = titleSize,
                    letterSpacing = (-0.16).sp,
                ),
                maxLines = 1,
                softWrap = false,
            ).size.width.toDp()
        }
        val subtitleWidth = with(density) {
            measurer.measure(
                text = "GREG BAHNSEN COLLECTION",
                style = TextStyle(
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = subtitleSize,
                    letterSpacing = 1.1.sp,
                ),
                maxLines = 1,
                softWrap = false,
            ).size.width.toDp()
        }
        val measuredWrap = HeaderLayout.shouldWrap(
            availableDp = maxWidth.value,
            titleDp = titleWidth.value,
            subtitleDp = subtitleWidth.value,
        )
        val wrap = phoneLayout && (measuredWrap || titleWidth < 4.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = if (phoneLayout) 6.dp else 16.dp)
                .padding(vertical = if (wrap) 6.dp else 0.dp),
        ) {
            if (wrap) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BrandLockup(
                        showVersion = true,
                        logoHeight = logoHeight,
                        titleSize = titleSize,
                        subtitleSize = subtitleSize,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                ) { nav() }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(if (phoneLayout) 58.dp else 66.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (phoneLayout) 6.dp else 12.dp),
                ) {
                    BrandLockup(
                        showVersion = !phoneLayout,
                        logoHeight = logoHeight,
                        titleSize = titleSize,
                        subtitleSize = subtitleSize,
                        modifier = Modifier.weight(1f),
                    )
                    nav()
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(Portal.HeaderBorder),
        )
    }
}

@Composable
private fun BrandLockup(
    showVersion: Boolean,
    logoHeight: Dp,
    titleSize: androidx.compose.ui.unit.TextUnit,
    subtitleSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
) {
    val logoWidth = logoHeight * (240f / 326f)
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(
            painterResource(R.drawable.logo_shield_gold),
            contentDescription = "The Bahnsen Institute",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(width = logoWidth, height = logoHeight),
        )
        Column(Modifier.weight(1f, fill = false)) {
            Text(
                "The Bahnsen Institute",
                fontFamily = LiterataFamily,
                fontWeight = FontWeight.Bold,
                fontSize = titleSize,
                letterSpacing = (-0.16).sp,
                lineHeight = titleSize * 1.1f,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.testTag(LibraryTags.HEADER_TITLE),
            )
            Text(
                "GREG BAHNSEN COLLECTION",
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = subtitleSize,
                letterSpacing = 1.1.sp,
                lineHeight = subtitleSize * 1.1f,
                color = Portal.BrandSub,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .testTag(LibraryTags.HEADER_SUBTITLE),
            )
        }
        if (showVersion) {
            VersionBadge()
        }
    }
}

@Composable
private fun VersionBadge() {
    Box(
        Modifier
            .testTag(LibraryTags.HEADER_VERSION)
            .clip(RoundedCornerShape(999.dp))
            .background(Portal.VersionFill)
            .border(1.dp, Portal.VersionBorder, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "V5.3",
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            letterSpacing = 0.9.sp,
            color = Portal.VersionText,
            maxLines = 1,
        )
    }
}

@Composable
private fun SearchCard(ui: LibraryUiState, actions: LibraryActions) {
    val focused = ui.query.isNotEmpty()
    PanelCard(Modifier.fillMaxWidth().testTag(LibraryTags.SEARCH_CARD), radius = 12.dp) {
        Box {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0x1FC8A24B), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(0f, 0f),
                            radius = 420f,
                        ),
                    ),
            )
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(
                "Search · Listen · Read",
                fontFamily = LiterataFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                letterSpacing = (-0.3).sp,
                color = Portal.Ink,
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        1.dp,
                        if (focused) Portal.Amber else Portal.ToggleBorder,
                        RoundedCornerShape(10.dp),
                    )
                    .background(Portal.InputFill)
                    .padding(horizontal = 13.dp)
                    .testTag(LibraryTags.SEARCH_INPUT),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (ui.query.isEmpty()) {
                    Text(
                        "Lecture, phrase, or verse…",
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
                    cursorBrush = SolidColor(Portal.Amber),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { actions.onSearch() }),
                    enabled = ui.searchEnabled,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PortalButton(
                    "Search",
                    actions.onSearch,
                    modifier = Modifier.weight(1f),
                    background = Portal.Ink,
                    height = 40.dp,
                    radius = 10.dp,
                    fontSize = 16.sp,
                    enabled = ui.searchEnabled,
                    testTag = LibraryTags.SEARCH_SUBMIT,
                )
                PortalButton(
                    "CLEAR",
                    actions.onClearSearch,
                    modifier = Modifier.weight(1f),
                    background = Color.White,
                    contentColor = Portal.InkSoft,
                    border = Portal.ToggleBorder,
                    radius = 999.dp,
                    height = 40.dp,
                    fontSize = 12.5.sp,
                    testTag = LibraryTags.SEARCH_CLEAR,
                )
            }
            if (ui.cacheStatus.isNotBlank()) {
                Text(
                    ui.cacheStatus,
                    color = Portal.Muted,
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    modifier = Modifier.testTag(LibraryTags.OFFLINE_STATUS),
                )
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
                Modifier
                    .fillMaxWidth()
                    .background(Portal.PanelHead)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Continue Listening", fontFamily = DmSansFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Portal.Ink)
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
            .background(if (active) Portal.RowActive else Color.Transparent)
            .testTag(LibraryTags.CONTINUE_ROW)
            .clickable {
                actions.play(item.mp3Path, item.displayTitle, item.seriesName, item.bibleText, startAtMs = item.positionMs)
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .size(width = 3.dp, height = 36.dp)
                .background(if (active) Portal.Amber else Color.Transparent),
        )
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
                buildString {
                    append(item.seriesName)
                    if (item.indexInSeries > 0) {
                        append(" · ")
                        append(item.indexInSeries)
                    }
                },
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
    nestedScroll: Boolean = true,
) {
    val parents = remember(series) { series.filter { it.parentName == null } }
    val children = remember(series) { series.filter { it.parentName != null }.groupBy { it.parentName } }
    val lessonCount = parents.sumOf { it.lessonCount }
    PanelCard(modifier.fillMaxWidth().testTag(LibraryTags.INDEX_CARD)) {
        Column(if (nestedScroll) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Portal.PanelHead)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    when {
                        ui.searched -> "Matches"
                        ui.showingOfflineLibrary -> "Offline Lectures"
                        else -> "Index"
                    },
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    color = Portal.Ink,
                )
                if (ui.openedSeries != null && !ui.searched && !ui.showingOfflineLibrary) {
                    Box(
                        Modifier
                            .testTag(LibraryTags.INDEX_BACK)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White)
                            .border(1.dp, Portal.ToggleBorder, RoundedCornerShape(999.dp))
                            .clickable(onClick = actions.onBackToIndex)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("← Series", fontFamily = DmSansFamily, fontSize = 12.sp, color = Portal.InkSoft)
                    }
                }
                if (ui.openedSeries == null || ui.showingOfflineLibrary) {
                    ViewToggle(
                        label = "Offline",
                        pressed = ui.showingOfflineLibrary,
                        onClick = actions.onToggleOfflineFilter,
                        compact = true,
                        testTag = LibraryTags.OFFLINE_FILTER,
                    )
                }
                if (ui.openedSeries != null && !ui.searched && !ui.showingOfflineLibrary && openedLessons.isNotEmpty()) {
                    ViewToggle(
                        label = "Save series",
                        pressed = false,
                        onClick = actions.onDownloadSeries,
                        compact = true,
                        testTag = LibraryTags.INDEX_DOWNLOAD_SERIES,
                    )
                }
                val countLabel = when {
                    ui.searched -> ui.results.summaryLine()
                    ui.showingOfflineLibrary -> formatLectureCount(ui.offlineLectures.count { it.playable || it.pending })
                    ui.openedSeries != null -> {
                        val childCount = children[ui.openedSeries].orEmpty().size
                        if (childCount > 0) "${ui.openedSeries} · $childCount series" else {
                            val n = series.firstOrNull { it.name == ui.openedSeries }?.lessonCount ?: openedLessons.size
                            "${ui.openedSeries} · $n lessons"
                        }
                    }
                    else -> "${parents.size} series · $lessonCount lessons"
                }
                Text(
                    countLabel,
                    fontFamily = DmSansFamily,
                    fontSize = 12.sp,
                    color = Portal.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            val listBody: @Composable () -> Unit = {
                if (ui.searching) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Portal.Crimson, modifier = Modifier.size(28.dp))
                    }
                } else if (ui.searched && !ui.showingOfflineLibrary) {
                    SearchResultsColumn(ui, playingPath, actions)
                } else if (ui.showingOfflineLibrary) {
                    OfflineLecturesColumn(ui, playingPath, actions)
                } else if (ui.openedSeries != null) {
                    val kids = children[ui.openedSeries].orEmpty()
                    if (kids.isNotEmpty()) {
                        kids.forEach { child ->
                            SeriesIndexRow(child, actions, ui.openedSeries == child.name)
                        }
                    } else {
                        openedLessons.forEach { lesson ->
                            LessonIndexRow(lesson, playingPath, openedLessons.size, ui, actions)
                        }
                    }
                } else {
                    parents.forEach { item ->
                        SeriesIndexRow(item, actions, false)
                    }
                    MoreToComeBadge()
                }
            }
            if (nestedScroll) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    listBody()
                }
            } else {
                listBody()
            }
        }
    }
}

@Composable
private fun SearchResultsColumn(
    ui: LibraryUiState,
    playingPath: String,
    actions: LibraryActions,
) {
    @Composable
    fun section(label: String) {
        Text(
            label.uppercase(),
            modifier = Modifier.fillMaxWidth().background(Portal.SectionHeader).padding(horizontal = 16.dp, vertical = 6.dp),
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = Portal.Muted,
        )
    }
    val results = ui.results
    if (results.series.isNotEmpty()) {
        section("Series")
        results.series.forEach { hit ->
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
        results.lessons.forEach { hit ->
            SearchLessonRow(hit, playingPath, actions)
        }
    }
    results.keywords.groupBy { it.seriesName.orEmpty() }.forEach { (seriesName, hits) ->
        section(seriesName.ifBlank { "Keywords" })
        hits.forEach { hit ->
            KeywordRow(hit, playingPath, actions)
        }
    }
}

@Composable
private fun MoreToComeBadge() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "MORE TO COME",
            color = Color.White,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.9.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Portal.Crimson)
                .padding(horizontal = 11.dp, vertical = 5.dp),
        )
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
private fun OfflineLecturesColumn(
    ui: LibraryUiState,
    playingPath: String,
    actions: LibraryActions,
) {
    val entries = ui.offlineLectures
    if (entries.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text(
                "No lectures cached yet",
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = Portal.Ink,
            )
            Text(
                "Listen for a few seconds to download, or tap Save on a lecture.",
                fontFamily = DmSansFamily,
                fontSize = 13.sp,
                color = Portal.Muted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        return
    }
    entries.forEach { entry ->
        OfflineLectureRow(entry, playingPath, ui, actions)
    }
}

@Composable
private fun OfflineLectureRow(
    entry: OfflineMediaEntity,
    playingPath: String,
    ui: LibraryUiState,
    actions: LibraryActions,
) {
    val playable = entry.playable
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (entry.mp3Path == playingPath) Portal.RowActive else Color.Transparent)
            .testTag(LibraryTags.OFFLINE_ROW)
            .clickable(enabled = playable) {
                actions.play(entry.mp3Path, entry.title, entry.seriesName, preferRead = true)
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (entry.mp3Path == playingPath) {
            Box(Modifier.size(width = 3.dp, height = 40.dp).background(Portal.Amber))
        }
        Column(Modifier.weight(1f)) {
            Text(
                entry.title,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = Portal.Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    append(if (entry.pinned) "Saved offline" else "Available offline")
                    if (entry.pending) {
                        val pct = ui.downloadPercentFor(entry.mp3Path)
                        if (pct != null) append(" · $pct%")
                    }
                    if (entry.seriesName.isNotBlank()) {
                        append(" · ")
                        append(entry.seriesName)
                    }
                },
                fontFamily = DmSansFamily,
                fontSize = 12.sp,
                color = Portal.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OfflineSaveControl(entry.mp3Path, entry.title, entry.seriesName, ui, actions)
        PortalButton(
            "Play",
            { actions.play(entry.mp3Path, entry.title, entry.seriesName) },
            background = Portal.Ink,
            height = 34.dp,
            radius = 8.dp,
            fontSize = 12.sp,
            enabled = playable,
        )
    }
}

@Composable
private fun LessonIndexRow(
    lesson: LessonWithProgress,
    playingPath: String,
    total: Int,
    ui: LibraryUiState,
    actions: LibraryActions,
) {
    val index = lesson.indexInSeries.takeIf { it > 0 } ?: 1
    val count = total.coerceAtLeast(1)
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (lesson.mp3Path == playingPath) Portal.RowActive else Color.Transparent)
            .testTag(LibraryTags.INDEX_LESSON)
            .clickable {
                actions.play(lesson.mp3Path, lesson.displayTitle, lesson.seriesName, lesson.bibleText, lesson.sermonPage, preferRead = true)
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (lesson.mp3Path == playingPath) {
            Box(Modifier.size(width = 3.dp, height = 40.dp).background(Portal.Amber))
        }
        Box(
            Modifier
                .testTag(LibraryTags.INDEX_LESSON_INDEX)
                .clip(RoundedCornerShape(999.dp))
                .background(Portal.PartBadgeBg)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                "$index/$count",
                color = Portal.Crimson,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                lesson.displayTitle,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = Portal.Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                lesson.seriesName,
                fontFamily = DmSansFamily,
                fontSize = 12.sp,
                color = Portal.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OfflineSaveControl(lesson.mp3Path, lesson.displayTitle, lesson.seriesName, ui, actions)
        PortalButton(
            "Play",
            {
                actions.play(lesson.mp3Path, lesson.displayTitle, lesson.seriesName, lesson.bibleText, lesson.sermonPage)
            },
            background = Portal.Ink,
            height = 34.dp,
            radius = 8.dp,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun SearchLessonRow(hit: SearchHit, playingPath: String, actions: LibraryActions) {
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
            PortalButton(
                "Play",
                {
                    actions.play(hit.mp3Path.orEmpty(), hit.title, hit.seriesName.orEmpty(), hit.bibleText, hit.sermonPage)
                },
                background = Portal.Ink,
                height = 34.dp,
                radius = 8.dp,
                fontSize = 12.sp,
            )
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
