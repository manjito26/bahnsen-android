package com.bahnseninstitute.android.ui.library

import androidx.compose.ui.unit.dp
import com.bahnseninstitute.android.data.brand.BrandMedia
import com.bahnseninstitute.android.data.remote.KjvMode
import com.bahnseninstitute.android.data.remote.StudyPanel

enum class LibraryViewMode { Split, Docked }

enum class PhoneTab { Search, Player }

/** Portal `bahnsen_stage` cookie: Read is the default; View is Caption/Stream. */
object TranscriptStagePref {
    const val KEY = "stage"
    const val READ = "read"
    const val VIEW = "view"
    const val DEFAULT = READ

    fun isReadMode(stored: String?): Boolean = (stored ?: DEFAULT) != VIEW

    fun persistValue(readMode: Boolean): String = if (readMode) READ else VIEW
}

object LibraryTags {
    const val ROOT = "library.root"
    const val HEADER = "library.header"
    const val HEADER_BRAND = "library.header.brand"
    const val HEADER_TITLE = "library.header.title"
    const val HEADER_SUBTITLE = "library.header.subtitle"
    const val HEADER_VERSION = "library.header.version"
    const val HEADER_LIST = "library.header.list"
    const val HEADER_SPLIT = "library.header.split"
    const val HEADER_TAB_PILL = "library.header.tabPill"
    const val HEADER_SEARCH_TAB = "library.header.searchTab"
    const val HEADER_PLAYER_TAB = "library.header.playerTab"
    const val HEADER_SETTINGS = "library.header.settings"
    const val HEADER_LANGUAGE = "library.header.language"
    const val HEADER_LANGUAGE_MENU = "library.header.languageMenu"
    const val HEADER_LANGUAGE_EN = "library.header.language.en"
    const val HEADER_LANGUAGE_ES = "library.header.language.es"
    const val SETTINGS_LANGUAGE = "library.settings.language"
    const val STAGE_TRANSCRIPT_MISSING = "library.stage.transcriptMissing"
    const val LANGUAGE_HINT = "library.language.hint"
    const val SEARCH_CARD = "library.search"
    const val SEARCH_INPUT = "library.search.input"
    const val SEARCH_SUBMIT = "library.search.submit"
    const val SEARCH_CLEAR = "library.search.clear"
    const val CONTINUE_CARD = "library.continue"
    const val CONTINUE_CLEAR = "library.continue.clear"
    const val CONTINUE_ROW = "library.continue.row"
    const val CONTINUE_REMOVE = "library.continue.remove"
    const val INDEX_CARD = "library.index"
    const val INDEX_BACK = "library.index.back"
    const val INDEX_SERIES = "library.index.series"
    const val INDEX_LESSON = "library.index.lesson"
    const val INDEX_LESSON_SAVE = "library.index.lessonSave"
    const val INDEX_DOWNLOAD_SERIES = "library.index.downloadSeries"
    const val INDEX_BOOKS = "library.index.books"
    const val OFFLINE_FILTER = "library.offline.filter"
    const val OFFLINE_PILL = "library.offline.pill"
    const val OFFLINE_BANNER = "library.offline.banner"
    const val OFFLINE_STATUS = "library.offline.status"
    const val OFFLINE_ROW = "library.offline.row"
    const val PLAYER_SAVE_OFFLINE = "library.player.saveOffline"
    const val SETTINGS_ABOUT = "library.settings.about"
    const val SETTINGS_LIBRARY = "library.settings.library"
    const val SETTINGS_OFFLINE = "library.settings.offline"
    const val SETTINGS_OFFLINE_USAGE = "library.settings.offline.usage"
    const val SETTINGS_OFFLINE_AUTO = "library.settings.offline.autoCache"
    const val SETTINGS_OFFLINE_KEEP = "library.settings.offline.keepIndefinitely"
    const val SETTINGS_OFFLINE_LIMIT = "library.settings.offline.limit"
    const val SETTINGS_OFFLINE_CLEAR_CACHE = "library.settings.offline.clearCache"
    const val SETTINGS_OFFLINE_CLEAR_ALL = "library.settings.offline.clearAll"
    const val STAGE = "library.stage"
    const val STAGE_READ = "library.stage.read"
    const val STAGE_CAPTION = "library.stage.caption"
    const val MINI_DOCK = "library.miniDock"
    const val MINI_EXPAND = "library.miniDock.expand"
    const val PLAYER_CONTROLS = "library.player.controls"
    const val PLAYER_DOWNLOAD = "library.player.download"
    const val PLAYER_SKIP_BACK = "library.player.skipBack"
    const val PLAYER_PLAY = "library.player.play"
    const val PLAYER_SKIP_FORWARD = "library.player.skipForward"
    const val PLAYER_ENHANCE = "library.player.enhance"
    const val PLAYER_AUDIO_PILL = "library.player.audioPill"
    const val PLAYER_ORIGINAL = "library.player.original"
    const val PLAYER_RENDERED = "library.player.rendered"
    const val PLAYER_SPEED = "library.player.speed"
    const val PLAYER_SEEK = "library.player.seek"
    const val PLAYER_READ = "library.player.view"
    const val PLAYER_COLLAPSE = "library.player.collapse"
    const val PLAYER_BACK_SEARCH = "library.player.backSearch"
    const val PLAYER_FONT_MINUS = "library.player.fontMinus"
    const val PLAYER_FONT_PLUS = "library.player.fontPlus"
    const val PLAYER_VIEW = "library.player.view"
    const val PLAYER_SUBTITLE = "library.player.subtitle"
    const val INDEX_LESSON_INDEX = "library.index.lessonIndex"
    const val BIBLE_DOCK = "library.bible.dock"
    const val BIBLE_SHEET = "library.bible.sheet"
    const val BIBLE_TRANSLATION = "library.bible.translation"
    const val BIBLE_BOOK = "library.bible.book"
    const val BIBLE_CHAPTER = "library.bible.chapter"
    const val BIBLE_VERSE = "library.bible.verse"
    const val BIBLE_MODE = "library.bible.mode"
    const val BIBLE_PANEL_WCF = "library.bible.wcf"
    const val BIBLE_PANEL_INST = "library.bible.institutes"
    const val BIBLE_PANEL_BOOKS = "library.bible.books"
    const val SETTINGS_SHEET = "library.settings"
    const val SETTINGS_CHECK = "library.settings.check"
    const val SETTINGS_UPDATE_NOW = "library.settings.updateNow"
    const val SETTINGS_INSTALL = "library.settings.install"
    const val SETTINGS_ALLOW_UNKNOWN = "library.settings.allowUnknown"
    const val SETTINGS_UPDATE_PROGRESS = "library.settings.updateProgress"
    const val UPDATE_BANNER = "library.update.banner"
    const val UPDATE_NOW = "library.update.now"
    const val UPDATE_DISMISS = "library.update.dismiss"
    const val UPDATE_PROGRESS = "library.update.progress"
}

object PortalBreakpoints {
    val CompactSearch = 640.dp
    val WideSplit = 720.dp
    val NarrowHeader = 400.dp
}

/**
 * Phone header is a single row: gold shield + untruncated brand on the left,
 * then [🌐 EN ▾] [List] [⚙] on the right. The whole row uses
 * CenterVertically so the buttons share a vertical center with the crest and
 * title block. SEARCH|PLAYER lives in the search/player content, not here.
 * Logo size/gap defaults match live /preview/brand/brand.json.
 */
object HeaderLayout {
    const val PhoneNavMinDp = 148f
    /** Total horizontal padding (both sides). Per-side is half. */
    const val PhonePadDp = 16f
    const val PhonePadTightDp = 8f
    const val PhoneLogoHeightDp = 46f
    const val VersionBadgeDp = 48f
    const val BrandGapDp = 11f
    const val LogoAspect = BrandMedia.SHIELD_ASPECT
    const val ListPillDp = 48f
    const val SettingsDp = 36f
    const val NavGapDp = 8f
    const val ControlHeightDp = 36f
    const val LanguageFullDp = 62f
    const val LanguageCompactDp = 48f
    const val CompactLanguageBelowDp = 400f
    const val TightPadBelowDp = 380f

    fun brandWidthDp(textDp: Float, includeVersion: Boolean): Float {
        val logo = PhoneLogoHeightDp * LogoAspect
        val version = if (includeVersion) BrandGapDp + VersionBadgeDp else 0f
        return logo + BrandGapDp + textDp + version
    }

    fun navWidthDp(compactLanguage: Boolean = true): Float {
        val lang = if (compactLanguage) LanguageCompactDp else LanguageFullDp
        return lang + NavGapDp + ListPillDp + NavGapDp + SettingsDp
    }

    fun padDp(availableDp: Float, phoneLayout: Boolean): Float {
        if (!phoneLayout) return 32f
        return if (availableDp < TightPadBelowDp) PhonePadTightDp else PhonePadDp
    }

    fun horizontalPadDp(availableDp: Float, phoneLayout: Boolean): Float =
        padDp(availableDp, phoneLayout) / 2f

    fun shouldCompactLanguage(availableDp: Float, phoneLayout: Boolean): Boolean =
        phoneLayout && availableDp < CompactLanguageBelowDp

    fun fitsSingleRow(
        availableDp: Float,
        titleDp: Float,
        subtitleDp: Float = titleDp,
        includeVersion: Boolean = false,
        compactLanguage: Boolean = shouldCompactLanguage(availableDp, phoneLayout = true),
        padDp: Float = padDp(availableDp, phoneLayout = true),
        navDp: Float = navWidthDp(compactLanguage),
    ): Boolean {
        val brand = brandWidthDp(titleDp, includeVersion)
        return availableDp >= brand + navDp + padDp
    }
}

data class LibraryActions(
    val onQueryChange: (String) -> Unit = {},
    val onSearch: () -> Unit = {},
    val onClearSearch: () -> Unit = {},
    val onShowIndex: () -> Unit = {},
    val onToggleViewMode: () -> Unit = {},
    val onSelectPhoneTab: (PhoneTab) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onSetBibleExpanded: (Boolean) -> Unit = {},
    val onCloseSettings: () -> Unit = {},
    val onOpenSeries: (String) -> Unit = {},
    val onBackToIndex: () -> Unit = {},
    val onPlayPath: (
        mp3Path: String,
        title: String,
        seriesName: String,
        bibleText: String?,
        sermonPage: String?,
        startAtMs: Long?,
        highlightAtMs: Long?,
        preferRead: Boolean,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    val onRemoveContinue: (String) -> Unit = {},
    val onClearContinue: () -> Unit = {},
    val onExpandStage: (Boolean) -> Unit = {},
    val onToggleReadMode: () -> Unit = {},
    val onBumpReadFont: (Float) -> Unit = {},
    val onSetStudyPanel: (StudyPanel) -> Unit = {},
    val onSetTranslation: (String) -> Unit = {},
    val onCycleTranslation: () -> Unit = {},
    val onCycleKjvMode: () -> Unit = {},
    val onSetBook: (String) -> Unit = {},
    val onSetChapter: (Int) -> Unit = {},
    val onSetVerse: (Int) -> Unit = {},
    val onSetWcf: (Int, Int) -> Unit = { _, _ -> },
    val onSetInstitutes: (Int, Int, String?) -> Unit = { _, _, _ -> },
    val onPlayPause: () -> Unit = {},
    val onSeekBack: () -> Unit = {},
    val onSeekForward: () -> Unit = {},
    val onSeekTo: (Long) -> Unit = {},
    val onSetSpeed: (Float) -> Unit = {},
    val onToggleEnhance: () -> Unit = {},
    val onToggleRenderedAudio: () -> Unit = {},
    val onDownloadText: () -> Unit = {},
    val onToggleOfflineFilter: () -> Unit = {},
    val onSaveOffline: (mp3Path: String, title: String, seriesName: String) -> Unit = { _, _, _ -> },
    val onRemoveOffline: (String) -> Unit = {},
    val onDownloadSeries: () -> Unit = {},
    val onMediaLanguageChanged: () -> Unit = {},
) {
    fun play(
        mp3Path: String,
        title: String,
        seriesName: String,
        bibleText: String? = null,
        sermonPage: String? = null,
        startAtMs: Long? = null,
        highlightAtMs: Long? = null,
        preferRead: Boolean = false,
    ) = onPlayPath(mp3Path, title, seriesName, bibleText, sermonPage, startAtMs, highlightAtMs, preferRead)
}

fun libraryActionsFrom(vm: LibraryViewModel): LibraryActions {
    val player = vm.container.playerController
    return LibraryActions(
        onQueryChange = vm::setQuery,
        onSearch = { vm.search() },
        onClearSearch = vm::clearSearch,
        onShowIndex = {
            vm.showBrowseIndex()
            vm.setPhoneTab(PhoneTab.Search)
        },
        onToggleViewMode = vm::toggleViewMode,
        onSelectPhoneTab = vm::setPhoneTab,
        onOpenSettings = { vm.setSettingsOpen(true) },
        onSetBibleExpanded = vm::setBibleExpanded,
        onCloseSettings = { vm.setSettingsOpen(false) },
        onOpenSeries = { vm.openSeries(it) },
        onBackToIndex = vm::backToIndex,
        onPlayPath = { path, title, series, bible, sermon, start, highlight, read ->
            vm.playPath(path, title, series, bible, sermon, start, highlight, read)
        },
        onRemoveContinue = vm::removeContinue,
        onClearContinue = vm::clearContinue,
        onExpandStage = { open -> vm.setPhoneTab(if (open) PhoneTab.Player else PhoneTab.Search) },
        onToggleReadMode = vm::toggleReadMode,
        onBumpReadFont = vm::bumpReadFont,
        onSetStudyPanel = vm::setStudyPanel,
        onSetTranslation = vm::setTranslation,
        onCycleTranslation = vm::cycleTranslation,
        onCycleKjvMode = vm::cycleKjvMode,
        onSetBook = vm::setBook,
        onSetChapter = vm::setChapter,
        onSetVerse = vm::setVerse,
        onSetWcf = { ch, sec -> vm.setWcf(ch, sec) },
        onSetInstitutes = { book, ch, version ->
            vm.setInstitutes(book, ch, version ?: vm.ui.value.institutesVersion)
        },
        onPlayPause = { player.playPause() },
        onSeekBack = { player.seekBack() },
        onSeekForward = { player.seekForward() },
        onSeekTo = { player.seekTo(it) },
        onSetSpeed = { player.setSpeed(it) },
        onToggleEnhance = { player.toggleEnhance() },
        onToggleRenderedAudio = { player.toggleRenderedAudio() },
        onDownloadText = { player.shareLectureText() },
        onToggleOfflineFilter = vm::toggleOfflineFilter,
        onSaveOffline = { path, title, series -> vm.saveOffline(path, title, series) },
        onRemoveOffline = vm::removeOffline,
        onDownloadSeries = vm::downloadOpenedSeries,
        onMediaLanguageChanged = vm::onMediaLanguageChanged,
    )
}
