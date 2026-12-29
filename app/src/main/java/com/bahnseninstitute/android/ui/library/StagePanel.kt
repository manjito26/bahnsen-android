package com.bahnseninstitute.android.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bahnseninstitute.android.data.bible.BibleCanon
import com.bahnseninstitute.android.data.remote.PassageVerseDto
import com.bahnseninstitute.android.data.remote.StudyPanel
import com.bahnseninstitute.android.data.srt.SrtCue
import com.bahnseninstitute.android.data.srt.SrtParser
import com.bahnseninstitute.android.player.NowPlaying
import com.bahnseninstitute.android.player.PlayerController
import com.bahnseninstitute.android.ui.theme.DmSansFamily
import com.bahnseninstitute.android.ui.theme.LiterataFamily
import com.bahnseninstitute.android.ui.theme.Portal

@Composable
fun StagePanel(
    nowPlaying: NowPlaying,
    ui: LibraryUiState,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
    flush: Boolean = false,
    isWide: Boolean = false,
) {
    Column(
        modifier
            .then(
                if (flush) {
                    Modifier
                } else {
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Portal.StageLine, RoundedCornerShape(14.dp))
                },
            )
            .background(
                Brush.verticalGradient(
                    0f to Portal.StageTop,
                    0.55f to if (flush) Color(0xFF0B0C0E) else Portal.Stage,
                    1f to if (flush) Color.Black else Portal.Stage,
                ),
            )
            .testTag(LibraryTags.STAGE),
    ) {
        PlayerChrome(nowPlaying, ui, actions, isWide = isWide)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (ui.readMode) {
                if (ui.cues.isNotEmpty() && nowPlaying.hasMedia) {
                    ReadTranscript(ui, nowPlaying, actions)
                } else {
                    ReadStagePlaceholder()
                }
            } else {
                CaptionStage(ui.cues, nowPlaying, actions)
            }
        }
        CompactBibleBar(ui, actions, flush = flush)
    }
}

@Composable
fun MiniPlayerDock(
    nowPlaying: NowPlaying,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
    insetNav: Boolean = false,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Portal.Stage)
            .testTag(LibraryTags.MINI_DOCK)
            .then(if (insetNav) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            Modifier
                .weight(1f)
                .clickable { actions.onSelectPhoneTab(PhoneTab.Player) }
                .testTag(LibraryTags.MINI_EXPAND),
        ) {
            Text(
                "NOW PLAYING",
                color = Portal.MiniMeta,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.8.sp,
            )
            Text(
                nowPlaying.title.ifBlank { nowPlaying.seriesName }.ifBlank { "Nothing loaded" },
                color = Color(0xFFF3EDE3),
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PortalButton(
            if (nowPlaying.isPlaying) "Pause" else "Play",
            actions.onPlayPause,
            background = Portal.Crimson,
            height = 34.dp,
            radius = 8.dp,
            fontSize = 13.sp,
            enabled = nowPlaying.hasMedia,
            testTag = LibraryTags.PLAYER_PLAY,
        )
    }
}

@Composable
private fun PlayerChrome(
    nowPlaying: NowPlaying,
    ui: LibraryUiState,
    actions: LibraryActions,
    isWide: Boolean,
) {
    var speedOpen by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isWide) {
            Column(Modifier.fillMaxWidth()) {
            Text(
                "NOW PLAYING",
                color = Portal.MiniMeta,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.8.sp,
            )
            Text(
                nowPlaying.title.ifBlank { nowPlaying.seriesName }.ifBlank { "Nothing loaded" },
                color = Color(0xFFEAEAEA),
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PortalButton(
                    "← Search",
                    { actions.onSelectPhoneTab(PhoneTab.Search) },
                    background = Color.Transparent,
                    contentColor = Portal.StageText,
                    border = Portal.StageGhostBorder,
                    height = 32.dp,
                    radius = 999.dp,
                    fontSize = 12.sp,
                    testTag = LibraryTags.PLAYER_BACK_SEARCH,
                )
                Text(
                    nowPlaying.title.ifBlank { nowPlaying.seriesName }.ifBlank { "Nothing loaded" },
                    color = Color(0xFFF3EDE3),
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (nowPlaying.hasMedia) {
                    OfflineSaveControl(
                        mp3Path = nowPlaying.mp3Path,
                        title = nowPlaying.title,
                        seriesName = nowPlaying.seriesName,
                        ui = ui,
                        actions = actions,
                        testTag = LibraryTags.PLAYER_SAVE_OFFLINE,
                    )
                }
                PortalButton(
                    if (nowPlaying.isPlaying) "Pause" else "Play",
                    actions.onPlayPause,
                    background = Portal.PlayGold,
                    contentColor = Portal.PlayGoldOn,
                    height = 36.dp,
                    radius = 8.dp,
                    fontSize = 13.sp,
                    enabled = nowPlaying.hasMedia,
                    testTag = LibraryTags.PLAYER_PLAY,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().testTag(LibraryTags.PLAYER_CONTROLS),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isWide) {
                DownloadTextButton(onClick = actions.onDownloadText, enabled = nowPlaying.hasMedia)
            }
            GhostControl("-5s", actions.onSeekBack, nowPlaying.hasMedia, LibraryTags.PLAYER_SKIP_BACK, "Back 5 seconds")
            if (isWide) {
                PortalButton(
                    if (nowPlaying.isPlaying) "Pause" else "Play",
                    actions.onPlayPause,
                    background = Portal.PlayGold,
                    contentColor = Portal.PlayGoldOn,
                    height = 36.dp,
                    radius = 8.dp,
                    fontSize = 12.sp,
                    enabled = nowPlaying.hasMedia,
                    testTag = LibraryTags.PLAYER_PLAY,
                )
            }
            GhostControl("+5s", actions.onSeekForward, nowPlaying.hasMedia, LibraryTags.PLAYER_SKIP_FORWARD, "Forward 5 seconds")
            val renderedMode = nowPlaying.v2AudioAvailable && nowPlaying.renderedAudioEnabled
            if (!renderedMode) {
                val enhanceBg = if (nowPlaying.enhanceEnabled) Portal.Amber else Color.Transparent
                val enhanceFg = if (nowPlaying.enhanceEnabled) Portal.Ink else Portal.StageText
                PortalButton(
                    if (nowPlaying.enhancePending) "…" else "Enhance",
                    actions.onToggleEnhance,
                    background = enhanceBg,
                    contentColor = enhanceFg,
                    border = if (nowPlaying.enhanceEnabled) null else Portal.StageGhostBorder,
                    height = 34.dp,
                    radius = 8.dp,
                    fontSize = 12.sp,
                    enabled = nowPlaying.hasMedia,
                    testTag = LibraryTags.PLAYER_ENHANCE,
                )
            }
            Box {
                PortalButton(
                    "${PlayerController.speedLabel(nowPlaying.speed)} ▾",
                    { speedOpen = true },
                    background = Color.White,
                    contentColor = Portal.Ink,
                    height = 32.dp,
                    radius = 999.dp,
                    fontSize = 12.sp,
                    testTag = LibraryTags.PLAYER_SPEED,
                )
                DropdownMenu(speedOpen, { speedOpen = false }) {
                    PlayerController.SPEED_PRESETS.forEach { speed ->
                        DropdownMenuItem(
                            text = { Text(PlayerController.speedLabel(speed)) },
                            onClick = {
                                actions.onSetSpeed(speed)
                                speedOpen = false
                            },
                        )
                    }
                }
            }
        }
        PlayerSeekRow(nowPlaying, actions)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (nowPlaying.v2AudioAvailable) {
                AudioVersionPill(
                    renderedOn = nowPlaying.renderedAudioEnabled,
                    enabled = nowPlaying.hasMedia,
                    isWide = isWide,
                    onSelectRendered = { wantRendered ->
                        if (wantRendered != nowPlaying.renderedAudioEnabled) {
                            actions.onToggleRenderedAudio()
                        }
                    },
                )
            }
            Text(
                playerSubtitle(nowPlaying),
                color = Portal.CaptionGold,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).testTag(LibraryTags.PLAYER_SUBTITLE),
            )
            PortalButton(
                "−",
                { actions.onBumpReadFont(-0.08f) },
                background = Color.Transparent,
                contentColor = Portal.StageText,
                border = Portal.StageGhostBorder,
                height = 30.dp,
                radius = 8.dp,
                fontSize = 16.sp,
                testTag = LibraryTags.PLAYER_FONT_MINUS,
            )
            PortalButton(
                "+",
                { actions.onBumpReadFont(0.08f) },
                background = Color.Transparent,
                contentColor = Portal.StageText,
                border = Portal.StageGhostBorder,
                height = 30.dp,
                radius = 8.dp,
                fontSize = 16.sp,
                testTag = LibraryTags.PLAYER_FONT_PLUS,
            )
            PortalButton(
                if (ui.readMode) "View" else "Read",
                actions.onToggleReadMode,
                background = Color.Transparent,
                contentColor = Portal.StageText,
                border = Portal.StageGhostBorder,
                height = 34.dp,
                radius = 8.dp,
                fontSize = 12.sp,
                testTag = LibraryTags.PLAYER_VIEW,
            )
        }
    }
}

private fun playerSubtitle(nowPlaying: NowPlaying): String {
    val index = nowPlaying.lessonIndex?.let { String.format("%02d", it) }
    val title = nowPlaying.title.ifBlank { nowPlaying.seriesName }
    return listOfNotNull(index, title).joinToString(" ")
}

@Composable
private fun PlayerSeekRow(nowPlaying: NowPlaying, actions: LibraryActions) {
    var sliding by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val duration = nowPlaying.durationMs.coerceAtLeast(1)
    val fraction = if (dragging) sliding else nowPlaying.positionMs.toFloat() / duration
    val positionMs = if (dragging) (sliding * duration).toLong() else nowPlaying.positionMs
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            SrtParser.formatTimestamp(positionMs),
            color = Portal.CaptionPast2,
            fontFamily = DmSansFamily,
            fontSize = 11.sp,
            modifier = Modifier.width(44.dp),
        )
        SlimSeekBar(
            value = fraction.coerceIn(0f, 1f),
            onValueChange = {
                dragging = true
                sliding = it
            },
            onValueChangeFinished = {
                actions.onSeekTo((sliding * duration).toLong())
                dragging = false
            },
            enabled = nowPlaying.hasMedia && nowPlaying.durationMs > 0,
            modifier = Modifier.weight(1f),
        )
        Text(
            SrtParser.formatTimestamp(nowPlaying.durationMs),
            color = Portal.CaptionPast2,
            fontFamily = DmSansFamily,
            fontSize = 11.sp,
            modifier = Modifier.width(48.dp),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun AudioVersionPill(
    renderedOn: Boolean,
    enabled: Boolean,
    isWide: Boolean,
    onSelectRendered: (Boolean) -> Unit,
) {
    val trackShape = RoundedCornerShape(999.dp)
    Row(
        Modifier
            .height(28.dp)
            .clip(trackShape)
            .background(Portal.StageTop)
            .border(BorderStroke(1.dp, Portal.StageGhostBorder), trackShape)
            .padding(2.dp)
            .selectableGroup()
            .testTag(LibraryTags.PLAYER_AUDIO_PILL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AudioVersionSegment(
            label = if (isWide) "Original Audio" else "Original",
            selected = !renderedOn,
            enabled = enabled,
            compact = !isWide,
            testTag = LibraryTags.PLAYER_ORIGINAL,
            description = "Original audio",
            onClick = { onSelectRendered(false) },
        )
        AudioVersionSegment(
            label = if (isWide) "Rendered Audio" else "Rendered",
            selected = renderedOn,
            enabled = enabled,
            compact = !isWide,
            testTag = LibraryTags.PLAYER_RENDERED,
            description = "Rendered audio",
            onClick = { onSelectRendered(true) },
        )
    }
}

@Composable
private fun AudioVersionSegment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    compact: Boolean,
    testTag: String,
    description: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier
            .testTag(testTag)
            .height(24.dp)
            .clip(shape)
            .background(if (selected) Color(0xFF1A1C20) else Color.Transparent)
            .then(
                if (selected) {
                    Modifier.border(BorderStroke(1.5.dp, Portal.Amber), shape)
                } else {
                    Modifier
                },
            )
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .padding(horizontal = if (compact) 8.dp else 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Portal.StageText else Portal.CaptionPast2,
            fontFamily = DmSansFamily,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = if (compact) 10.sp else 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
private fun DownloadTextButton(onClick: () -> Unit, enabled: Boolean) {
    Column(
        Modifier
            .width(52.dp)
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) Portal.Amber else Portal.Amber.copy(alpha = 0.55f))
            .testTag(LibraryTags.PLAYER_DOWNLOAD)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Download", color = Color.White, fontFamily = DmSansFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 10.sp)
        Text("Text", color = Color.White, fontFamily = DmSansFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 10.sp)
    }
}

@Composable
private fun GhostControl(label: String, onClick: () -> Unit, enabled: Boolean, testTag: String, description: String) {
    PortalButton(
        label,
        onClick,
        background = Color.Transparent,
        contentColor = Portal.StageText,
        border = Portal.StageGhostBorder,
        height = 36.dp,
        radius = 8.dp,
        fontSize = 12.sp,
        enabled = enabled,
        testTag = testTag,
        contentDescription = description,
    )
}

@Composable
private fun ReadStagePlaceholder() {
    Box(
        Modifier.fillMaxSize().testTag(LibraryTags.STAGE_READ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "Search or select a series to play.",
            color = Portal.StageText,
            fontFamily = LiterataFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

@Composable
private fun CaptionStage(cues: List<SrtCue>, nowPlaying: NowPlaying, actions: LibraryActions) {
    if (!nowPlaying.hasMedia || cues.isEmpty()) {
        Box(
            Modifier.fillMaxSize().testTag(LibraryTags.STAGE_CAPTION),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Search or select a series to play.",
                    color = Portal.StageText,
                    fontFamily = LiterataFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }
        return
    }
    val current = SrtParser.currentIndex(cues, nowPlaying.captionPositionMs)
    val start = (current - 3).coerceAtLeast(0)
    val end = (current + 3).coerceAtMost(cues.lastIndex)
    Column(
        Modifier
            .fillMaxSize()
            .testTag(LibraryTags.STAGE_CAPTION)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        for (i in start..end) {
            val distance = i - current
            val style = captionStyle(distance)
            val cue = cues[i]
            Text(
                cue.text,
                color = style.first,
                fontFamily = LiterataFamily,
                fontWeight = if (distance == 0) FontWeight.Bold else FontWeight.Medium,
                fontSize = style.second,
                lineHeight = style.second * 1.55f,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 608.dp)
                    .clickable { actions.onSeekTo(cue.startMs) }
                    .padding(vertical = 6.dp),
            )
        }
    }
}

private fun captionStyle(distance: Int): Pair<Color, androidx.compose.ui.unit.TextUnit> = when (distance) {
    0 -> Portal.CaptionGold to 18.sp
    1, -1 -> Portal.CaptionPast1 to 15.sp
    2, -2 -> Portal.CaptionPast2 to 14.sp
    else -> Portal.CaptionPast3 to 13.sp
}

@Composable
private fun ReadTranscript(ui: LibraryUiState, nowPlaying: NowPlaying, actions: LibraryActions) {
    val listState = rememberLazyListState()
    val current = SrtParser.currentIndex(ui.cues, nowPlaying.captionPositionMs)
    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem(current.coerceAtLeast(0))
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(LibraryTags.STAGE_READ)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        itemsIndexed(ui.cues, key = { _, cue -> cue.index to cue.startMs }) { index, cue ->
            val active = index == current
            val past = index < current
            Row(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 608.dp)
                    .clickable { actions.onSeekTo(cue.startMs) }
                    .padding(bottom = 11.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .then(
                        if (active) {
                            Modifier.background(Portal.CueHighlight)
                        } else {
                            Modifier
                        },
                    )
                    .padding(start = 14.dp, end = 13.dp, top = 8.dp, bottom = 9.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    Modifier
                        .width(3.dp)
                        .height(if (active) 22.dp else 0.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (active) Portal.CueBar else Color.Transparent),
                )
                Text(
                    cue.text,
                    color = when {
                        active -> Portal.ReadCurrent
                        past -> Portal.ReadPast
                        else -> Portal.ReadUpcoming
                    },
                    fontFamily = LiterataFamily,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    fontSize = ((if (active) 17.3f else 16f) * ui.readFontScale).sp,
                    lineHeight = (16f * 1.68f * ui.readFontScale).sp,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f).padding(start = if (active) 10.dp else 13.dp),
                )
            }
        }
    }
}

@Composable
private fun CompactBibleBar(
    ui: LibraryUiState,
    actions: LibraryActions,
    flush: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF101114))
            .border(1.dp, Portal.StageLine)
            .testTag(LibraryTags.BIBLE_DOCK)
            .then(if (flush) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PanelPicker(ui, actions)
        when (ui.panel) {
            StudyPanel.Bible -> {
                DarkSelect(ui.book, BibleCanon.books.map { it.name }, LibraryTags.BIBLE_BOOK, gold = true) { actions.onSetBook(it) }
                val book = BibleCanon.find(ui.book) ?: BibleCanon.default()
                DarkSelect(ui.chapter.toString(), (1..book.chapterCount).map { it.toString() }, LibraryTags.BIBLE_CHAPTER) {
                    actions.onSetChapter(it.toInt())
                }
                DarkSelect(ui.verse.toString(), (1..book.verseCount(ui.chapter)).map { it.toString() }, LibraryTags.BIBLE_VERSE) {
                    actions.onSetVerse(it.toInt())
                }
            }
            StudyPanel.Wcf -> {
                val chapters = ui.wcfCatalog?.chapters.orEmpty()
                DarkSelect(
                    "Ch ${ui.wcfChapter}",
                    chapters.map { "${it.chapter}. ${it.title.removePrefix("Of ").take(28)}" },
                ) { picked ->
                    val n = picked.substringBefore('.').trim().toIntOrNull() ?: ui.wcfChapter
                    actions.onSetWcf(n, 1)
                }
                val sections = chapters.firstOrNull { it.chapter == ui.wcfChapter }?.sections.orEmpty()
                DarkSelect("§ ${ui.wcfSection}", sections.map { it.toString() }) {
                    actions.onSetWcf(ui.wcfChapter, it.toInt())
                }
            }
            StudyPanel.Institutes -> {
                DarkSelect(ui.institutesVersion, listOf("beveridge", "allen", "norton")) {
                    actions.onSetInstitutes(ui.institutesBook, ui.institutesChapter, it)
                }
                val books = ui.institutesCatalog?.books.orEmpty()
                DarkSelect("Book ${ui.institutesBook}", books.map { "Book ${it.book}" }) {
                    val n = it.removePrefix("Book ").trim().toIntOrNull() ?: 1
                    actions.onSetInstitutes(n, 1, ui.institutesVersion)
                }
                val chs = books.firstOrNull { it.book == ui.institutesBook }?.chapters.orEmpty().ifEmpty { (1..20).toList() }
                DarkSelect("Ch ${ui.institutesChapter}", chs.map { it.toString() }) {
                    actions.onSetInstitutes(ui.institutesBook, it.toInt(), ui.institutesVersion)
                }
            }
        }
        PortalButton(
            "A",
            { actions.onSetBibleExpanded(true) },
            background = Color.Transparent,
            contentColor = Portal.StageText,
            border = Portal.StageGhostBorder,
            height = 28.dp,
            radius = 6.dp,
            fontSize = 12.sp,
            testTag = LibraryTags.BIBLE_MODE,
            contentDescription = "Open Bible passage",
        )
    }
}

@Composable
internal fun BiblePassageSheet(ui: LibraryUiState, actions: LibraryActions, modifier: Modifier = Modifier) {
    val verses = ui.passage?.verses.orEmpty()
    val currentVerse = ui.passage?.verse ?: ui.verse
    Column(modifier.fillMaxWidth().padding(16.dp).testTag(LibraryTags.BIBLE_SHEET)) {
        Text(
            ui.passage?.label ?: "${ui.book} ${ui.chapter}",
            color = Portal.Ink,
            fontFamily = LiterataFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
        )
        Spacer(Modifier.height(8.dp))
        verses.forEach { verse ->
            VerseLine(verse, verse.verse == currentVerse && ui.panel == StudyPanel.Bible)
        }
    }
}

@Composable
private fun PanelPicker(ui: LibraryUiState, actions: LibraryActions) {
    var open by remember { mutableStateOf(false) }
    val label = when (ui.panel) {
        StudyPanel.Wcf -> "WCF"
        StudyPanel.Institutes -> "INST"
        StudyPanel.Bible -> ui.translation.uppercase()
    }
    Box {
        PortalButton(
            label,
            { open = true },
            background = Color.Transparent,
            contentColor = Portal.StageText,
            border = Portal.StageGhostBorder,
            height = 28.dp,
            radius = 6.dp,
            fontSize = 11.sp,
            testTag = LibraryTags.BIBLE_TRANSLATION,
            contentDescription = "Study panel $label",
        )
        DropdownMenu(open, { open = false }) {
            listOf("NKJV", "KJV", "ASV").forEach { tr ->
                DropdownMenuItem(
                    text = { Text(tr) },
                    onClick = {
                        actions.onSetTranslation(tr.lowercase())
                        open = false
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("WCF") },
                onClick = {
                    actions.onSetStudyPanel(StudyPanel.Wcf)
                    open = false
                },
                modifier = Modifier.testTag(LibraryTags.BIBLE_PANEL_WCF),
            )
            DropdownMenuItem(
                text = { Text("Institutes") },
                onClick = {
                    actions.onSetStudyPanel(StudyPanel.Institutes)
                    open = false
                },
                modifier = Modifier.testTag(LibraryTags.BIBLE_PANEL_INST),
            )
        }
    }
}

@Composable
private fun VerseLine(verse: PassageVerseDto, current: Boolean) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(
            verse.verse.toString(),
            color = if (current) Portal.Crimson else Portal.Muted,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            modifier = Modifier.width(22.dp),
        )
        Text(
            verse.text,
            color = if (current) Portal.Ink else Portal.InkSoft,
            fontFamily = LiterataFamily,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
            fontSize = if (current) 16.sp else 14.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DarkSelect(
    value: String,
    options: List<String>,
    testTag: String? = null,
    gold: Boolean = false,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .height(28.dp)
                .widthIn(max = 110.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1C1E22))
                .border(1.dp, Portal.StageGhostBorder, RoundedCornerShape(6.dp))
                .clickable { open = true }
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                value,
                color = if (gold) Portal.BookGold else Portal.StageText,
                fontFamily = DmSansFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(open, { open = false }) {
            options.take(80).forEach { option ->
                DropdownMenuItem(
                    text = { Text(option, fontSize = 13.sp) },
                    onClick = {
                        onPick(option)
                        open = false
                    },
                )
            }
        }
    }
}
