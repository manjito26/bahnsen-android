package com.bahnseninstitute.android.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bahnseninstitute.android.data.local.ContinueItem
import com.bahnseninstitute.android.data.local.SeriesEntity
import com.bahnseninstitute.android.data.remote.PassageDto
import com.bahnseninstitute.android.data.remote.PassageVerseDto
import com.bahnseninstitute.android.data.remote.SearchHit
import com.bahnseninstitute.android.data.remote.SearchResults
import com.bahnseninstitute.android.data.srt.SrtCue
import com.bahnseninstitute.android.player.NowPlaying
import com.bahnseninstitute.android.ui.theme.BahnsenTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PhoneParityUiTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun homeFitsPhoneAndExposesEveryHeaderControl() {
        var clicks = 0
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(),
                    series = sampleSeries(),
                    history = sampleHistory(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(
                        onShowIndex = { clicks++ },
                        onToggleViewMode = { clicks++ },
                        onToggleSaLinks = { clicks++ },
                        onOpenSettings = { clicks++ },
                        onSearch = { clicks++ },
                        onClearSearch = { clicks++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.HEADER_TITLE).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_VERSION).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_LIST).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.HEADER_SPLIT).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.HEADER_SA).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.SEARCH_INPUT).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SEARCH_SUBMIT).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.SEARCH_CLEAR).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.CONTINUE_CARD).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.INDEX_CARD).assertIsDisplayed()
        capture("01-home")
        assertTrue("header/search buttons must fire", clicks >= 6)
    }

    @Test
    fun searchResultsScreenShowsMatchesAndClear() {
        var cleared = false
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(
                        query = "van til",
                        searched = true,
                        results = SearchResults(
                            series = listOf(
                                SearchHit("series", "Van Til Copernican Revolution", "Van Til Copernican Revolution", null, null, 3),
                            ),
                            lessons = listOf(
                                SearchHit("lesson", "Van Til Seminar 1", "Van Til Seminar", "a.mp3", "Acts 17", 1),
                            ),
                        ),
                    ),
                    series = sampleSeries(),
                    history = sampleHistory().take(1),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(onClearSearch = { cleared = true }),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.INDEX_CARD).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SEARCH_CLEAR).performClick()
        capture("02-search")
        assertTrue(cleared)
    }

    @Test
    fun darkPlayerAndBibleDockButtonsWork() {
        var play = 0
        var download = 0
        var enhance = 0
        var skip = 0
        var read = 0
        var speed = 0
        var translation = 0
        compose.setContent {
            PhoneFrame(height = 844) {
                LibraryContent(
                    ui = LibraryUiState(
                        stageExpanded = true,
                        viewMode = LibraryViewMode.Split,
                        cues = listOf(
                            SrtCue(1, 0, 2_000, "Those who claim to honor the law"),
                            SrtCue(2, 2_000, 4_000, "ended up dishonoring God the lawgiver."),
                        ),
                        passage = PassageDto(
                            book = "Luke",
                            chapter = 16,
                            verse = 13,
                            label = "Luke chapter 16",
                            translation = "NKJV",
                            verses = listOf(
                                PassageVerseDto(13, text = "No servant can serve two masters."),
                                PassageVerseDto(14, text = "Now the Pharisees, who were lovers of money"),
                            ),
                        ),
                        book = "Luke",
                        chapter = 16,
                        verse = 13,
                    ),
                    series = sampleSeries(),
                    history = sampleHistory().take(1),
                    nowPlaying = NowPlaying(
                        mp3Path = "theonomy/1.mp3",
                        title = "Brief Synopsis of Theonomy Part 1 (1 of 2)",
                        seriesName = "Brief Synopsis of Theonomy",
                        hasMedia = true,
                        isPlaying = true,
                        positionMs = 1_240_000,
                        durationMs = 4_375_000,
                    ),
                    openedLessons = emptyList(),
                    actions = LibraryActions(
                        onPlayPause = { play++ },
                        onDownloadText = { download++ },
                        onToggleEnhance = { enhance++ },
                        onSeekBack = { skip++ },
                        onSeekForward = { skip++ },
                        onToggleReadMode = { read++ },
                        onSetSpeed = { speed++ },
                        onCycleTranslation = { translation++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.STAGE).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_DOWNLOAD).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_BACK).assertIsDisplayed().performClick()
        compose.onAllNodesWithTag(LibraryTags.PLAYER_PLAY)[0].assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_FORWARD).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_READ).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.BIBLE_MODE).assertIsDisplayed().performClick()
        capture("03-player")
        capture("04-bible")
        compose.onNodeWithTag(LibraryTags.PLAYER_SPEED).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.BIBLE_TRANSLATION).assertIsDisplayed().performClick()
        assertTrue(play == 1)
        assertTrue(download == 1)
        assertTrue(enhance == 1)
        assertTrue(skip == 2)
        assertTrue(read == 1)
    }

    @Test
    fun settingsButtonOpensCheckForUpdates() {
        compose.setContent {
            var open by remember { mutableStateOf(false) }
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(settingsOpen = open),
                    series = sampleSeries(),
                    history = emptyList(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(onOpenSettings = { open = true }),
                    settingsSheet = {
                        if (open) {
                            Button(
                                onClick = {},
                                modifier = Modifier.testTag(LibraryTags.SETTINGS_CHECK),
                            ) { Text("Check for updates") }
                        }
                    },
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS).performClick()
        compose.onNodeWithTag(LibraryTags.SETTINGS_CHECK).assertIsDisplayed()
        capture("05-settings")
    }

    @Test
    fun continueRemoveAndClearFire() {
        var removed = 0
        var cleared = 0
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(),
                    series = sampleSeries(),
                    history = sampleHistory(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(
                        onRemoveContinue = { removed++ },
                        onClearContinue = { cleared++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.CONTINUE_CLEAR).performClick()
        compose.onAllNodesWithTag(LibraryTags.CONTINUE_REMOVE, useUnmergedTree = true)[0].performClick()
        assertTrue(cleared == 1)
        assertTrue(removed == 1)
    }

    private fun capture(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dirs = listOf(
            File(context.getExternalFilesDir(null), "screenshots"),
            File("/data/local/tmp/bahnsen-screens"),
        )
        dirs.forEach { dir ->
            runCatching {
                dir.mkdirs()
                File(dir, "$name.png").outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun PhoneFrame(width: Int = 360, height: Int = 800, content: @androidx.compose.runtime.Composable () -> Unit) {
    BahnsenTheme {
        Box(Modifier.requiredSize(width.dp, height.dp)) { content() }
    }
}

private fun sampleSeries() = listOf(
    SeriesEntity("1 Peter", 42),
    SeriesEntity("A Course on Personal Holiness", 19),
    SeriesEntity("A Disciple of Christ", 8),
    SeriesEntity("A Godly Attitude", 4),
    SeriesEntity("A Short Synopsis of Van Til", 4),
    SeriesEntity("Aim of Apologetics", 11),
    SeriesEntity("Brief Synopsis of Theonomy", 2),
)

private fun sampleHistory() = (1..6).map { i ->
    ContinueItem(
        mp3Path = "hist/$i.mp3",
        seriesName = "What Professors Won't Tell You",
        title = "$i – Sample lecture $i",
        saTitle = null,
        bibleText = null,
        positionMs = 30_000L * i,
        durationMs = 3_600_000L,
        completed = false,
        lastPlayedAt = 1_000L * i,
    )
}
