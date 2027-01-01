package com.bahnseninstitute.android.ui.library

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bahnseninstitute.android.FeatureFlags
import com.bahnseninstitute.android.R
import com.bahnseninstitute.android.data.brand.BrandSnapshot
import com.bahnseninstitute.android.ui.brand.BrandEmblem
import com.bahnseninstitute.android.ui.brand.rememberBrandSnapshot
import com.bahnseninstitute.android.data.listen.ListenHistory
import com.bahnseninstitute.android.data.local.ContinueItem
import com.bahnseninstitute.android.data.local.LessonWithProgress
import com.bahnseninstitute.android.data.local.OfflineMediaEntity
import com.bahnseninstitute.android.data.local.SeriesEntity
import com.bahnseninstitute.android.data.remote.SearchHit
import com.bahnseninstitute.android.ui.language.AppLanguage
import com.bahnseninstitute.android.ui.language.AppLanguageOption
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
                        TopBar(
                            ui = ui,
                            actions = libraryActionsFrom(vm),
                            phoneLayout = LocalConfiguration.current.screenWidthDp <
                                PortalBreakpoints.WideSplit.value.toInt(),
                            consumeStatusBars = false,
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
            if (FeatureFlags.SCRIPTURE_READER_ENABLED && ui.bibleExpanded) {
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
                        SearchCard(ui, actions, showTabToggle = false)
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
                            SearchCard(ui, actions, showTabToggle = phoneLayout)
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
            stringResource(R.string.offline_saved_on_device, lectureCountLabel(ready)),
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
    consumeStatusBars: Boolean = true,
) {
    val showingIndex = !ui.searched && ui.openedSeries == null
    val listLabel = stringResource(if (ui.networkOffline) R.string.offline else R.string.list)
    val onLanguageSelect: (AppLanguageOption) -> Unit = { option ->
        AppLanguage.apply(option)
        actions.onMediaLanguageChanged()
    }
    var languageMenuOpen by remember { mutableStateOf(false) }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .background(Portal.HeaderSolid)
            .testTag(LibraryTags.HEADER),
    ) {
        val titleSize = 20.sp
        val subtitleSize = 11.sp
        val brand = rememberBrandSnapshot()
        val logoHeight = minOf(brand.logoHeightDp, HeaderLayout.PhoneLogoHeightDp.toInt()).dp
        val hPad = HeaderLayout.horizontalPadDp(maxWidth.value, phoneLayout).dp
        val controlH = HeaderLayout.ControlHeightDp.dp
        val navGap = HeaderLayout.NavGapDp.dp
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (consumeStatusBars) Modifier.statusBarsPadding() else Modifier)
                    .padding(horizontal = hPad)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(navGap),
            ) {
                BrandLockup(
                    showVersion = !phoneLayout,
                    brand = brand,
                    logoHeight = logoHeight,
                    logoGap = brand.logoGapDp.dp,
                    titleSize = titleSize,
                    subtitleSize = subtitleSize,
                    modifier = Modifier.weight(1f),
                )
                ViewToggle(
                    label = listLabel,
                    pressed = showingIndex && (!phoneLayout || ui.phoneTab == PhoneTab.Search),
                    onClick = {
                        if (ui.settingsOpen) actions.onCloseSettings()
                        actions.onShowIndex()
                    },
                    danger = ui.networkOffline,
                    compact = true,
                    dark = true,
                    height = controlH,
                    testTag = LibraryTags.HEADER_LIST,
                )
                if (!phoneLayout) {
                    ViewToggle(
                        label = stringResource(R.string.split_view),
                        pressed = ui.viewMode == LibraryViewMode.Split,
                        onClick = actions.onToggleViewMode,
                        compact = true,
                        dark = true,
                        height = controlH,
                        testTag = LibraryTags.HEADER_SPLIT,
                    )
                }
                Box {
                    CompactCircleButton(
                        onClick = if (ui.settingsOpen) actions.onCloseSettings else actions.onOpenSettings,
                        onLongClick = { languageMenuOpen = true },
                        onLongClickLabel = stringResource(R.string.language_change),
                        testTag = LibraryTags.HEADER_SETTINGS,
                        contentDescription = stringResource(R.string.settings),
                        size = controlH,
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
                    LanguagePickerMenu(
                        expanded = languageMenuOpen,
                        onDismiss = { languageMenuOpen = false },
                        onSelect = onLanguageSelect,
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Portal.HeaderBorder),
            )
        }
    }
}

@Composable
private fun BrandLockup(
    showVersion: Boolean,
    brand: BrandSnapshot,
    logoHeight: Dp,
    logoGap: Dp,
    titleSize: androidx.compose.ui.unit.TextUnit,
    subtitleSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.testTag(LibraryTags.HEADER_BRAND),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(logoGap),
    ) {
        BrandEmblem(
            snapshot = brand,
            height = logoHeight,
        )
        Column(Modifier.weight(1f)) {
            AutoSizeLine(
                text = stringResource(R.string.brand_title),
                maxSize = titleSize,
                minSize = 16.sp,
                fontFamily = LiterataFamily,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = (-0.16).sp,
                testTag = LibraryTags.HEADER_TITLE,
            )
            AutoSizeLine(
                text = stringResource(R.string.brand_subtitle),
                modifier = Modifier.padding(top = 2.dp),
                maxSize = subtitleSize,
                minSize = 9.sp,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                color = Portal.BrandSub,
                letterSpacing = 1.1.sp,
                testTag = LibraryTags.HEADER_SUBTITLE,
            )
        }
        if (showVersion) {
            VersionBadge()
        }
    }
}

@Composable
private fun AutoSizeLine(
    text: String,
    maxSize: TextUnit,
    minSize: TextUnit,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    color: Color,
    letterSpacing: TextUnit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val maxWidthPx = constraints.maxWidth
        val fontSize = remember(text, maxWidthPx, maxSize, minSize, fontFamily, fontWeight, letterSpacing) {
            if (maxWidthPx <= 0 ||
                maxWidthPx == androidx.compose.ui.unit.Constraints.Infinity ||
                maxWidthPx < 48
            ) {
                return@remember maxSize
            }
            fun fits(sizeSp: Float): Boolean {
                val result = measurer.measure(
                    text = text,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = fontWeight,
                        fontSize = sizeSp.sp,
                        letterSpacing = letterSpacing,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
                return !result.didOverflowWidth && result.size.width <= maxWidthPx
            }
            var sp = maxSize.value
            val floor = minSize.value
            while (sp > floor + 0.01f) {
                if (fits(sp)) return@remember sp.sp
                sp -= 0.5f
            }
            minSize
        }
        Text(
            text,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = fontSize,
            letterSpacing = letterSpacing,
            lineHeight = fontSize * 1.1f,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.testTag(testTag),
        )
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
            stringResource(R.string.version_badge),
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
private fun SearchCard(
    ui: LibraryUiState,
    actions: LibraryActions,
    showTabToggle: Boolean = false,
) {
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
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val tight = maxWidth < 340.dp
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.search_listen_read),
                        fontFamily = LiterataFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = when {
                            !showTabToggle -> 18.sp
                            tight -> 14.sp
                            else -> 16.sp
                        },
                        letterSpacing = (-0.3).sp,
                        color = Portal.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (showTabToggle) {
                        SearchPlayerToggle(
                            selected = ui.phoneTab,
                            onSelect = actions.onSelectPhoneTab,
                            compact = true,
                        )
                    }
                }
            }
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
                        stringResource(R.string.search_hint),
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
                    stringResource(R.string.search),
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
                    stringResource(R.string.clear),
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
            header(stringResource(R.string.section_series))
            results.series.take(8).forEach { hit ->
                SuggestRow(hit.title, lessonCountLabel(hit.lessonCount ?: 0)) {
                    actions.onOpenSeries(hit.seriesName ?: hit.title)
                    actions.onQueryChange(hit.title)
                }
            }
        }
        if (results.lessons.isNotEmpty()) {
            header(stringResource(R.string.section_lessons))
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
                Text(
                    stringResource(R.string.continue_listening),
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Portal.Ink,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag(LibraryTags.CONTINUE_TITLE),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        lectureCountLabel(items.size),
                        fontFamily = DmSansFamily,
                        fontSize = 13.sp,
                        color = Portal.Muted,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag(LibraryTags.CONTINUE_META),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(R.string.clear_continue),
                        color = Portal.Muted,
                        fontFamily = DmSansFamily,
                        fontSize = 13.sp,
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
                        ui.searched -> stringResource(R.string.matches)
                        ui.showingOfflineLibrary -> stringResource(R.string.offline_lectures)
                        else -> stringResource(R.string.index)
                    },
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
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
                        Text(stringResource(R.string.back_to_series), fontFamily = DmSansFamily, fontSize = 12.sp, color = Portal.InkSoft)
                    }
                }
                if (ui.openedSeries == null || ui.showingOfflineLibrary) {
                    ViewToggle(
                        label = stringResource(R.string.offline),
                        pressed = ui.showingOfflineLibrary,
                        onClick = actions.onToggleOfflineFilter,
                        compact = true,
                        testTag = LibraryTags.OFFLINE_FILTER,
                    )
                }
                if (ui.openedSeries != null && !ui.searched && !ui.showingOfflineLibrary && openedLessons.isNotEmpty()) {
                    ViewToggle(
                        label = stringResource(R.string.save_series),
                        pressed = false,
                        onClick = actions.onDownloadSeries,
                        compact = true,
                        testTag = LibraryTags.INDEX_DOWNLOAD_SERIES,
                    )
                }
                val countLabel = when {
                    ui.searched -> ui.results.localizedSummary()
                    ui.showingOfflineLibrary -> lectureCountLabel(ui.offlineLectures.count { it.playable || it.pending })
                    ui.openedSeries != null -> {
                        val childCount = children[ui.openedSeries].orEmpty().size
                        if (childCount > 0) {
                            stringResource(R.string.opened_count, ui.openedSeries, seriesCountLabel(childCount))
                        } else {
                            val n = series.firstOrNull { it.name == ui.openedSeries }?.lessonCount ?: openedLessons.size
                            stringResource(R.string.opened_count, ui.openedSeries, lessonCountLabel(n))
                        }
                    }
                    else -> stringResource(R.string.count_joiner, seriesCountLabel(parents.size), lessonCountLabel(lessonCount))
                }
                Text(
                    countLabel,
                    fontFamily = DmSansFamily,
                    fontSize = 13.sp,
                    color = Portal.Muted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(LibraryTags.INDEX_COUNT),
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
        section(stringResource(R.string.section_series))
        results.series.forEach { hit ->
            ResultRow(
                title = "",
                subtitle = lessonCountLabel(hit.lessonCount ?: 0),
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
        section(stringResource(R.string.section_lessons))
        results.lessons.forEach { hit ->
            SearchLessonRow(hit, playingPath, actions)
        }
    }
    results.keywords.groupBy { it.seriesName.orEmpty() }.forEach { (seriesName, hits) ->
        section(seriesName.ifBlank { stringResource(R.string.section_keywords) })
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
            stringResource(R.string.more_to_come),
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
        subtitle = lessonCountLabel(item.lessonCount),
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
                stringResource(R.string.no_lectures_cached),
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = Portal.Ink,
            )
            Text(
                stringResource(R.string.no_lectures_cached_hint),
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
            val status = if (entry.pinned) {
                stringResource(R.string.saved_offline)
            } else {
                stringResource(R.string.available_offline)
            }
            Text(
                buildString {
                    append(status)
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
            stringResource(R.string.play),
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
            stringResource(R.string.play),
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
                stringResource(R.string.play),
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
