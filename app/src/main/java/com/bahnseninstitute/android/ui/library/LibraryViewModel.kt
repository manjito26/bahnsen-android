package com.bahnseninstitute.android.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.bahnseninstitute.android.FeatureFlags
import com.bahnseninstitute.android.R
import androidx.lifecycle.viewModelScope
import com.bahnseninstitute.android.BahnsenApplication
import com.bahnseninstitute.android.data.bible.BibleCanon
import com.bahnseninstitute.android.data.local.LessonWithProgress
import com.bahnseninstitute.android.data.local.OfflineMediaEntity
import com.bahnseninstitute.android.data.local.SeriesEntity
import com.bahnseninstitute.android.data.offline.ConnectivityMonitor
import com.bahnseninstitute.android.data.remote.InstitutesCatalogDto
import com.bahnseninstitute.android.data.remote.KjvMode
import com.bahnseninstitute.android.data.remote.PassageDto
import com.bahnseninstitute.android.data.remote.PassageParser
import com.bahnseninstitute.android.data.remote.SearchResults
import com.bahnseninstitute.android.data.remote.StudyPanel
import com.bahnseninstitute.android.data.remote.WcfCatalogDto
import com.bahnseninstitute.android.data.remote.MediaLang
import com.bahnseninstitute.android.data.srt.SrtCue
import com.bahnseninstitute.android.data.srt.TranslatedCueSync
import com.bahnseninstitute.android.ui.language.AppLanguage
import com.bahnseninstitute.android.player.NowPlaying
import com.bahnseninstitute.android.util.onFailureExceptCancellation
import com.bahnseninstitute.android.util.runCatchingNonCancellation
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val query: String = "",
    val searching: Boolean = false,
    val searched: Boolean = false,
    val searchError: String? = null,
    val results: SearchResults = SearchResults(emptyList(), emptyList()),
    val suggestions: SearchResults = SearchResults(emptyList(), emptyList()),
    val openedSeries: String? = null,
    val openedParent: String? = null,
    val viewMode: LibraryViewMode = LibraryViewMode.Split,
    val phoneTab: PhoneTab = PhoneTab.Search,
    val settingsOpen: Boolean = false,
    val bibleExpanded: Boolean = false,
    val stageExpanded: Boolean = false,
    val readMode: Boolean = true,
    val readFontScale: Float = 1f,
    val cues: List<SrtCue> = emptyList(),
    val spanishTranscriptMissing: Boolean = false,
    val panel: StudyPanel = StudyPanel.Bible,
    val kjvMode: KjvMode = KjvMode.Auto,
    val translation: String = "nkjv",
    val book: String = "Genesis",
    val chapter: Int = 1,
    val verse: Int = 1,
    val passage: PassageDto? = null,
    val passageLoading: Boolean = false,
    val wcfCatalog: WcfCatalogDto? = null,
    val wcfChapter: Int = 1,
    val wcfSection: Int = 1,
    val institutesCatalog: InstitutesCatalogDto? = null,
    val institutesVersion: String = "beveridge",
    val institutesBook: Int = 1,
    val institutesChapter: Int = 1,
    val offlineFilter: Boolean = false,
    val networkOffline: Boolean = false,
    val cacheStatus: String = "",
    val offlineLectures: List<OfflineMediaEntity> = emptyList(),
    val downloadPercent: Map<String, Int> = emptyMap(),
) {
    val showingOfflineLibrary: Boolean get() = networkOffline || offlineFilter
    val searchEnabled: Boolean get() = !networkOffline

    fun isSaved(mp3Path: String, language: String = AppLanguage.mediaCode()): Boolean =
        offlineLectures.any { it.mp3Path == mp3Path && it.language == language && it.playable }

    fun isPinned(mp3Path: String, language: String = AppLanguage.mediaCode()): Boolean =
        offlineLectures.any { it.mp3Path == mp3Path && it.language == language && it.pinned && it.playable }

    fun downloadPercentFor(mp3Path: String): Int? = downloadPercent[mp3Path]
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    val container = (application as BahnsenApplication).container

    val series: StateFlow<List<SeriesEntity>> = container.catalogRepository.observeSeries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history = container.progressRepository.observeContinue()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val nowPlaying = container.playerController.nowPlaying
    val enhance = container.playerController.enhance
    val busy = container.playerController.busy

    private val _ui = MutableStateFlow(LibraryUiState())
    val ui: StateFlow<LibraryUiState> = _ui

    private val lessons = mutableMapOf<String, StateFlow<List<LessonWithProgress>>>()
    private val emptyLessons = MutableStateFlow(emptyList<LessonWithProgress>())
    private var suggestJob: Job? = null
    private var cueFollowJob: Job? = null
    private var transcriptJob: Job? = null
    private var lastFollowedCue = -1
    private var lastMetaPath: String? = null
    private var lastTranscriptKey: String? = null
    private var rawCues: List<SrtCue> = emptyList()
    private var lastSyncedDurationMs: Long = -1L
    private val connectivity = ConnectivityMonitor(
        getApplication(),
        viewModelScope,
        ping = { container.api.ping() },
    )

    init {
        val prefs = getApplication<Application>().getSharedPreferences("portal", 0)
        _ui.value = _ui.value.copy(
            viewMode = if (prefs.getBoolean("split", true)) LibraryViewMode.Split else LibraryViewMode.Docked,
            translation = prefs.getString("translation", "nkjv") ?: "nkjv",
            readMode = TranscriptStagePref.isReadMode(prefs.getString(TranscriptStagePref.KEY, TranscriptStagePref.DEFAULT)),
            readFontScale = prefs.getFloat("read_font", 1f),
        )
        if (FeatureFlags.SCRIPTURE_READER_ENABLED) {
            viewModelScope.launch {
                container.studyRepository.wcfCatalog().onSuccess { cat ->
                    _ui.value = _ui.value.copy(wcfCatalog = cat)
                }
                container.studyRepository.institutesCatalog("beveridge").onSuccess { cat ->
                    _ui.value = _ui.value.copy(institutesCatalog = cat)
                }
            }
        }
        if (nowPlaying.value.hasMedia && nowPlaying.value.mediaLang != AppLanguage.mediaCode()) {
            container.playerController.reapplyLanguage()
        }
        viewModelScope.launch {
            nowPlaying.collect { np ->
                if (np.mp3Path.isNotBlank() && np.mp3Path != lastMetaPath) {
                    lastMetaPath = np.mp3Path
                    lastTranscriptKey = transcriptKey(np)
                    lastFollowedCue = -1
                    lastSyncedDurationMs = -1L
                    loadTranscript(np.mp3Path, np.transcriptFallback, np.durationMs)
                    loadMeta(np.mp3Path, np.bibleText)
                } else if (np.mp3Path.isNotBlank()) {
                    val key = transcriptKey(np)
                    if (key != lastTranscriptKey) {
                        lastTranscriptKey = key
                        lastFollowedCue = -1
                        lastSyncedDurationMs = -1L
                        loadTranscript(np.mp3Path, np.transcriptFallback, np.durationMs)
                    } else {
                        syncTranslatedCues(np.durationMs)
                    }
                }
                followCaption(np.captionPositionMs)
            }
        }
        applyConnectivity(connectivity.online.value)
        connectivity.start()
        viewModelScope.launch {
            connectivity.online.collect { applyConnectivity(it) }
        }
        viewModelScope.launch {
            container.offlineRepository.observeAll().collect { items ->
                _ui.value = _ui.value.copy(offlineLectures = items)
            }
        }
        viewModelScope.launch {
            container.offlineRepository.progress.collect { pct ->
                _ui.value = _ui.value.copy(downloadPercent = pct)
            }
        }
        viewModelScope.launch {
            container.offlineRepository.status.collect { text ->
                _ui.value = _ui.value.copy(cacheStatus = text)
            }
        }
    }

    override fun onCleared() {
        connectivity.stop()
        super.onCleared()
    }

    private fun applyConnectivity(online: Boolean) {
        val wasOffline = _ui.value.networkOffline
        _ui.value = _ui.value.copy(
            networkOffline = !online,
            offlineFilter = if (!online) true else if (wasOffline) false else _ui.value.offlineFilter,
        )
    }

    fun lessonsFor(name: String?): StateFlow<List<LessonWithProgress>> {
        if (name.isNullOrBlank()) return emptyLessons
        return lessons.getOrPut(name) {
            container.catalogRepository.observeLessons(name)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
        }
    }

    fun setQuery(value: String) {
        _ui.value = _ui.value.copy(query = value, searched = false)
        suggestJob?.cancel()
        if (value.trim().length < 2) {
            _ui.value = _ui.value.copy(suggestions = SearchResults(emptyList(), emptyList()))
            return
        }
        suggestJob = viewModelScope.launch {
            delay(140)
            container.searchRepository.suggest(value).onSuccess {
                if (_ui.value.query == value) _ui.value = _ui.value.copy(suggestions = it)
            }
        }
    }

    fun search(phrase: String = _ui.value.query) {
        if (!_ui.value.searchEnabled) {
            _ui.value = _ui.value.copy(searchError = getApplication<Application>().getString(R.string.search_needs_network))
            return
        }
        val q = phrase.trim()
        if (q.length < 2) {
            _ui.value = _ui.value.copy(searchError = getApplication<Application>().getString(R.string.search_min_chars))
            return
        }
        _ui.value = _ui.value.copy(query = q, searching = true, searched = true, searchError = null)
        viewModelScope.launch {
            container.searchRepository.search(q)
                .onSuccess { _ui.value = _ui.value.copy(results = it, searching = false) }
                .onFailureExceptCancellation {
                    _ui.value = _ui.value.copy(searching = false, searchError = it.message)
                }
        }
    }

    fun clearSearch() {
        suggestJob?.cancel()
        _ui.value = _ui.value.copy(
            query = "",
            searched = false,
            results = SearchResults(emptyList(), emptyList()),
            suggestions = SearchResults(emptyList(), emptyList()),
            searchError = null,
            openedSeries = null,
            openedParent = null,
        )
    }

    fun openSeries(name: String, parent: String? = _ui.value.openedSeries) {
        _ui.value = _ui.value.copy(
            openedSeries = name,
            openedParent = parent,
            searched = false,
        )
        viewModelScope.launch { container.catalogRepository.ensureSeriesLessons(name) }
    }

    fun backToIndex() {
        val parent = _ui.value.openedParent
        if (parent != null && parent != _ui.value.openedSeries) {
            _ui.value = _ui.value.copy(openedSeries = parent, openedParent = null)
        } else {
            _ui.value = _ui.value.copy(openedSeries = null, openedParent = null)
        }
    }

    fun showBrowseIndex() {
        _ui.value = _ui.value.copy(
            searched = false,
            searching = false,
            searchError = null,
            results = SearchResults(emptyList(), emptyList()),
            openedSeries = null,
            openedParent = null,
        )
    }

    fun toggleViewMode() {
        val next = if (_ui.value.viewMode == LibraryViewMode.Split) LibraryViewMode.Docked else LibraryViewMode.Split
        _ui.value = _ui.value.copy(viewMode = next)
        prefs().edit().putBoolean("split", next == LibraryViewMode.Split).apply()
    }

    fun setViewMode(mode: LibraryViewMode) {
        _ui.value = _ui.value.copy(viewMode = mode)
        prefs().edit().putBoolean("split", mode == LibraryViewMode.Split).apply()
    }

    fun removeContinue(mp3Path: String) {
        viewModelScope.launch { container.progressRepository.remove(mp3Path) }
    }

    fun clearContinue() {
        viewModelScope.launch { container.progressRepository.clear() }
    }

    fun onMediaLanguageChanged() {
        container.playerController.reapplyLanguage()
    }

    fun setStudyPanel(panel: StudyPanel) {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        when (panel) {
            StudyPanel.Bible -> {
                _ui.value = _ui.value.copy(panel = StudyPanel.Bible, kjvMode = KjvMode.Manual)
                reloadPassage()
            }
            StudyPanel.Wcf -> setWcf(_ui.value.wcfChapter, _ui.value.wcfSection)
            StudyPanel.Institutes -> setInstitutes(
                _ui.value.institutesBook,
                _ui.value.institutesChapter,
                _ui.value.institutesVersion,
            )
        }
    }

    fun setSettingsOpen(open: Boolean) {
        _ui.value = _ui.value.copy(settingsOpen = open)
    }

    fun setStageExpanded(open: Boolean) {
        setPhoneTab(if (open) PhoneTab.Player else PhoneTab.Search)
    }

    fun setPhoneTab(tab: PhoneTab) {
        _ui.value = _ui.value.copy(phoneTab = tab, stageExpanded = tab == PhoneTab.Player)
    }

    fun setBibleExpanded(open: Boolean) {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        _ui.value = _ui.value.copy(bibleExpanded = open)
    }

    fun toggleReadMode() {
        val next = !_ui.value.readMode
        _ui.value = _ui.value.copy(readMode = next)
        prefs().edit().putString(TranscriptStagePref.KEY, TranscriptStagePref.persistValue(next)).apply()
    }

    fun bumpReadFont(delta: Float) {
        val next = (_ui.value.readFontScale + delta).coerceIn(0.82f, 1.48f)
        _ui.value = _ui.value.copy(readFontScale = next)
        prefs().edit().putFloat("read_font", next).apply()
    }

    fun cycleTranslation() {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        setTranslation(PassageParser.nextTranslation(_ui.value.translation))
    }

    fun setTranslation(code: String) {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        val next = code.lowercase()
        _ui.value = _ui.value.copy(translation = next, kjvMode = KjvMode.Manual, panel = StudyPanel.Bible)
        prefs().edit().putString("translation", next).apply()
        reloadPassage()
    }

    fun cycleKjvMode() {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        val next = when (_ui.value.kjvMode) {
            KjvMode.Auto -> KjvMode.Manual
            KjvMode.Manual -> KjvMode.Hide
            KjvMode.Hide -> KjvMode.Auto
        }
        _ui.value = _ui.value.copy(kjvMode = next, passage = if (next == KjvMode.Hide) null else _ui.value.passage)
        if (next == KjvMode.Auto) followCaption(nowPlaying.value.captionPositionMs, force = true)
    }

    fun setBook(name: String) {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        _ui.value = _ui.value.copy(book = name, chapter = 1, verse = 1, kjvMode = KjvMode.Manual, panel = StudyPanel.Bible)
        reloadPassage()
    }

    fun setChapter(chapter: Int) {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        _ui.value = _ui.value.copy(chapter = chapter, verse = 1, kjvMode = KjvMode.Manual, panel = StudyPanel.Bible)
        reloadPassage()
    }

    fun setVerse(verse: Int) {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        _ui.value = _ui.value.copy(verse = verse, kjvMode = KjvMode.Manual, panel = StudyPanel.Bible)
        reloadPassage()
    }

    fun setWcf(chapter: Int, section: Int) {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        _ui.value = _ui.value.copy(
            panel = StudyPanel.Wcf,
            wcfChapter = chapter,
            wcfSection = section,
            kjvMode = KjvMode.Manual,
        )
        viewModelScope.launch {
            _ui.value = _ui.value.copy(passageLoading = true)
            container.studyRepository.wcf(chapter, section).onSuccess {
                _ui.value = _ui.value.copy(passage = it.copy(kind = "wcf"), passageLoading = false)
            }.onFailureExceptCancellation { _ui.value = _ui.value.copy(passageLoading = false) }
        }
    }

    fun setInstitutes(book: Int, chapter: Int, version: String = _ui.value.institutesVersion) {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        _ui.value = _ui.value.copy(
            panel = StudyPanel.Institutes,
            institutesBook = book,
            institutesChapter = chapter,
            institutesVersion = version,
            kjvMode = KjvMode.Manual,
        )
        viewModelScope.launch {
            if (_ui.value.institutesCatalog?.version != version) {
                container.studyRepository.institutesCatalog(version).onSuccess {
                    _ui.value = _ui.value.copy(institutesCatalog = it)
                }
            }
            _ui.value = _ui.value.copy(passageLoading = true)
            container.studyRepository.institutes(book, chapter, version).onSuccess {
                _ui.value = _ui.value.copy(passage = it.copy(kind = "institutes"), passageLoading = false)
            }.onFailureExceptCancellation { _ui.value = _ui.value.copy(passageLoading = false) }
        }
    }

    fun toggleOfflineFilter() {
        val next = !_ui.value.offlineFilter
        _ui.value = _ui.value.copy(
            offlineFilter = next,
            openedSeries = if (next) null else _ui.value.openedSeries,
            openedParent = if (next) null else _ui.value.openedParent,
            searched = if (next) false else _ui.value.searched,
            phoneTab = PhoneTab.Search,
        )
    }

    fun saveOffline(mp3Path: String, title: String, seriesName: String) {
        viewModelScope.launch {
            runCatchingNonCancellation { container.offlineRepository.save(mp3Path, title, seriesName, pin = true) }
        }
    }

    fun removeOffline(mp3Path: String) {
        viewModelScope.launch { container.offlineRepository.remove(mp3Path) }
    }

    fun downloadOpenedSeries() {
        val name = _ui.value.openedSeries ?: return
        viewModelScope.launch {
            val lessons = lessonsFor(name).value
            for (lesson in lessons) {
                runCatchingNonCancellation {
                    container.offlineRepository.save(
                        lesson.mp3Path,
                        lesson.displayTitle,
                        lesson.seriesName,
                        pin = true,
                    )
                }
            }
        }
    }

    fun playPath(
        mp3Path: String,
        title: String,
        seriesName: String,
        bibleText: String? = null,
        sermonPage: String? = null,
        startAtMs: Long? = null,
        highlightAtMs: Long? = null,
        preferRead: Boolean = false,
    ) {
        _ui.value = _ui.value.copy(
            readMode = true,
            phoneTab = PhoneTab.Player,
            stageExpanded = true,
        )
        container.playerController.playLesson(
            mp3Path = mp3Path,
            title = title,
            seriesName = seriesName,
            bibleText = bibleText,
            sermonPage = sermonPage,
            startAtMs = startAtMs,
            highlightAtMs = highlightAtMs,
        )
    }

    private fun loadTranscript(path: String, fallbackUrls: List<String> = emptyList(), durationMs: Long = 0L) {
        transcriptJob?.cancel()
        transcriptJob = viewModelScope.launch {
            container.transcriptRepository.load(path, fallbackUrls).onSuccess { loaded ->
                rawCues = loaded.cues
                lastSyncedDurationMs = -1L
                val spanish = MediaLang.isSpanish(AppLanguage.mediaCode())
                val synced = if (spanish) TranslatedCueSync.maybeResync(rawCues, durationMs) else rawCues
                if (synced !== rawCues) lastSyncedDurationMs = durationMs
                _ui.value = _ui.value.copy(
                    cues = synced,
                    spanishTranscriptMissing = spanish && loaded.isSpanishFallback,
                )
            }
        }
    }

    private fun syncTranslatedCues(durationMs: Long) {
        if (!MediaLang.isSpanish(AppLanguage.mediaCode())) return
        if (rawCues.size < 2 || durationMs < TranslatedCueSync.MIN_DURATION_MS) return
        if (lastSyncedDurationMs == durationMs) return
        val synced = TranslatedCueSync.maybeResync(rawCues, durationMs)
        lastSyncedDurationMs = durationMs
        if (synced != _ui.value.cues) {
            _ui.value = _ui.value.copy(cues = synced)
        }
    }

    /**
     * sermon_meta stays live even when the Bible bar is hidden — search and
     * other metadata lookups share this path. Only kjv/wcf/institutes text
     * fetches and panel navigation are gated.
     */
    private fun loadMeta(path: String, bibleText: String?) {
        viewModelScope.launch {
            val meta = container.studyRepository.sermonMeta(path).getOrNull()
            if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return@launch
            val panel = when {
                meta?.panel.equals("institutes", true) || path.contains("institut", true) -> StudyPanel.Institutes
                meta?.panel.equals("wcf", true) || path.contains("westminster", true) -> StudyPanel.Wcf
                else -> StudyPanel.Bible
            }
            when (panel) {
                StudyPanel.Institutes -> {
                    val passage = meta?.institutesPassage
                    _ui.value = _ui.value.copy(
                        panel = panel,
                        kjvMode = KjvMode.Manual,
                        institutesBook = passage?.book?.toIntOrNull() ?: 1,
                        institutesChapter = passage?.chapter ?: 1,
                    )
                    if (passage != null) {
                        setInstitutes(passage.book?.toIntOrNull() ?: 1, passage.chapter ?: 1)
                    }
                }
                StudyPanel.Wcf -> {
                    val passage = meta?.wcfPassage
                    _ui.value = _ui.value.copy(panel = panel, kjvMode = KjvMode.Auto)
                    if (passage != null) setWcf(passage.chapter ?: 1, passage.section ?: 1)
                }
                else -> {
                    val fromMeta = meta?.passage
                    val ref = fromMeta?.let {
                        BibleCanon.Ref(it.book ?: "Matthew", it.chapter ?: 1, it.verse, it.endVerse)
                    } ?: bibleText?.let { BibleCanon.parseFirstRef(it) }
                        ?: meta?.bibleText?.let { BibleCanon.parseFirstRef(it) }
                    _ui.value = _ui.value.copy(panel = StudyPanel.Bible, kjvMode = KjvMode.Auto)
                    if (fromMeta != null) {
                        _ui.value = _ui.value.copy(
                            passage = fromMeta,
                            book = fromMeta.book ?: _ui.value.book,
                            chapter = fromMeta.chapter ?: 1,
                            verse = fromMeta.verse ?: 1,
                            translation = fromMeta.translation?.lowercase() ?: _ui.value.translation,
                        )
                    } else if (ref != null) {
                        _ui.value = _ui.value.copy(book = ref.book, chapter = ref.chapter, verse = ref.verse ?: 1)
                        reloadPassage(ref.verse, ref.endVerse)
                    }
                }
            }
        }
    }

    private fun followCaption(positionMs: Long, force: Boolean = false) {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        val state = _ui.value
        if (state.kjvMode != KjvMode.Auto || state.readMode) return
        val cues = state.cues
        if (cues.isEmpty()) return
        val idx = com.bahnseninstitute.android.data.srt.SrtParser.currentIndex(cues, positionMs)
        if (!force && idx == lastFollowedCue) return
        lastFollowedCue = idx
        val cue = cues.getOrNull(idx) ?: return
        cueFollowJob?.cancel()
        cueFollowJob = viewModelScope.launch {
            delay(250)
            val text = cue.text
            when (state.panel) {
                StudyPanel.Bible -> {
                    container.studyRepository.parseKjv(text, state.translation, state.book, state.chapter)
                        .onSuccess { parsed ->
                            val passage = parsed.passage ?: return@onSuccess
                            if (!passage.book.isNullOrBlank()) {
                                _ui.value = _ui.value.copy(
                                    passage = passage,
                                    book = passage.book,
                                    chapter = passage.chapter ?: state.chapter,
                                    verse = passage.verse ?: 1,
                                )
                            }
                        }
                }
                StudyPanel.Wcf -> {
                    container.studyRepository.parseWcf(text).onSuccess { parsed ->
                        val p = parsed.passage ?: return@onSuccess
                        if (p.chapter != null) setWcf(p.chapter, p.section ?: 1)
                    }
                }
                StudyPanel.Institutes -> {
                    container.studyRepository.parseInstitutes(text, state.institutesVersion).onSuccess { parsed ->
                        val p = parsed.passage ?: return@onSuccess
                        val book = p.book?.toIntOrNull() ?: return@onSuccess
                        setInstitutes(book, p.chapter ?: 1)
                    }
                }
            }
        }
    }

    private fun transcriptKey(np: NowPlaying): String =
        "${np.mp3Path}|${np.mediaLang}|${np.renderedAudioEnabled}|${np.transcriptFallback.firstOrNull().orEmpty()}"

    private fun reloadPassage(verse: Int? = _ui.value.verse, end: Int? = null) {
        if (!FeatureFlags.SCRIPTURE_READER_ENABLED) return
        val state = _ui.value
        viewModelScope.launch {
            _ui.value = _ui.value.copy(passageLoading = true)
            container.studyRepository.kjv(state.book, state.chapter, state.translation, verse, end)
                .onSuccess { _ui.value = _ui.value.copy(passage = it, passageLoading = false, verse = verse ?: 1) }
                .onFailureExceptCancellation { _ui.value = _ui.value.copy(passageLoading = false) }
        }
    }

    private fun prefs() = getApplication<Application>().getSharedPreferences("portal", 0)
}
