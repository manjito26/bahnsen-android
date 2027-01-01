package com.bahnseninstitute.android.ui.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import android.content.res.Configuration
import java.util.Locale
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiSelector
import org.junit.BeforeClass
import com.bahnseninstitute.android.R
import com.bahnseninstitute.android.data.local.ContinueItem
import com.bahnseninstitute.android.data.local.LessonWithProgress
import com.bahnseninstitute.android.data.local.OfflineMediaEntity
import com.bahnseninstitute.android.data.local.SeriesEntity
import com.bahnseninstitute.android.data.offline.AutoCacheLimit
import com.bahnseninstitute.android.data.remote.PassageDto
import com.bahnseninstitute.android.data.remote.PassageVerseDto
import com.bahnseninstitute.android.data.remote.SearchHit
import com.bahnseninstitute.android.data.remote.SearchResults
import com.bahnseninstitute.android.data.srt.SrtCue
import com.bahnseninstitute.android.data.update.AppUpdater
import com.bahnseninstitute.android.data.update.LatestRelease
import com.bahnseninstitute.android.data.update.UpdateUiState
import com.bahnseninstitute.android.player.NowPlaying
import com.bahnseninstitute.android.ui.language.AppLanguage
import com.bahnseninstitute.android.ui.language.AppLanguageOption
import com.bahnseninstitute.android.ui.settings.SettingsAboutHeader
import com.bahnseninstitute.android.ui.settings.SettingsLibraryHostItem
import com.bahnseninstitute.android.ui.settings.SettingsOfflineStorageCard
import com.bahnseninstitute.android.ui.settings.SettingsUpdateSection
import com.bahnseninstitute.android.ui.theme.BahnsenTheme
import com.bahnseninstitute.android.ui.theme.Portal
import com.bahnseninstitute.android.ui.update.UpdateBanner
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream

@RunWith(AndroidJUnit4::class)
class PhoneParityUiTest {

    @get:Rule
    val compose = createComposeRule()

    @After
    fun resetApplicationLocales() {
        AppLanguage.apply(AppLanguageOption.System)
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun hideBackgroundAnrs() {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            listOf(
                "settings put secure anr_show_background 0",
                "settings put global anr_show_background 0",
                "am force-stop com.google.android.apps.nexuslauncher",
                "am force-stop com.android.launcher3",
            ).forEach { cmd ->
                automation.executeShellCommand(cmd).close()
            }
        }
    }

    @Test
    fun spanishLocaleShowsBuscaAndOir() {
        compose.setContent {
            SpanishPhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(phoneTab = PhoneTab.Search),
                    series = sampleSeries(),
                    history = sampleHistory(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.HEADER_SEARCH_TAB).assertIsDisplayed()
        compose.onNode(hasText("BUSCA")).assertIsDisplayed()
        compose.onNode(hasText("OÍR")).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE).assertDoesNotExist()
        assertHeaderSingleRowBrandAndNav()
        val continueTitle = compose.onNodeWithTag(LibraryTags.CONTINUE_TITLE).getUnclippedBoundsInRoot()
        val continueMeta = compose.onNodeWithTag(LibraryTags.CONTINUE_META).getUnclippedBoundsInRoot()
        val indexCount = compose.onNodeWithTag(LibraryTags.INDEX_COUNT).getUnclippedBoundsInRoot()
        assertTrue(
            "Seguir escuchando should be ~16sp tall, was ${continueTitle.bottom - continueTitle.top}",
            continueTitle.bottom - continueTitle.top >= 16.dp,
        )
        assertTrue(
            "conferencias meta should be ~13sp tall, was ${continueMeta.bottom - continueMeta.top}",
            continueMeta.bottom - continueMeta.top >= 13.dp,
        )
        assertTrue(
            "Index count should be ~13sp tall, was ${indexCount.bottom - indexCount.top}",
            indexCount.bottom - indexCount.top >= 13.dp,
        )
        compose.onNode(hasText("Seguir escuchando")).assertIsDisplayed()
        compose.onNode(hasText("Borrar")).assertIsDisplayed()
        capture("07-search-home-es")
        capture("search-home-es")
    }

    @Test
    fun gearLongPressOpensLanguagePickerAndSpanishShowsBusca() {
        compose.setContent {
            var locale by remember { mutableStateOf(Locale.US) }
            val base = LocalContext.current
            val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
            val ctx = remember(locale) { base.createConfigurationContext(config) }
            CompositionLocalProvider(
                LocalContext provides ctx,
                LocalConfiguration provides config,
            ) {
                PhoneFrame {
                    LibraryContent(
                        ui = LibraryUiState(phoneTab = PhoneTab.Search),
                        series = sampleSeries(),
                        history = sampleHistory(),
                        nowPlaying = NowPlaying(),
                        openedLessons = emptyList(),
                        actions = LibraryActions(
                            onMediaLanguageChanged = {
                                // AppCompatDelegate.setApplicationLocales is async and does not
                                // recreate this compose-test host, so drive strings via LocalContext.
                                locale = Locale("es")
                            },
                        ),
                    )
                }
            }
        }
        compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.HEADER_SEARCH_TAB).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS)
            .assertIsDisplayed()
            .assert(hasContentDescription("Settings"))
        compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForIdle()
        fun esNodes() = compose.onAllNodesWithTag(
            LibraryTags.HEADER_LANGUAGE_ES,
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
        if (esNodes().isEmpty()) {
            compose.runOnIdle {
                val node = compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS).fetchSemanticsNode()
                val changeLanguage = node.config
                    .getOrNull(SemanticsActions.CustomActions)
                    .orEmpty()
                    .firstOrNull { it.label.contains("language", ignoreCase = true) }
                checkNotNull(changeLanguage) { "gear is missing Change language accessibility action" }
                check(changeLanguage.action()) { "Change language action returned false" }
            }
            compose.waitForIdle()
        }
        if (esNodes().isEmpty()) {
            compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS).performTouchInput { longClick() }
            compose.waitForIdle()
        }
        compose.waitUntil(8_000) { esNodes().isNotEmpty() }
        compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE_MENU, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE_SYSTEM, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE_EN, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE_ES, useUnmergedTree = true).assertExists()
        compose.onNode(hasText("System default"), useUnmergedTree = true).assertExists()
        compose.onNode(hasText("English"), useUnmergedTree = true).assertExists()
        compose.onNode(hasText("Español"), useUnmergedTree = true).assertExists()
        capture("09-language-picker")
        fun clickIfHasOnClick(node: androidx.compose.ui.test.SemanticsNodeInteraction): Boolean {
            return try {
                node.performSemanticsAction(SemanticsActions.OnClick)
                true
            } catch (_: AssertionError) {
                false
            } catch (_: IllegalStateException) {
                false
            }
        }
        val clickedEs = clickIfHasOnClick(compose.onNode(hasText("Español"))) ||
            clickIfHasOnClick(compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE_ES)) ||
            clickIfHasOnClick(
                compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE_ES, useUnmergedTree = true),
            )
        assertTrue("Español in the language picker should be clickable", clickedEs)
        compose.waitForIdle()
        compose.waitUntil(8_000) {
            compose.onAllNodesWithText("BUSCA").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("BUSCA")).assertIsDisplayed()
        compose.onNode(hasText("OÍR")).assertIsDisplayed()
    }

    @Test
    fun spanishPlayerHidesEnhanceAndShowsRolalo() {
        compose.setContent {
            SpanishPhoneFrame {
                LibraryContent(
                    ui = playerUi(),
                    series = sampleSeries(),
                    history = sampleHistory().take(1),
                    nowPlaying = samplePlaying(isPlaying = false).copy(v2AudioAvailable = true),
                    openedLessons = sampleLessons(),
                    actions = LibraryActions(),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_AUDIO_PILL).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_ORIGINAL).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_RENDERED).assertDoesNotExist()
        compose.onNode(hasText("Rólalo")).assertIsDisplayed()
        compose.onNode(hasText("← Busca")).assertIsDisplayed()
        compose.onNode(hasText("OÍR")).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE_READ).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE).assertDoesNotExist()
        compose.onNode(hasText("Lista")).assertIsDisplayed()
        assertNoBibleDock()
        capture("08-player-es")
    }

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
        compose.onNodeWithTag(LibraryTags.HEADER_TITLE).assertIsDisplayed()
        compose.onNode(hasText("The Bahnsen Institute")).assertIsDisplayed()
        compose.onNode(hasText("GREG BAHNSEN COLLECTION")).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_VERSION).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE).assertDoesNotExist()
        assertHeaderSingleRowBrandAndNav()
        compose.onNodeWithTag(LibraryTags.HEADER_SEARCH_TAB).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_PLAYER_TAB).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_LIST).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.HEADER_SPLIT).assertDoesNotExist()
        assertNoSermonAudioUi()
        assertNoDownloadOnPhone()
        compose.onNodeWithTag(LibraryTags.SEARCH_INPUT).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SEARCH_SUBMIT).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.SEARCH_CLEAR).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.CONTINUE_CARD).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.INDEX_CARD).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.OFFLINE_FILTER).assertIsDisplayed()
        compose.onAllNodesWithTag(LibraryTags.INDEX_SERIES)[0].assertIsDisplayed()
        assertNoBooksSection()
        assertHeaderButtonsOnScreen(
            LibraryTags.HEADER_SEARCH_TAB,
            LibraryTags.HEADER_PLAYER_TAB,
            LibraryTags.HEADER_LIST,
            LibraryTags.HEADER_SETTINGS,
        )
        capture("01-search-home")
        capture("search-home-en")
        compose.onNodeWithTag(LibraryTags.HEADER_PLAYER_TAB).performClick()
        compose.waitForIdle()
        assertTrue("header/search buttons must fire", clicks >= 4)
        assertTrue("PLAYER tab must be selectable", tab == PhoneTab.Player)
        compose.onNodeWithTag(LibraryTags.STAGE_READ).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE_CAPTION).assertDoesNotExist()
        compose.onNode(hasText("Caption stage")).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_VIEW).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_SEARCH_TAB).performClick()
        compose.waitForIdle()
        assertTrue("SEARCH tab must be selectable", tab == PhoneTab.Search)
    }

    @Test
    fun readModeIsDefaultOnLaunch() {
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(phoneTab = PhoneTab.Player, stageExpanded = true),
                    series = sampleSeries(),
                    history = sampleHistory().take(1),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(),
                )
            }
        }
        assertTrue("LibraryUiState defaults to Read mode", LibraryUiState().readMode)
        compose.onNodeWithTag(LibraryTags.STAGE).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE_READ).assertIsDisplayed()
        compose.onNode(hasText("Search or select a series to play.")).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE_CAPTION).assertDoesNotExist()
        compose.onNode(hasText("Caption stage")).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_VIEW).assertIsDisplayed()
    }

    @Test
    fun viewToggleSwitchesReadModeToCaptionAndBack() {
        compose.setContent {
            var readMode by remember { mutableStateOf(LibraryUiState().readMode) }
            PhoneFrame {
                LibraryContent(
                    ui = playerUi().copy(readMode = readMode),
                    series = sampleSeries(),
                    history = sampleHistory().take(1),
                    nowPlaying = samplePlaying(isPlaying = true),
                    openedLessons = sampleLessons(),
                    actions = LibraryActions(onToggleReadMode = { readMode = !readMode }),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.STAGE_READ).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE_CAPTION).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_VIEW).assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.STAGE_CAPTION).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE_READ).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_VIEW).assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.STAGE_READ).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE_CAPTION).assertDoesNotExist()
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
        assertNoSermonAudioUi()
        assertNoDownloadOnPhone()
        assertNoBooksSection()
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
        assertNoDownloadOnPhone()
        assertNoSermonAudioUi()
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
        assertNoDownloadOnPhone()
        assertNoSermonAudioUi()
        compose.onNodeWithTag(LibraryTags.HEADER_SEARCH_TAB).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_BACK).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_FORWARD).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_PLAY).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_AUDIO_PILL).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_ORIGINAL).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_RENDERED).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_VIEW).assertIsDisplayed().performClick()
        assertNoDownloadOnPhone()
        compose.onNodeWithTag(LibraryTags.PLAYER_FONT_MINUS).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_FONT_PLUS).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_SPEED).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_SEEK).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_SAVE_OFFLINE).assertIsDisplayed()
        assertNoBibleDock()
        assertPlayerControlsClearOfSeekbar()
        assertNoVerticalOverlap(LibraryTags.PLAYER_SAVE_OFFLINE, LibraryTags.PLAYER_SEEK)
        assertNoVerticalOverlap(LibraryTags.PLAYER_CONTROLS, LibraryTags.PLAYER_SEEK)
        assertNoVerticalOverlap(LibraryTags.PLAYER_SUBTITLE, LibraryTags.PLAYER_SEEK)
        assertHeaderButtonsOnScreen(
            LibraryTags.HEADER_SEARCH_TAB,
            LibraryTags.HEADER_PLAYER_TAB,
            LibraryTags.HEADER_LIST,
            LibraryTags.HEADER_SETTINGS,
        )
        capture("03-player-stage")
        assertTrue(play == 1)
        assertTrue(enhance == 1)
        assertTrue(skip == 2)
        assertTrue(read == 1)
        assertTrue(back == 1)
    }

    @Test
    fun renderedModeHidesEnhanceAndGoldPillDoesNotOverlapSeekbar() {
        compose.setContent {
            var renderedOn by remember { mutableStateOf(true) }
            PhoneFrame {
                LibraryContent(
                    ui = playerUi(),
                    series = sampleSeries(),
                    history = sampleHistory().take(1),
                    nowPlaying = samplePlaying(isPlaying = true).copy(
                        v2AudioAvailable = true,
                        renderedAudioEnabled = renderedOn,
                    ),
                    openedLessons = sampleLessons(),
                    actions = LibraryActions(onToggleRenderedAudio = { renderedOn = !renderedOn }),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_AUDIO_PILL).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_RENDERED).assertIsDisplayed().assertIsSelected()
        compose.onNodeWithTag(LibraryTags.PLAYER_ORIGINAL).assertIsDisplayed().assertIsNotSelected()
        compose.onNode(hasText("Rendered")).assertIsDisplayed()
        compose.onNode(hasText("Original")).assertIsDisplayed()
        assertPlayerControlsClearOfSeekbar(includeEnhance = false)
        assertNoVerticalOverlap(LibraryTags.PLAYER_CONTROLS, LibraryTags.PLAYER_SEEK)
        assertNoVerticalOverlap(LibraryTags.PLAYER_SEEK, LibraryTags.PLAYER_AUDIO_PILL)
        assertNoVerticalOverlap(LibraryTags.PLAYER_SEEK, LibraryTags.PLAYER_RENDERED)
        assertNoVerticalOverlap(LibraryTags.PLAYER_SUBTITLE, LibraryTags.PLAYER_SEEK)

        compose.onNodeWithTag(LibraryTags.PLAYER_ORIGINAL).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.PLAYER_ORIGINAL).assertIsSelected()
        compose.onNodeWithTag(LibraryTags.PLAYER_RENDERED).assertIsNotSelected()
        assertPlayerControlsClearOfSeekbar()
        assertNoVerticalOverlap(LibraryTags.PLAYER_CONTROLS, LibraryTags.PLAYER_SEEK)
        assertNoVerticalOverlap(LibraryTags.PLAYER_SEEK, LibraryTags.PLAYER_AUDIO_PILL)

        compose.onNodeWithTag(LibraryTags.PLAYER_RENDERED).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_RENDERED).assertIsSelected()
        compose.onNodeWithTag(LibraryTags.PLAYER_ORIGINAL).assertIsNotSelected()
        assertPlayerControlsClearOfSeekbar(includeEnhance = false)
        assertNoVerticalOverlap(LibraryTags.PLAYER_SEEK, LibraryTags.PLAYER_AUDIO_PILL)
    }

    @Test
    fun phoneHidesDownloadTextInReadAndCaptionModes() {
        compose.setContent {
            var readMode by remember { mutableStateOf(true) }
            PhoneFrame {
                LibraryContent(
                    ui = playerUi().copy(readMode = readMode),
                    series = sampleSeries(),
                    history = sampleHistory().take(1),
                    nowPlaying = samplePlaying(isPlaying = true),
                    openedLessons = sampleLessons(),
                    actions = LibraryActions(onToggleReadMode = { readMode = !readMode }),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.STAGE).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE_READ).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE_CAPTION).assertDoesNotExist()
        assertNoDownloadOnPhone()
        assertNoSermonAudioUi()
        compose.onNodeWithTag(LibraryTags.PLAYER_VIEW).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.STAGE_CAPTION).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.STAGE_READ).assertDoesNotExist()
        assertNoDownloadOnPhone()
        assertNoSermonAudioUi()
    }

    @Test
    fun wideSplitViewKeepsDownloadTextInTransportRow() {
        compose.setContent {
            BahnsenTheme {
                Box(Modifier.requiredWidth(960.dp).requiredHeight(720.dp)) {
                    LibraryContent(
                        ui = playerUi().copy(phoneTab = PhoneTab.Search, viewMode = LibraryViewMode.Split),
                        series = sampleSeries(),
                        history = sampleHistory().take(1),
                        nowPlaying = samplePlaying(isPlaying = true).copy(
                            v2AudioAvailable = true,
                            renderedAudioEnabled = true,
                        ),
                        openedLessons = sampleLessons(),
                        actions = LibraryActions(),
                    )
                }
            }
        }
        compose.onNodeWithTag(LibraryTags.HEADER_SPLIT).assertExists()
        compose.onNodeWithTag(LibraryTags.HEADER_TITLE).assertExists()
        compose.onNode(hasText("The Bahnsen Institute")).assertExists()
        compose.onNode(hasText("GREG BAHNSEN COLLECTION")).assertExists()
        compose.onNode(hasText("V5.3")).assertExists()
        compose.onNode(hasText("Bahnsen Library")).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.PLAYER_DOWNLOAD).assertExists()
        compose.onNodeWithTag(LibraryTags.PLAYER_CONTROLS).assertExists()
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).assertDoesNotExist()
        compose.onNode(hasText("Rendered Audio")).assertExists()
        compose.onNode(hasText("Original Audio")).assertExists()
        assertNoSermonAudioUi()
    }

    @Test
    fun darkPlayerButtonsWorkWithoutScriptureReader() {
        var play = 0
        var enhance = 0
        var skip = 0
        var read = 0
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
                    ),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.STAGE).assertIsDisplayed()
        assertNoDownloadOnPhone()
        assertNoSermonAudioUi()
        assertNoBibleDock()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_BACK).assertIsDisplayed().performClick()
        compose.onAllNodesWithTag(LibraryTags.PLAYER_PLAY)[0].assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_SKIP_FORWARD).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_ENHANCE).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.PLAYER_VIEW).assertIsDisplayed().performClick()
        assertPlayerControlsClearOfSeekbar()
        compose.onNodeWithTag(LibraryTags.PLAYER_SPEED).assertIsDisplayed().performClick()
        assertNoBooksSection()
        assertTrue(play == 1)
        assertTrue(enhance == 1)
        assertTrue(skip == 2)
        assertTrue(read == 1)
    }

    @Test
    fun seriesListShowsLessonsAndPlay() {
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(openedSeries = "Zephaniah"),
                    series = sampleSeries() + SeriesEntity("Zephaniah", 5),
                    history = emptyList(),
                    nowPlaying = NowPlaying(),
                    openedLessons = sampleSeriesLessons(),
                    actions = LibraryActions(),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.INDEX_BACK).assertIsDisplayed()
        compose.onNode(hasText("When Is the Day of the LORD?")).assertIsDisplayed()
        compose.onAllNodesWithTag(LibraryTags.INDEX_LESSON)[0].assertIsDisplayed()
        assertNoBooksSection()
        assertNoSermonAudioUi()
        capture("05-series")
    }

    @Test
    fun indexHasNoBooksSection() {
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(),
                    series = sampleSeries(),
                    history = emptyList(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.INDEX_CARD).assertIsDisplayed()
        compose.onAllNodesWithTag(LibraryTags.INDEX_SERIES)[0].assertIsDisplayed()
        compose.onNode(hasText("MORE TO COME")).assertIsDisplayed()
        assertNoBooksSection()
    }

    @Test
    fun scriptureReaderIsHiddenOnPlayer() {
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = playerUi(),
                    series = sampleSeries(),
                    history = emptyList(),
                    nowPlaying = samplePlaying(isPlaying = true),
                    openedLessons = sampleLessons(),
                    actions = LibraryActions(),
                )
            }
        }
        assertNoBibleDock()
        compose.onNode(hasText("NKJV")).assertDoesNotExist()
        compose.onNode(hasText("WCF")).assertDoesNotExist()
        compose.onNode(hasText("Institutes")).assertDoesNotExist()
        assertNoBooksSection()
    }

    @Test
    fun settingsButtonOpensCheckForUpdates() {
        val updater = FakeAppUpdater(UpdateUiState.Idle)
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
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .background(Portal.Paper)
                                    .testTag(LibraryTags.SETTINGS_SHEET)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(Portal.HeaderSolid)
                                        .statusBarsPadding()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Text("Settings", color = Color.White)
                                }
                                SettingsAboutHeader(versionLabel = "Version 0.6.4 (17)")
                                SettingsLibraryHostItem()
                                SettingsUpdateSection(updater)
                            }
                        }
                    },
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS).performClick()
        compose.onNodeWithTag(LibraryTags.SETTINGS_SHEET).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SETTINGS_ABOUT).assertIsDisplayed()
        compose.onNode(hasText("Bahnsen Collection")).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SETTINGS_CHECK).assertIsDisplayed()
        assertNoSermonAudioUi()
    }

    @Test
    fun slimMainUpdateBarIsSingleRowWithUpdateNowAndNoThanks() {
        val updater = FakeAppUpdater(UpdateUiState.Available(sampleRelease()))
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(),
                    series = sampleSeries(),
                    history = emptyList(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(),
                    updaterSlot = { UpdateBanner(updater) },
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.UPDATE_BANNER).assertIsDisplayed()
        compose.onNode(hasText("v0.4.3 available")).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.UPDATE_NOW).assertIsDisplayed().performClick()
        compose.onNode(hasText("Skip")).assertDoesNotExist()
        compose.onNode(hasText("Later")).assertDoesNotExist()
        val bar = compose.onNodeWithTag(LibraryTags.UPDATE_BANNER).getUnclippedBoundsInRoot()
        assertTrue("update bar must stay slim, height=${bar.bottom - bar.top}", bar.bottom - bar.top <= 48.dp)
        assertTrue("Update now must start download", updater.downloadClicks == 1)
        compose.onNodeWithTag(LibraryTags.UPDATE_DISMISS).assertIsDisplayed().performClick()
        assertTrue("No thanks must dismiss the bar", updater.laterClicks == 1)
        compose.onNodeWithTag(LibraryTags.UPDATE_BANNER).assertDoesNotExist()
    }

    @Test
    fun settingsShowsUpdateNowAndInstallFlow() {
        val updater = FakeAppUpdater(UpdateUiState.Available(sampleRelease()))
        compose.setContent {
            PhoneFrame {
                SettingsUpdateSection(updater)
            }
        }
        compose.onNodeWithTag(LibraryTags.SETTINGS_CHECK).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SETTINGS_UPDATE_NOW).assertIsDisplayed().performClick()
        assertTrue("Settings Update now must download", updater.downloadClicks == 1)

        updater.set(UpdateUiState.Downloading(sampleRelease(), 40, 100))
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.SETTINGS_UPDATE_PROGRESS).assertIsDisplayed()
        compose.onAllNodesWithText("Downloading 40%").onFirst().assertIsDisplayed()

        updater.set(UpdateUiState.Verifying(sampleRelease()))
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.SETTINGS_UPDATE_PROGRESS).assertIsDisplayed()
        compose.onAllNodesWithText("Verifying SHA-256…").onFirst().assertIsDisplayed()

        updater.set(UpdateUiState.ReadyToInstall(sampleRelease(), File("app.apk")))
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.SETTINGS_INSTALL).assertIsDisplayed().performClick()
        assertTrue("Settings Install now must install", updater.installClicks == 1)

        updater.set(UpdateUiState.NeedsInstallPermission(sampleRelease(), File("app.apk")))
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTags.SETTINGS_ALLOW_UNKNOWN).assertIsDisplayed().performClick()
        assertTrue("Settings Allow unknown apps must call install()", updater.installClicks == 2)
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
        assertNoSermonAudioUi()
        compose.onNodeWithTag(LibraryTags.CONTINUE_CLEAR).performClick()
        compose.onAllNodesWithTag(LibraryTags.CONTINUE_REMOVE, useUnmergedTree = true)[0].performClick()
        assertTrue(cleared == 1)
        assertTrue(removed == 1)
    }

    @Test
    fun offlineFilterListsCachedLectures() {
        var toggled = false
        var saved = 0
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(
                        offlineFilter = true,
                        offlineLectures = listOf(sampleOffline()),
                    ),
                    series = sampleSeries(),
                    history = emptyList(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(
                        onToggleOfflineFilter = { toggled = true },
                        onSaveOffline = { _, _, _ -> saved++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.OFFLINE_FILTER).assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.OFFLINE_ROW).assertIsDisplayed()
        compose.onNode(hasText("Theonomy", substring = true)).assertIsDisplayed()
        compose.onNode(hasText("No lectures cached yet")).assertDoesNotExist()
        assertTrue(toggled)
        assertTrue(saved == 0)
        assertNoSermonAudioUi()
    }

    @Test
    fun optimisticOnlineShowsCachedIndexWithoutOfflineBanner() {
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(networkOffline = false),
                    series = sampleSeries(),
                    history = sampleHistory(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.INDEX_CARD).assertIsDisplayed()
        compose.onNode(hasText("1 Peter")).assertIsDisplayed()
        compose.onNode(hasText("Continue Listening")).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.OFFLINE_BANNER).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE).assertDoesNotExist()
    }

    @Test
    fun confirmedOfflineKeepsCachedIndexVisible() {
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(networkOffline = true, offlineFilter = false),
                    series = sampleSeries(),
                    history = sampleHistory(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.OFFLINE_BANNER).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.INDEX_CARD).assertIsDisplayed()
        compose.onNode(hasText("1 Peter")).assertIsDisplayed()
        compose.onNode(hasText("A Course on Personal Holiness")).assertIsDisplayed()
        compose.onNode(hasText("No lectures cached yet")).assertDoesNotExist()
    }

    @Test
    fun networkOfflineShowsBannerAndOfflineLibrary() {
        compose.setContent {
            PhoneFrame {
                LibraryContent(
                    ui = LibraryUiState(networkOffline = true, offlineFilter = true),
                    series = sampleSeries(),
                    history = emptyList(),
                    nowPlaying = NowPlaying(),
                    openedLessons = emptyList(),
                    actions = LibraryActions(),
                )
            }
        }
        compose.onNodeWithTag(LibraryTags.OFFLINE_BANNER).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.OFFLINE_PILL).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.HEADER_LIST).assertIsDisplayed()
        compose.onNode(hasText("No lectures cached yet")).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.OFFLINE_FILTER).assertIsDisplayed()
        assertNoSermonAudioUi()
        assertNoDownloadOnPhone()
    }

    @Test
    fun settingsShowsBahnsenCollectionAboutHeader() {
        val updater = FakeAppUpdater(UpdateUiState.Idle)
        compose.setContent {
            PhoneFrame {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Portal.Paper)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(Portal.HeaderSolid)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text("Settings", color = Color.White)
                    }
                    SettingsAboutHeader(versionLabel = "Version 0.6.4 (17)")
                    SettingsLibraryHostItem()
                    SettingsUpdateSection(updater)
                    SettingsOfflineStorageCard(
                        usageLabel = "3 lectures · 128 MB",
                        autoCache = true,
                        keepIndefinitely = false,
                        limit = AutoCacheLimit.GB_1,
                        onAutoCacheChange = {},
                        onKeepIndefinitelyChange = {},
                        onLimitChange = {},
                        onClearAutoCache = {},
                        onClearAll = {},
                    )
                }
            }
        }
        compose.onNodeWithTag(LibraryTags.SETTINGS_ABOUT).assertIsDisplayed()
        compose.onNode(hasText("Bahnsen Collection")).assertIsDisplayed()
        compose.onNode(hasText("Version 0.6.4 (17)")).assertIsDisplayed()
        compose.onNode(hasText("Check for updates")).assertIsDisplayed()
        compose.onNode(hasText("Bahnsen Library")).assertDoesNotExist()
        capture("04-settings")
    }

    @Test
    fun crestLauncherIconPreview() {
        compose.setContent {
            BahnsenTheme {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Portal.HeaderSolid),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painterResource(R.drawable.logo_shield_gold),
                        contentDescription = "Bahnsen Collection",
                        modifier = Modifier.size(200.dp),
                    )
                }
            }
        }
        compose.onNode(hasContentDescription("Bahnsen Collection")).assertIsDisplayed()
        capture("06-crest-preview")
    }

    @Test
    fun launcherShowsCrestInAppDrawer() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        dismissAnrDialogs(killLauncher = true)
        device.pressHome()
        Thread.sleep(2_000)
        dismissAnrDialogs(killLauncher = false)
        val width = device.displayWidth
        val height = device.displayHeight
        device.swipe(width / 2, (height * 0.92).toInt(), width / 2, (height * 0.12).toInt(), 25)
        Thread.sleep(1_500)
        var app = device.findObject(UiSelector().textContains("Bahnsen"))
        if (!app.waitForExists(3_000)) {
            val search = device.findObject(UiSelector().className("android.widget.EditText"))
            if (search.waitForExists(2_000)) {
                search.click()
                search.setText("Bahnsen")
            } else {
                device.click(width / 2, (height * 0.08).toInt())
                Thread.sleep(400)
                device.executeShellCommand("input text Bahnsen")
            }
            Thread.sleep(1_500)
            app = device.findObject(UiSelector().textContains("Bahnsen"))
        }
        if (!app.waitForExists(3_000)) {
            device.executeShellCommand(
                "am start -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:com.bahnseninstitute.android.debug",
            )
            Thread.sleep(2_000)
            app = device.findObject(UiSelector().textContains("Bahnsen"))
        }
        assertTrue(
            "Bahnsen Collection crest must appear in the app drawer, search, or app info",
            app.waitForExists(5_000),
        )
        capture("06-launcher-icon")
    }

    @Test
    fun settingsShowsCollectionLibraryHost() {
        compose.setContent {
            PhoneFrame {
                SettingsLibraryHostItem()
            }
        }
        compose.onNodeWithTag(LibraryTags.SETTINGS_LIBRARY).assertIsDisplayed()
        compose.onNode(hasText("Library")).assertIsDisplayed()
        compose.onNode(hasText("www.bahnseninstitute.com/collection")).assertIsDisplayed()
        compose.onNode(hasText("portal.ascensionkirk.com/bahnsen")).assertDoesNotExist()
    }

    @Test
    fun settingsShowsOfflineStorageSection() {
        var clearedCache = 0
        var clearedAll = 0
        compose.setContent {
            var auto by remember { mutableStateOf(true) }
            var keep by remember { mutableStateOf(false) }
            PhoneFrame {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    SettingsOfflineStorageCard(
                        usageLabel = "3 lectures · 128 MB",
                        autoCache = auto,
                        keepIndefinitely = keep,
                        limit = AutoCacheLimit.GB_1,
                        onAutoCacheChange = { auto = it },
                        onKeepIndefinitelyChange = { keep = it },
                        onLimitChange = {},
                        onClearAutoCache = { clearedCache++ },
                        onClearAll = { clearedAll++ },
                    )
                }
            }
        }
        compose.onNodeWithTag(LibraryTags.SETTINGS_OFFLINE).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SETTINGS_OFFLINE_USAGE).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("3 lectures · 128 MB")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SETTINGS_OFFLINE_AUTO).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SETTINGS_OFFLINE_KEEP).performScrollTo().assertIsDisplayed().assertIsOff()
        compose.onNode(hasText("Keep cached lectures indefinitely")).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Cached lectures expire after 7 days")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SETTINGS_OFFLINE_KEEP).performClick().assertIsOn()
        compose.onNode(hasText("Cached lectures never expire automatically")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SETTINGS_OFFLINE_KEEP).performClick().assertIsOff()
        compose.onNode(hasText("Cached lectures expire after 7 days")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SETTINGS_OFFLINE_LIMIT).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.SETTINGS_OFFLINE_CLEAR_CACHE).performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithTag(LibraryTags.SETTINGS_OFFLINE_CLEAR_ALL).performScrollTo().assertIsDisplayed().performClick()
        assertTrue(clearedCache == 1)
        assertTrue(clearedAll == 1)
        compose.onNode(hasText("GET /playback", substring = true)).assertDoesNotExist()
    }

    private fun assertNoDownloadOnPhone() {
        compose.onNodeWithTag(LibraryTags.PLAYER_DOWNLOAD).assertDoesNotExist()
    }

    private fun assertNoSermonAudioUi() {
        compose.onNode(hasContentDescription("SermonAudio", substring = true, ignoreCase = true)).assertDoesNotExist()
        compose.onNode(hasText("SermonAudio", substring = true, ignoreCase = true)).assertDoesNotExist()
        compose.onNode(hasText("sermonaudio.com", substring = true, ignoreCase = true)).assertDoesNotExist()
        compose.onNodeWithTag("library.header.sa").assertDoesNotExist()
    }

    private fun assertNoBibleDock() {
        compose.onNodeWithTag(LibraryTags.BIBLE_DOCK).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.BIBLE_MODE).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.BIBLE_TRANSLATION).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.BIBLE_BOOK).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.BIBLE_CHAPTER).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.BIBLE_VERSE).assertDoesNotExist()
    }

    private fun assertNoBooksSection() {
        compose.onNodeWithTag(LibraryTags.INDEX_BOOKS).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.BIBLE_PANEL_BOOKS).assertDoesNotExist()
        compose.onNode(hasText("Books")).assertDoesNotExist()
        compose.onNode(hasText("BOOKS")).assertDoesNotExist()
        compose.onNode(hasText("Bahnsen Books")).assertDoesNotExist()
    }

    private fun assertPlayerControlsClearOfSeekbar(includeEnhance: Boolean = true) {
        val seek = compose.onNodeWithTag(LibraryTags.PLAYER_SEEK).getUnclippedBoundsInRoot()
        val controlTags = buildList {
            add(LibraryTags.PLAYER_CONTROLS)
            add(LibraryTags.PLAYER_SKIP_BACK)
            add(LibraryTags.PLAYER_SKIP_FORWARD)
            if (includeEnhance) add(LibraryTags.PLAYER_ENHANCE)
        }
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

    private fun assertHeaderSingleRowBrandAndNav() {
        val header = compose.onNodeWithTag(LibraryTags.HEADER).getUnclippedBoundsInRoot()
        val brand = compose.onNodeWithTag(LibraryTags.HEADER_BRAND).getUnclippedBoundsInRoot()
        val title = compose.onNodeWithTag(LibraryTags.HEADER_TITLE).getUnclippedBoundsInRoot()
        val subtitle = compose.onNodeWithTag(LibraryTags.HEADER_SUBTITLE).getUnclippedBoundsInRoot()
        val list = compose.onNodeWithTag(LibraryTags.HEADER_LIST).getUnclippedBoundsInRoot()
        val settings = compose.onNodeWithTag(LibraryTags.HEADER_SETTINGS).getUnclippedBoundsInRoot()
        val search = compose.onNodeWithTag(LibraryTags.HEADER_SEARCH_TAB).getUnclippedBoundsInRoot()
        fun centerY(box: DpRect) = (box.top + box.bottom) / 2
        val brandCenter = centerY(brand)
        fun alignedWithBrand(name: String, box: DpRect) {
            val delta = kotlin.math.abs((centerY(box) - brandCenter).value)
            assertTrue(
                "$name vertical center must match crest/title (brandCenter=$brandCenter ${name}Center=${centerY(box)} delta=$delta)",
                delta <= 3f,
            )
        }
        alignedWithBrand("List", list)
        alignedWithBrand("Settings", settings)
        compose.onNodeWithTag(LibraryTags.HEADER_LANGUAGE).assertDoesNotExist()
        compose.onNodeWithTag(LibraryTags.HEADER_TITLE)
            .assert(hasText("The Bahnsen Institute"))
        compose.onNodeWithTag(LibraryTags.HEADER_SUBTITLE)
            .assert(hasText("GREG BAHNSEN COLLECTION"))
        val listH = list.bottom - list.top
        val settingsH = settings.bottom - settings.top
        assertTrue(
            "Header controls must share height (list=$listH settings=$settingsH)",
            kotlin.math.abs(listH.value - settingsH.value) <= 2f,
        )
        val gapListSettings = settings.left - list.right
        assertTrue(
            "Header control gap should be ~8dp (list-settings=$gapListSettings)",
            gapListSettings.value in 6f..12f,
        )
        assertTrue(
            "SEARCH|PLAYER must live below the header (header.bottom=${header.bottom} search.top=${search.top})",
            search.top >= header.bottom - 2.dp,
        )
        val titleWidth = title.right - title.left
        val titleHeight = title.bottom - title.top
        val subtitleWidth = subtitle.right - subtitle.left
        val subtitleHeight = subtitle.bottom - subtitle.top
        assertTrue("brand title is unreasonably narrow: $titleWidth", titleWidth >= 140.dp)
        assertTrue("brand title is unreasonably short: $titleHeight", titleHeight >= 16.dp)
        assertTrue("brand subtitle is unreasonably narrow: $subtitleWidth", subtitleWidth >= 160.dp)
        assertTrue("brand subtitle is unreasonably short: $subtitleHeight", subtitleHeight >= 9.dp)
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
        val dest = "$SCREENSHOT_DIR/$name.png"
        shell("mkdir -p $SCREENSHOT_DIR")
        dismissAnrDialogs(killLauncher = name != "06-launcher-icon")
        Thread.sleep(150)
        dismissAnrDialogs(killLauncher = name != "06-launcher-icon")
        shell("screencap -p $dest")
        val listing = shell("ls -l $dest")
        assertTrue("screenshot was not written to $dest\n$listing", listing.contains("$name.png"))
    }

    private fun dismissAnrDialogs(killLauncher: Boolean = true) {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        repeat(6) {
            val closeBtn = device.findObject(UiSelector().textContains("Close app"))
            val waitBtn = device.findObject(UiSelector().text("Wait"))
            val title = device.findObject(UiSelector().textContains("isn't responding"))
            if (!closeBtn.exists() && !waitBtn.exists() && !title.exists()) {
                return
            }
            when {
                closeBtn.exists() -> closeBtn.click()
                waitBtn.exists() -> waitBtn.click()
                else -> device.pressBack()
            }
            Thread.sleep(300)
        }
        if (killLauncher) {
            shell("am force-stop com.google.android.apps.nexuslauncher")
            shell("am force-stop com.android.launcher3")
            Thread.sleep(250)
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

private fun sampleRelease() = LatestRelease(
    versionCode = 7,
    versionName = "0.4.3",
    apkUrl = "https://example.com/app.apk",
    sha256 = "a".repeat(64),
    sizeBytes = 100,
)

private class FakeAppUpdater(
    initial: UpdateUiState,
) : AppUpdater {
    override val supported: Boolean = true
    private val _state = MutableStateFlow(initial)
    override val state = _state
    var downloadClicks = 0
    var installClicks = 0
    var laterClicks = 0

    fun set(value: UpdateUiState) {
        _state.value = value
    }

    override fun checkAsync(force: Boolean) = Unit
    override fun downloadAsync() {
        downloadClicks++
    }
    override suspend fun check(force: Boolean) = Unit
    override suspend fun download() {
        downloadClicks++
    }
    override fun install() {
        installClicks++
    }
    override fun later() {
        laterClicks++
        _state.value = UpdateUiState.Idle
    }
    override fun skip() = Unit
    override fun dismissMessage() {
        _state.value = UpdateUiState.Idle
    }
}

@androidx.compose.runtime.Composable
private fun PhoneFrame(content: @androidx.compose.runtime.Composable () -> Unit) {
    BahnsenTheme {
        Box(Modifier.fillMaxSize()) { content() }
    }
}

@androidx.compose.runtime.Composable
private fun SpanishPhoneFrame(content: @androidx.compose.runtime.Composable () -> Unit) {
    val base = LocalContext.current
    val config = Configuration(base.resources.configuration)
    config.setLocale(Locale("es"))
    if (config.fontScale <= 0f) {
        config.fontScale = 1f
    }
    val esContext = base.createConfigurationContext(config)
    CompositionLocalProvider(
        LocalContext provides esContext,
        LocalConfiguration provides config,
    ) {
        BahnsenTheme {
            Box(Modifier.fillMaxSize()) { content() }
        }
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

private fun sampleSeriesLessons() = listOf(
    LessonWithProgress(
        mp3Path = "zephaniah/1.mp3",
        seriesName = "Zephaniah",
        indexInSeries = 1,
        title = "When Is the Day of the LORD?",
        saTitle = null,
        bibleText = null,
        sermonPage = null,
        positionMs = 0,
        durationMs = 2_624_000,
        completed = false,
        lastPlayedAt = null,
    ),
    LessonWithProgress(
        mp3Path = "zephaniah/2.mp3",
        seriesName = "Zephaniah",
        indexInSeries = 2,
        title = "Preparing for the Day of the LORD",
        saTitle = null,
        bibleText = null,
        sermonPage = null,
        positionMs = 0,
        durationMs = 2_400_000,
        completed = false,
        lastPlayedAt = null,
    ),
    LessonWithProgress(
        mp3Path = "zephaniah/3.mp3",
        seriesName = "Zephaniah",
        indexInSeries = 3,
        title = "The Terrible Day of the LORD",
        saTitle = null,
        bibleText = null,
        sermonPage = null,
        positionMs = 0,
        durationMs = 2_400_000,
        completed = false,
        lastPlayedAt = null,
    ),
    LessonWithProgress(
        mp3Path = "zephaniah/4.mp3",
        seriesName = "Zephaniah",
        indexInSeries = 4,
        title = "God's Wrath Against the Nations",
        saTitle = null,
        bibleText = null,
        sermonPage = null,
        positionMs = 0,
        durationMs = 2_400_000,
        completed = false,
        lastPlayedAt = null,
    ),
    LessonWithProgress(
        mp3Path = "zephaniah/5.mp3",
        seriesName = "Zephaniah",
        indexInSeries = 5,
        title = "The Sin and Stupidity of God's People",
        saTitle = null,
        bibleText = null,
        sermonPage = null,
        positionMs = 0,
        durationMs = 2_400_000,
        completed = false,
        lastPlayedAt = null,
    ),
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

private fun sampleOffline() = OfflineMediaEntity(
    mp3Path = "Brief Synopsis of Theonomy/1.mp3",
    title = "Brief Synopsis of Theonomy Part 1",
    seriesName = "Brief Synopsis of Theonomy",
    pinned = true,
    cachedAt = 1_000L,
    expiresAt = null,
    sizeBytes = 12_000_000,
    audioPath = "/offline/a.mp3",
    srtPath = "/offline/a.srt",
    audioVersion = "v1",
    pending = false,
    downloadPercent = 100,
    lastAccessAt = 1_000L,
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
