package com.bahnseninstitute.android.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bahnseninstitute.android.BahnsenApplication
import com.bahnseninstitute.android.data.bible.BibleCanon
import com.bahnseninstitute.android.data.local.LessonWithProgress
import com.bahnseninstitute.android.data.local.SeriesEntity
import com.bahnseninstitute.android.data.remote.BookSummaryDto
import com.bahnseninstitute.android.data.remote.InstitutesCatalogDto
import com.bahnseninstitute.android.data.remote.KjvMode
import com.bahnseninstitute.android.data.remote.PassageDto
import com.bahnseninstitute.android.data.remote.PassageParser
import com.bahnseninstitute.android.data.remote.SearchResults
import com.bahnseninstitute.android.data.remote.StudyPanel
import com.bahnseninstitute.android.data.remote.WcfCatalogDto
import com.bahnseninstitute.android.data.srt.SrtCue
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
    val saLinks: Boolean = false,
    val settingsOpen: Boolean = false,
    val booksOpen: Boolean = false,
    val stageExpanded: Boolean = false,
    val readMode: Boolean = false,
    val readFontScale: Float = 1f,
    val cues: List<SrtCue> = emptyList(),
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
    val books: List<BookSummaryDto> = emptyList(),
    val bookChapterText: List<String> = emptyList(),
    val bookTitle: String? = null,
)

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
    private var lastFollowedCue = -1
    private var lastMetaPath: String? = null

    init {
        val prefs = getApplication<Application>().getSharedPreferences("portal", 0)
        _ui.value = _ui.value.copy(
            viewMode = if (prefs.getBoolean("split", true)) LibraryViewMode.Split else LibraryViewMode.Docked,
            saLinks = prefs.getBoolean("sa", false),
            translation = prefs.getString("translation", "nkjv") ?: "nkjv",
            readMode = prefs.getString("stage", "view") == "read",
            readFontScale = prefs.getFloat("read_font", 1f),
        )
        viewModelScope.launch {
            container.studyRepository.wcfCatalog().onSuccess { cat ->
                _ui.value = _ui.value.copy(wcfCatalog = cat)
            }
            container.studyRepository.institutesCatalog("beveridge").onSuccess { cat ->
                _ui.value = _ui.value.copy(institutesCatalog = cat)
            }
            container.studyRepository.books().onSuccess { books ->
                _ui.value = _ui.value.copy(books = books)
            }
        }
        viewModelScope.launch {
            nowPlaying.collect { np ->
                if (np.mp3Path.isNotBlank() && np.mp3Path != lastMetaPath) {
                    lastMetaPath = np.mp3Path
                    lastFollowedCue = -1
                    loadTranscript(np.mp3Path)
                    loadMeta(np.mp3Path, np.bibleText)
                }
                followCaption(np.captionPositionMs)
            }
        }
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
        val q = phrase.trim()
        if (q.length < 2) {
            _ui.value = _ui.value.copy(searchError = "Type at least two characters.")
            return
        }
        _ui.value = _ui.value.copy(query = q, searching = true, searched = true, searchError = null)
        viewModelScope.launch {
            container.searchRepository.search(q)
                .onSuccess { _ui.value = _ui.value.copy(results = it, searching = false) }
                .onFailure { _ui.value = _ui.value.copy(searching = false, searchError = it.message) }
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

    fun setStudyPanel(panel: StudyPanel) {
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
            StudyPanel.Book -> setBooksOpen(true)
        }
    }

    fun toggleSaLinks() {
        val next = !_ui.value.saLinks
        _ui.value = _ui.value.copy(saLinks = next)
        prefs().edit().putBoolean("sa", next).apply()
    }

    fun setSettingsOpen(open: Boolean) {
        _ui.value = _ui.value.copy(settingsOpen = open)
    }

    fun setBooksOpen(open: Boolean) {
        _ui.value = _ui.value.copy(booksOpen = open)
    }

    fun setStageExpanded(open: Boolean) {
        _ui.value = _ui.value.copy(stageExpanded = open)
    }

    fun toggleReadMode() {
        val next = !_ui.value.readMode
        _ui.value = _ui.value.copy(readMode = next)
        prefs().edit().putString("stage", if (next) "read" else "view").apply()
    }

    fun bumpReadFont(delta: Float) {
        val next = (_ui.value.readFontScale + delta).coerceIn(0.82f, 1.48f)
        _ui.value = _ui.value.copy(readFontScale = next)
        prefs().edit().putFloat("read_font", next).apply()
    }

    fun cycleTranslation() {
        setTranslation(PassageParser.nextTranslation(_ui.value.translation))
    }

    fun setTranslation(code: String) {
        val next = code.lowercase()
        _ui.value = _ui.value.copy(translation = next, kjvMode = KjvMode.Manual, panel = StudyPanel.Bible)
        prefs().edit().putString("translation", next).apply()
        reloadPassage()
    }

    fun cycleKjvMode() {
        val next = when (_ui.value.kjvMode) {
            KjvMode.Auto -> KjvMode.Manual
            KjvMode.Manual -> KjvMode.Hide
            KjvMode.Hide -> KjvMode.Auto
        }
        _ui.value = _ui.value.copy(kjvMode = next, passage = if (next == KjvMode.Hide) null else _ui.value.passage)
        if (next == KjvMode.Auto) followCaption(nowPlaying.value.captionPositionMs, force = true)
    }

    fun setBook(name: String) {
        _ui.value = _ui.value.copy(book = name, chapter = 1, verse = 1, kjvMode = KjvMode.Manual, panel = StudyPanel.Bible)
        reloadPassage()
    }

    fun setChapter(chapter: Int) {
        _ui.value = _ui.value.copy(chapter = chapter, verse = 1, kjvMode = KjvMode.Manual, panel = StudyPanel.Bible)
        reloadPassage()
    }

    fun setVerse(verse: Int) {
        _ui.value = _ui.value.copy(verse = verse, kjvMode = KjvMode.Manual, panel = StudyPanel.Bible)
        reloadPassage()
    }

    fun setWcf(chapter: Int, section: Int) {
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
            }.onFailure { _ui.value = _ui.value.copy(passageLoading = false) }
        }
    }

    fun setInstitutes(book: Int, chapter: Int, version: String = _ui.value.institutesVersion) {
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
            }.onFailure { _ui.value = _ui.value.copy(passageLoading = false) }
        }
    }

    fun openBookChapter(bookId: String, chapter: Int, title: String) {
        viewModelScope.launch {
            container.studyRepository.bookChapter(bookId, chapter).onSuccess { ch ->
                _ui.value = _ui.value.copy(
                    panel = StudyPanel.Book,
                    bookChapterText = ch.paragraphs,
                    bookTitle = ch.label ?: ch.title.ifBlank { title },
                    booksOpen = false,
                    kjvMode = KjvMode.Hide,
                )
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
        val expand = preferRead || _ui.value.viewMode == LibraryViewMode.Split
        _ui.value = _ui.value.copy(
            readMode = if (preferRead) true else _ui.value.readMode,
            stageExpanded = expand,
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

    private fun loadTranscript(path: String) {
        viewModelScope.launch {
            container.transcriptRepository.cuesFor(path).onSuccess {
                _ui.value = _ui.value.copy(cues = it)
            }
        }
    }

    private fun loadMeta(path: String, bibleText: String?) {
        viewModelScope.launch {
            val meta = container.studyRepository.sermonMeta(path).getOrNull()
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
        val state = _ui.value
        if (state.kjvMode != KjvMode.Auto || state.readMode) return
        if (state.panel != StudyPanel.Bible && state.panel != StudyPanel.Wcf && state.panel != StudyPanel.Institutes) return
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
                else -> Unit
            }
        }
    }

    private fun reloadPassage(verse: Int? = _ui.value.verse, end: Int? = null) {
        val state = _ui.value
        viewModelScope.launch {
            _ui.value = _ui.value.copy(passageLoading = true)
            container.studyRepository.kjv(state.book, state.chapter, state.translation, verse, end)
                .onSuccess { _ui.value = _ui.value.copy(passage = it, passageLoading = false, verse = verse ?: 1) }
                .onFailure { _ui.value = _ui.value.copy(passageLoading = false) }
        }
    }

    private fun prefs() = getApplication<Application>().getSharedPreferences("portal", 0)
}
