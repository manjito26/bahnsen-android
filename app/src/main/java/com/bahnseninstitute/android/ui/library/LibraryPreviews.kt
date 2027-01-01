package com.bahnseninstitute.android.ui.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.bahnseninstitute.android.data.local.ContinueItem
import com.bahnseninstitute.android.data.local.SeriesEntity
import com.bahnseninstitute.android.player.NowPlaying
import com.bahnseninstitute.android.ui.theme.BahnsenTheme

@Preview(
    name = "Library phone EN",
    showBackground = true,
    widthDp = 411,
    heightDp = 914,
    locale = "en",
)
@Preview(
    name = "Library phone ES",
    showBackground = true,
    widthDp = 411,
    heightDp = 914,
    locale = "es",
)
@Composable
fun LibraryPhonePreview() {
    BahnsenTheme {
        LibraryContent(
            ui = LibraryUiState(phoneTab = PhoneTab.Search),
            series = previewSeries(),
            history = previewHistory(),
            nowPlaying = NowPlaying(),
            openedLessons = emptyList(),
            actions = LibraryActions(),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(
    name = "Player phone ES",
    showBackground = true,
    widthDp = 411,
    heightDp = 914,
    locale = "es",
)
@Composable
fun PlayerPhoneEsPreview() {
    BahnsenTheme {
        LibraryContent(
            ui = LibraryUiState(
                phoneTab = PhoneTab.Player,
                stageExpanded = true,
                readMode = true,
                cues = listOf(
                    com.bahnseninstitute.android.data.srt.SrtCue(1, 0, 2_000, "¿Qué tal, una palabra de oración?"),
                    com.bahnseninstitute.android.data.srt.SrtCue(2, 2_000, 4_000, "Padre nuestro, te damos gracias por quién eres,"),
                ),
            ),
            series = previewSeries(),
            history = previewHistory().take(1),
            nowPlaying = NowPlaying(
                mp3Path = "revelation/1.mp3",
                title = "Revelation chapter 1 verse 4-6",
                seriesName = "Revelation Sermon Series",
                hasMedia = true,
                isPlaying = false,
                durationMs = 3_215_000,
                lessonIndex = 2,
            ),
            openedLessons = emptyList(),
            actions = LibraryActions(),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

internal fun previewSeries() = listOf(
    SeriesEntity("1 Peter", 42),
    SeriesEntity("A Course on Personal Holiness", 19),
    SeriesEntity("Brief Synopsis of Theonomy", 2),
    SeriesEntity("Blessings & Curses of Covenant", 6),
    SeriesEntity("Call to Consecration", 4),
    SeriesEntity("Calvin's Institutes", 80),
    SeriesEntity("Revelation Sermon Series", 63),
)

internal fun previewHistory() = (1..6).map { i ->
    ContinueItem(
        mp3Path = "hist/$i.mp3",
        seriesName = "Revelation Sermon Series",
        title = "Revelation chapter 1 verse $i",
        saTitle = null,
        bibleText = null,
        positionMs = 0L,
        durationMs = 3_216_000L,
        completed = false,
        lastPlayedAt = 1_000L * i,
        indexInSeries = i,
    )
}
