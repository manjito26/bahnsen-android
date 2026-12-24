package com.bahnseninstitute.android.ui.library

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bahnseninstitute.android.data.bible.BibleCanon
import com.bahnseninstitute.android.data.remote.KjvMode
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
    vm: LibraryViewModel,
    modifier: Modifier = Modifier,
) {
    val player = vm.container.playerController
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(listOf(Portal.StageTop, Portal.Stage)),
            )
            .border(1.dp, Portal.StageLine, RoundedCornerShape(14.dp)),
    ) {
        TransportBar(nowPlaying, player, ui, vm)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (ui.readMode && ui.cues.isNotEmpty() && nowPlaying.hasMedia) {
                ReadTranscript(ui, nowPlaying, player, vm)
            } else {
                CaptionStage(ui.cues, nowPlaying, player)
            }
        }
        BibleDock(ui, vm, nowPlaying)
    }
}

@Composable
private fun TransportBar(nowPlaying: NowPlaying, player: PlayerController, ui: LibraryUiState, vm: LibraryViewModel) {
    var speedOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "NOW PLAYING",
                    color = Portal.Muted,
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                )
                Text(
                    nowPlaying.title.ifBlank { "Nothing loaded" },
                    color = if (nowPlaying.hasMedia) Color(0xFFF3EDE3) else Portal.CaptionPast2,
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PortalButton(
                    label = "Download\nText".replace("\n", " "),
                    onClick = { player.shareLectureText() },
                    background = Portal.Amber,
                    height = 34.dp,
                    radius = 8.dp,
                    fontSize = 11.sp,
                )
                PortalButton("-5s", { player.seekBack() }, background = Color.Transparent, contentColor = Portal.StageText, border = Portal.StageGhostBorder, height = 34.dp, radius = 8.dp, fontSize = 12.sp, enabled = nowPlaying.hasMedia)
                PortalButton(
                    if (nowPlaying.isPlaying) "Pause" else "Play",
                    { player.playPause() },
                    background = Portal.Crimson,
                    height = 34.dp,
                    radius = 8.dp,
                    fontSize = 12.sp,
                    enabled = nowPlaying.hasMedia,
                )
                PortalButton("+5s", { player.seekForward() }, background = Color.Transparent, contentColor = Portal.StageText, border = Portal.StageGhostBorder, height = 34.dp, radius = 8.dp, fontSize = 12.sp, enabled = nowPlaying.hasMedia)
                val enhanceBg = when {
                    nowPlaying.enhanceEnabled -> Portal.Amber
                    else -> Color.Transparent
                }
                val enhanceFg = if (nowPlaying.enhanceEnabled) Portal.Ink else Portal.StageText
                PortalButton(
                    if (nowPlaying.enhancePending) "…" else "Enhance",
                    { player.toggleEnhance() },
                    background = enhanceBg,
                    contentColor = enhanceFg,
                    border = if (nowPlaying.enhanceEnabled) null else Portal.StageGhostBorder,
                    height = 34.dp,
                    radius = 8.dp,
                    fontSize = 12.sp,
                    enabled = nowPlaying.hasMedia,
                )
                Box {
                    PortalButton(
                        PlayerController.speedLabel(nowPlaying.speed),
                        { speedOpen = true },
                        background = Color(0xFF2A2C31),
                        contentColor = Portal.StageText,
                        border = Portal.StageGhostBorder,
                        height = 34.dp,
                        radius = 8.dp,
                        fontSize = 12.sp,
                    )
                    DropdownMenu(speedOpen, { speedOpen = false }) {
                        PlayerController.SPEED_PRESETS.forEach { speed ->
                            DropdownMenuItem(
                                text = { Text(PlayerController.speedLabel(speed)) },
                                onClick = {
                                    player.setSpeed(speed)
                                    speedOpen = false
                                },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(SrtParser.formatTimestamp(nowPlaying.positionMs), color = Portal.CaptionPast2, fontFamily = DmSansFamily, fontSize = 11.sp, modifier = Modifier.width(40.dp))
            var sliding by remember { mutableFloatStateOf(0f) }
            var dragging by remember { mutableStateOf(false) }
            val duration = nowPlaying.durationMs.coerceAtLeast(1)
            val value = if (dragging) sliding else nowPlaying.positionMs.toFloat() / duration
            Slider(
                value = value.coerceIn(0f, 1f),
                onValueChange = {
                    dragging = true
                    sliding = it
                },
                onValueChangeFinished = {
                    player.seekTo((sliding * duration).toLong())
                    dragging = false
                },
                enabled = nowPlaying.hasMedia && nowPlaying.durationMs > 0,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Portal.Amber,
                    activeTrackColor = Portal.Amber,
                    inactiveTrackColor = Color(0x24FFFFFF),
                ),
            )
            Text(SrtParser.formatTimestamp(nowPlaying.durationMs), color = Portal.CaptionPast2, fontFamily = DmSansFamily, fontSize = 11.sp, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
        }
        if (nowPlaying.hasMedia) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                PortalButton(
                    if (ui.readMode) "View" else "Read",
                    { vm.toggleReadMode() },
                    background = Color.Transparent,
                    contentColor = Portal.StageText,
                    border = Portal.StageGhostBorder,
                    height = 30.dp,
                    radius = 8.dp,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun CaptionStage(cues: List<SrtCue>, nowPlaying: NowPlaying, player: PlayerController) {
    if (!nowPlaying.hasMedia || cues.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Caption stage", color = Color.White, fontFamily = LiterataFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Play a match to see the magnified transcript cascade.",
                    color = Portal.CaptionPast3,
                    fontFamily = DmSansFamily,
                    fontSize = 13.sp,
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        for (i in start..end) {
            val distance = i - current
            val style = captionStyle(distance)
            val cue = cues[i]
            val highlighted = nowPlaying.highlightAtMs != null &&
                nowPlaying.highlightAtMs!! >= cue.startMs &&
                nowPlaying.highlightAtMs!! < cue.endMs
            Text(
                cue.text,
                color = style.first,
                fontFamily = LiterataFamily,
                fontWeight = if (distance == 0) FontWeight.Bold else FontWeight.Medium,
                fontSize = style.second,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { player.seekTo(cue.startMs) }
                    .padding(vertical = 6.dp),
            )
            if (highlighted) {
                // gold already via current; extra weight handled above
            }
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
private fun ReadTranscript(ui: LibraryUiState, nowPlaying: NowPlaying, player: PlayerController, vm: LibraryViewModel) {
    val listState = rememberLazyListState()
    val current = SrtParser.currentIndex(ui.cues, nowPlaying.captionPositionMs)
    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem(current.coerceAtLeast(0))
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(nowPlaying.title, color = Portal.StageText, fontFamily = DmSansFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PortalButton("A−", { vm.bumpReadFont(-0.08f) }, background = Color.Transparent, contentColor = Portal.StageText, border = Portal.StageGhostBorder, height = 28.dp, radius = 8.dp, fontSize = 11.sp)
                PortalButton("A+", { vm.bumpReadFont(0.08f) }, background = Color.Transparent, contentColor = Portal.StageText, border = Portal.StageGhostBorder, height = 28.dp, radius = 8.dp, fontSize = 11.sp)
            }
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            itemsIndexed(ui.cues, key = { _, cue -> cue.index to cue.startMs }) { index, cue ->
                val active = index == current
                Text(
                    cue.text,
                    color = if (active) Portal.CaptionGold else Portal.CaptionPast1,
                    fontFamily = LiterataFamily,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    fontSize = (16 * ui.readFontScale).sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { player.seekTo(cue.startMs) }
                        .padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun BibleDock(ui: LibraryUiState, vm: LibraryViewModel, nowPlaying: NowPlaying) {
    Column(
        Modifier
            .fillMaxWidth()
            .height(220.dp)
            .background(Color(0xFF101114))
            .border(1.dp, Portal.StageLine),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val label = when (ui.panel) {
                StudyPanel.Wcf -> "WCF"
                StudyPanel.Institutes -> "INST"
                StudyPanel.Book -> "BOOK"
                else -> ui.translation.uppercase()
            }
            PortalButton(
                label,
                {
                    if (ui.panel == StudyPanel.Bible) vm.cycleTranslation()
                },
                background = Color.Transparent,
                contentColor = Portal.StageText,
                border = Portal.StageGhostBorder,
                height = 28.dp,
                radius = 6.dp,
                fontSize = 11.sp,
            )
            when (ui.panel) {
                StudyPanel.Bible -> {
                    DarkSelect(ui.book, BibleCanon.books.map { it.name }) { vm.setBook(it) }
                    val book = BibleCanon.find(ui.book) ?: BibleCanon.default()
                    DarkSelect(ui.chapter.toString(), (1..book.chapterCount).map { it.toString() }) {
                        vm.setChapter(it.toInt())
                    }
                    DarkSelect(ui.verse.toString(), (1..book.verseCount(ui.chapter)).map { it.toString() }) {
                        vm.setVerse(it.toInt())
                    }
                }
                StudyPanel.Wcf -> {
                    val chapters = ui.wcfCatalog?.chapters.orEmpty()
                    DarkSelect(
                        "Ch ${ui.wcfChapter}",
                        chapters.map { "${it.chapter}. ${it.title.removePrefix("Of ").take(28)}" },
                    ) { picked ->
                        val n = picked.substringBefore('.').trim().toIntOrNull() ?: ui.wcfChapter
                        vm.setWcf(n, 1)
                    }
                    val sections = chapters.firstOrNull { it.chapter == ui.wcfChapter }?.sections.orEmpty()
                    DarkSelect("§ ${ui.wcfSection}", sections.map { it.toString() }) {
                        vm.setWcf(ui.wcfChapter, it.toInt())
                    }
                }
                StudyPanel.Institutes -> {
                    DarkSelect(ui.institutesVersion, listOf("beveridge", "allen", "norton")) {
                        vm.setInstitutes(ui.institutesBook, ui.institutesChapter, it)
                    }
                    val books = ui.institutesCatalog?.books.orEmpty()
                    DarkSelect("Book ${ui.institutesBook}", books.map { "Book ${it.book}" }) {
                        val n = it.removePrefix("Book ").trim().toIntOrNull() ?: 1
                        vm.setInstitutes(n, 1)
                    }
                    val chs = books.firstOrNull { it.book == ui.institutesBook }?.chapters.orEmpty().ifEmpty { (1..20).toList() }
                    DarkSelect("Ch ${ui.institutesChapter}", chs.map { it.toString() }) {
                        vm.setInstitutes(ui.institutesBook, it.toInt())
                    }
                }
                StudyPanel.Book -> Unit
            }
            val modeLabel = when (ui.kjvMode) {
                KjvMode.Auto -> "A"
                KjvMode.Manual -> "M"
                KjvMode.Hide -> "H"
            }
            PortalButton(
                modeLabel,
                { vm.cycleKjvMode() },
                background = if (ui.kjvMode == KjvMode.Manual) Portal.CrimsonSoft else Color.Transparent,
                contentColor = if (ui.kjvMode == KjvMode.Manual) Portal.Crimson else Portal.StageText,
                border = Portal.StageGhostBorder,
                height = 28.dp,
                radius = 6.dp,
                fontSize = 12.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                ui.passage?.label ?: ui.bookTitle.orEmpty(),
                color = Portal.CaptionPast2,
                fontFamily = DmSansFamily,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.2f),
            )
        }
        if (ui.kjvMode == KjvMode.Hide && ui.panel != StudyPanel.Book) {
            Box(Modifier.fillMaxSize())
            return
        }
        val verses = ui.passage?.verses.orEmpty()
        val currentVerse = ui.passage?.verse ?: ui.verse
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 4.dp)) {
            if (ui.panel == StudyPanel.Book) {
                itemsIndexed(ui.bookChapterText) { _, para ->
                    Text(para, color = Portal.CaptionPast1, fontFamily = LiterataFamily, fontSize = 14.sp, modifier = Modifier.padding(bottom = 10.dp))
                }
            } else {
                itemsIndexed(verses, key = { _, v -> "${v.chapter}-${v.verse}-${v.section}" }) { _, verse ->
                    VerseLine(verse, verse.verse == currentVerse && ui.panel == StudyPanel.Bible)
                }
            }
        }
    }
}

@Composable
private fun VerseLine(verse: PassageVerseDto, current: Boolean) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(
            verse.verse.toString(),
            color = if (current) Portal.CaptionGold else Portal.VerseNumber,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            modifier = Modifier.width(22.dp),
        )
        Text(
            verse.text,
            color = if (current) Portal.CaptionGold else Color(0xFFE6DFD2),
            fontFamily = LiterataFamily,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
            fontSize = if (current) 16.sp else 14.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DarkSelect(value: String, options: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier
                .height(28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1C1E22))
                .border(1.dp, Portal.StageGhostBorder, RoundedCornerShape(6.dp))
                .clickable { open = true }
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(value, color = Portal.StageText, fontFamily = DmSansFamily, fontSize = 11.sp, maxLines = 1)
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
