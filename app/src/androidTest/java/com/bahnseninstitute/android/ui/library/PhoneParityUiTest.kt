package com.bahnseninstitute.android.ui.library

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bahnseninstitute.android.data.local.ContinueItem
import com.bahnseninstitute.android.data.local.LessonWithProgress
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
import java.io.FileInputStream

@RunWith(AndroidJUnit4::class)
class PhoneParityUiTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun homeFitsPhoneAndExposesSearchPlayerToggle() {
        var clicks = 0
        var tab = PhoneTab.Search
        compose.setContent {
            var selected by remember { mutableStateOf(PhoneTab.Search) }
            tab = selected
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(phoneTab = selected),
                    series = sampleSeries(),
                    history = sampleHistory(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(
                        onShowIndex = { clicks++ },
                        onSelectPhoneTab = { selected = it },
                        onOpenSettings = { clicks++ },
                        onSearch = { clicks++ },
                        onClearSearch = { clicks++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.HEADER_TAB_PILL).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_SEARCH_TAB).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_PLAYER_TAB).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_LIST).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.HEADER_SPLIT).assertDoesNotExist()
        compose.onNode(hasContentDescription("SermonAudio", substring = true)).assertDoesNotExist()
        compose.onNodeWithTag("library.header.sa").assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.SEARCH_INPUT).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SEARCH_SUBMIT).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.SEARCH_CLEAR).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.CONTINUE_CARD).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.INDEX_CARD).assertIsDisplayed()
        compose.onAllNodesWithTag(LibraryTags.INDEX_SERIES)[0].assertIsDisplayed()
        assertHeaderButtonsOnScreen(
            LibraryTags.HEADER_SEARCH_TAB,
            LibraryTags.HEADER_PLAYER_TAB,
            LibraryTags.HEADER_LIST,
            LibraryTags.HEADER_SETTINGS,
        )
        capture("01-search-home")
        compose.onNodeWithTag(LibraryTags.HEADER_PLAYER_TAB).performClick()
        compose.waitForIdle()
        assertTrue("header/search buttons must fire", clicks >= 4)
        assertTrue("PLAYER tab must be selectable", tab == PhoneTab.Player)
        compose.onNodeWithTag(LibraryTags.HEADER_SEARCH_TAB).performClick()
        compose.waitForIdle()
        assertTrue("SEARCH tab must be selectable", tab == PhoneTab.Search)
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
        assertTrue(cleared)
    }

    @Test
    fun dockedMiniPlayerHasPlayOnlyAndOpensPlayerTab() {
        var openedPlayer = false
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(phoneTab = PhoneTab.Search),
                    series = sampleSeries(),
                    history = sampleHistory().take(2),
                    nowPlaying = samplePlaying(isPlaying = false),
                    openedLessons = emptyList(),
                    actions = LibraryActions(onSelectPhoneTab = { if (it == PhoneTab.Player) openedPlayer = true }),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.MINI_DOCK).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_SEEK).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_BACK).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_PLAY).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.INDEX_CARD).assertIsDisplayed()
        compose.onAllNodesWithTag(LibraryTags.INDEX_SERIES)[0].assertIsDisplayed()
        assertHeaderButtonsOnScreen(
            LibraryTags.HEADER_SEARCH_TAB,
            LibraryTags.HEADER_PLAYER_TAB,
            LibraryTags.HEADER_LIST,
            LibraryTags.HEADER_SETTINGS,
        )
        capture("02-search-miniplayer")
        compose.onNodeWithTag(LibraryTags.MINI_EXPAND).performClick()
        assertTrue("tapping mini-player opens PLAYER tab", openedPlayer)
    }

    @Test
    fun expandedPlayerControlsDoNotOverlapSeekbar() {
        var play = 0
        var enhance = 0
        var skip = 0
        var read = 0
        var back = 0
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = playerUi(),
                    series = sampleSeries(),
                    history = sampleHistory().take(1),
                    nowPlaying = samplePlaying(isPlaying = true),
                    openedLessons = sampleLessons(),
                    actions = LibraryActions(
                        onPlayPause = { play++ },
                        onToggleEnhance = { enhance++ },
                        onSeekBack = { skip++ },
                        onSeekForward = { skip++ },
                        onToggleReadMode = { read++ },
                        onSelectPhoneTab = { if (it == PhoneTab.Search) back++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.STAGE).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.MINI_DOCK).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_BACK_SEARCH).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_BACK).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_FORWARD).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_PLAY).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_VIEW).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_FONT_MINUS).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_FONT_PLUS).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_SPEED).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_SEEK).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.BIBLE_MODE).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.BIBLE_DOCK).assertIsDisplayed()
        assertPlayerControlsClearOfSeekbar()
        assertNoVerticalOverlap(LibraryTags.PLAYER_CONTROLS, LibraryTags.PLAYER_SEEK)
        assertNoVerticalOverlap(LibraryTags.PLAYER_SEEK, LibraryTags.PLAYER_SUBTITLE)
        assertHeaderButtonsOnScreen(
            LibraryTags.HEADER_SEARCH_TAB,
            LibraryTags.HEADER_PLAYER_TAB,
            LibraryTags.HEADER_LIST,
            LibraryTags.HEADER_SETTINGS,
        )
        capture("03-player-stage")
        compose.onNodeWithTag(LibraryTags.PLAYER_BACK_SEARCH).performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_BACK).performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_FORWARD).performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_PLAY).performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_VIEW).performClick()
        assertTrue(play == 1)
        assertTrue(enhance == 1)
        assertTrue(skip == 2)
        assertTrue(read == 1)
        assertTrue(back == 1)
    }

    @Test
    fun darkPlayerAndBibleDockButtonsWork() {
        var play = 0
        var enhance = 0
        var skip = 0
        var read = 0
        var bible = 0
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = playerUi(),
                    series = sampleSeries(),
                    history = sampleHistory().take(1),
                    nowPlaying = samplePlaying(isPlaying = true),
                    openedLessons = sampleLessons(),
                    actions = LibraryActions(
                        onPlayPause = { play++ },
                        onToggleEnhance = { enhance++ },
                        onSeekBack = { skip++ },
                        onSeekForward = { skip++ },
                        onToggleReadMode = { read++ },
                        onSetBibleExpanded = { bible++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.STAGE).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_BACK).assertIsDisplayed().performClick()
        compose.onAllNodesWithTag(LibraryTags.PLAYER_PLAY)[0].assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_FORWARD).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_VIEW).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.BIBLE_MODE).assertIsDisplayed().performClick()
        assertPlayerControlsClearOfSeekbar()
        compose.onNodeWithTag(LibraryTags.PLAYER_SPEED).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.BIBLE_TRANSLATION).assertIsDisplayed().performClick()
        assertTrue(play == 1)
        assertTrue(enhance == 1)
        assertTrue(skip == 2)
        assertTrue(read == 1)
        assertTrue(bible == 1)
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
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(Color.White)
                                        .padding(24.dp)
                                        .testTag(LibraryTags.SETTINGS_SHEET),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text("Settings", fontSize = 20.sp)
                                    Button(
                                        onClick = {},
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag(LibraryTags.SETTINGS_CHECK),
                                    ) { Text("Check for updates") }
                                }
                            }
                        }
                    },
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS).performClick()
        compose.onNodeWithTag(LibraryTags.SETTINGS_CHECK).assertIsDisplayed()
        capture("04-settings")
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

    private fun assertPlayerControlsClearOfSeekbar() {
        val seek = compose.onNodeWithTag(LibraryTags.PLAYER_SEEK).getUnclippedBoundsInRoot()
        val controlTags = listOf(
            LibraryTags.PLAYER_CONTROLS,
            LibraryTags.PLAYER_SKIP_BACK,
            LibraryTags.PLAYER_SKIP_FORWARD,
            LibraryTags.PLAYER_ENHANCE,
        )
        controlTags.forEach { tag ->
            val bounds = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            val clear = bounds.bottom <= seek.top || seek.bottom <= bounds.top
            assertTrue(
                "$tag overlaps seekbar: control=${bounds.top}..${bounds.bottom} seek=${seek.top}..${seek.bottom}",
                clear,
            )
        }
    }

    private fun assertNoVerticalOverlap(upperTag: String, lowerTag: String) {
        val upper = compose.onNodeWithTag(upperTag).getUnclippedBoundsInRoot()
        val lower = compose.onNodeWithTag(lowerTag).getUnclippedBoundsInRoot()
        assertTrue(
            "$upperTag (bottom=${upper.bottom}) overlaps $lowerTag (top=${lower.top})",
            upper.bottom <= lower.top,
        )
    }

    private fun assertHeaderButtonsOnScreen(vararg tags: String) {
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val bounds = tags.map { it to compose.onNodeWithTag(it).getUnclippedBoundsInRoot() }
        bounds.forEach { (tag, box) ->
            assertTrue("$tag clips off left of root", box.left >= root.left - 1.dp)
            assertTrue("$tag clips off right of root", box.right <= root.right + 1.dp)
            assertTrue("$tag clips off top of root", box.top >= root.top - 1.dp)
            assertTrue("$tag clips off bottom of root", box.bottom <= root.bottom + 1.dp)
            assertTrue("$tag has empty bounds", box.right > box.left && box.bottom > box.top)
        }
        for (i in bounds.indices) {
            for (j in i + 1 until bounds.size) {
                assertTrue(
                    "${bounds[i].first} overlaps ${bounds[j].first}",
                    !rectsOverlap(bounds[i].second, bounds[j].second),
                )
            }
        }
    }

    private fun rectsOverlap(a: DpRect, b: DpRect): Boolean {
        return a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        dismissAnrDialogs()
        val dest = "$SCREENSHOT_DIR/$name.png"
        shell("mkdir -p $SCREENSHOT_DIR")
        Thread.sleep(400)
        dismissAnrDialogs()
        shell("screencap -p $dest")
        val listing = shell("ls -l $dest")
        assertTrue("screenshot was not written to $dest\n$listing", listing.contains("$name.png"))
    }

    private fun dismissAnrDialogs() {
        shell("am force-stop com.google.android.apps.nexuslauncher")
        shell("am force-stop com.android.launcher3")
        clickTextIfPresent("Wait")
        clickTextIfPresent("OK")
    }

    private fun clickTextIfPresent(text: String) {
        val root = InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow ?: return
        try {
            val matches = root.findAccessibilityNodeInfosByText(text).orEmpty()
            for (node in matches) {
                val target = when {
                    node.isClickable -> node
                    node.parent?.isClickable == true -> node.parent
                    else -> null
                }
                target?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
        } catch (_: RuntimeException) {
        }
    }

    private fun shell(command: String): String {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        try {
            return FileInputStream(pfd.fileDescriptor).use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            pfd.close()
        }
    }
}

private const val SCREENSHOT_DIR = "/sdcard/Download/bahnsen-screenshots"

@androidx.compose.runtime.Composable
private fun PhoneFrame(content: @androidx.compose.runtime.Composable () -> Unit) {
    BahnsenTheme {
        Box(Modifier.fillMaxSize()) { content() }
    }
}

private fun playerUi() = LibraryUiState(
    phoneTab = PhoneTab.Player,
    stageExpanded = true,
    readMode = true,
    cues = listOf(
        SrtCue(1, 0, 2_000, "What's up, a word of prayer?"),
        SrtCue(2, 2_000, 4_000, "Our Father, we thank You for who You are,"),
    ),
    passage = PassageDto(
        book = "Revelation",
        chapter = 1,
        verse = 1,
        label = "Revelation chapter 1",
        translation = "NKJV",
        verses = listOf(
            PassageVerseDto(1, text = "The Revelation of Jesus Christ."),
            PassageVerseDto(2, text = "who bore witness to the word of God"),
        ),
    ),
    book = "Revelation",
    chapter = 1,
    verse = 1,
)

private fun samplePlaying(isPlaying: Boolean = false) = NowPlaying(
    mp3Path = "revelation/1.mp3",
    title = "Revelation chapter 1 verse 4-6",
    seriesName = "Revelation Sermon Series",
    hasMedia = true,
    isPlaying = isPlaying,
    positionMs = 0,
    durationMs = 3_215_000,
    lessonIndex = 2,
)

private fun sampleLessons() = listOf(
    LessonWithProgress(
        mp3Path = "revelation/1.mp3",
        seriesName = "Revelation Sermon Series",
        indexInSeries = 1,
        title = "Revelation 1:1-3",
        saTitle = null,
        bibleText = null,
        sermonPage = null,
        positionMs = 0,
        durationMs = 2_364_000,
        completed = false,
        lastPlayedAt = null,
    ),
)

private fun sampleSeries() = listOf(
    SeriesEntity("1 Peter", 42),
    SeriesEntity("A Course on Personal Holiness", 19),
    SeriesEntity("Brief Synopsis of Theonomy", 2),
    SeriesEntity("Blessings & Curses of Covenant", 6),
    SeriesEntity("Call to Consecration", 4),
    SeriesEntity("Calvin's Institutes", 80),
    SeriesEntity("Revelation Sermon Series", 63),
)

private fun sampleHistory() = (1..6).map { i ->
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
