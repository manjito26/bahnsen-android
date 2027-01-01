package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.local.AppDatabase
import com.bahnseninstitute.android.data.local.LessonEntity
import com.bahnseninstitute.android.data.local.LessonWithProgress
import com.bahnseninstitute.android.data.local.MetaEntity
import com.bahnseninstitute.android.data.local.SeriesEntity
import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.CatalogSnapshot
import com.bahnseninstitute.android.util.rethrowIfCancellation
import com.bahnseninstitute.android.util.runCatchingNonCancellation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CatalogRepository(
    private val db: AppDatabase,
    private val api: BahnsenApi,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError
    private val _cachedSeries = MutableStateFlow<List<SeriesEntity>>(emptyList())
    val cachedSeries: StateFlow<List<SeriesEntity>> = _cachedSeries

    init {
        scope.launch {
            _cachedSeries.value = db.seriesDao().getAll()
            db.seriesDao().observeAll().collect { _cachedSeries.value = it }
        }
    }

    fun observeSeries(): Flow<List<SeriesEntity>> = cachedSeries

    fun observeLessons(seriesName: String): Flow<List<LessonWithProgress>> =
        db.lessonDao().observeForSeries(seriesName)

    suspend fun lessonCount(): Int = db.lessonDao().count()

    suspend fun getLesson(mp3Path: String): LessonEntity? = db.lessonDao().get(mp3Path)

    suspend fun getSeries(name: String): SeriesEntity? = db.seriesDao().get(name)

    suspend fun lastSyncedAt(): Long? = db.metaDao().get(KEY_SYNCED_AT)?.toLongOrNull()

    suspend fun childrenOf(parent: String) = db.seriesDao().childrenOf(parent)

    suspend fun ensureSeriesLessons(name: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingNonCancellation {
            val detail = api.fetchSeries(name)
            val seriesName = detail.name ?: name
            val seriesEntity = SeriesEntity(
                name = seriesName,
                lessonCount = if (detail.count > 0) detail.count else detail.lessons.size,
                parentName = db.seriesDao().get(seriesName)?.parentName,
                childIndex = db.seriesDao().get(seriesName)?.childIndex,
                sortIndex = db.seriesDao().get(seriesName)?.sortIndex ?: 0,
            )
            val lessons = detail.lessons.map { lesson ->
                LessonEntity(
                    mp3Path = lesson.mp3Path,
                    seriesName = seriesName,
                    indexInSeries = lesson.index,
                    title = lesson.title,
                    saTitle = lesson.saTitle,
                    bibleText = lesson.bibleText,
                    sermonPage = lesson.sermonPage,
                )
            }
            if (lessons.isNotEmpty()) {
                db.catalogSyncDao().upsertSeriesLessons(seriesEntity, lessons)
            }
            detail.children.forEach { child ->
                val current = db.seriesDao().get(child.name)
                db.catalogSyncDao().insertSeries(
                    listOf(
                        SeriesEntity(
                            name = child.name,
                            lessonCount = child.count,
                            parentName = seriesName,
                            childIndex = child.index,
                            sortIndex = current?.sortIndex ?: 0,
                        ),
                    ),
                )
            }
        }
    }

    suspend fun refresh(force: Boolean = false): Result<CatalogSnapshot> = withContext(Dispatchers.IO) {
        if (_isRefreshing.value) return@withContext Result.failure(IllegalStateException("refresh in flight"))
        if (!force) {
            val last = lastSyncedAt()
            if (last != null && System.currentTimeMillis() - last < STALE_MS && lessonCount() > 0) {
                return@withContext Result.success(
                    CatalogSnapshot(lessonCount(), emptyList(), emptyMap()),
                )
            }
        }
        _isRefreshing.value = true
        try {
            val snapshot = api.fetchCatalog()
            persist(snapshot)
            _lastError.value = null
            Result.success(snapshot)
        } catch (t: Throwable) {
            t.rethrowIfCancellation()
            _lastError.value = t.message
            Result.failure(t)
        } finally {
            _isRefreshing.value = false
        }
    }

    private suspend fun persist(snapshot: CatalogSnapshot) {
        val seriesEntities = mutableListOf<SeriesEntity>()
        snapshot.series.forEachIndexed { index, summary ->
            seriesEntities += SeriesEntity(
                name = summary.name,
                lessonCount = summary.count,
                parentName = null,
                childIndex = null,
                sortIndex = index,
            )
            summary.children.forEach { child ->
                seriesEntities += SeriesEntity(
                    name = child.name,
                    lessonCount = child.count,
                    parentName = summary.name,
                    childIndex = child.index,
                    sortIndex = index * 100 + (child.index ?: 0),
                )
            }
        }
        snapshot.seriesByName.values.forEach { detail ->
            val name = detail.name ?: return@forEach
            if (seriesEntities.none { it.name == name }) {
                seriesEntities += SeriesEntity(
                    name = name,
                    lessonCount = detail.count,
                    parentName = null,
                    sortIndex = seriesEntities.size,
                )
            }
        }
        val lessons = snapshot.seriesByName.flatMap { (seriesName, detail) ->
            val name = detail.name ?: seriesName
            detail.lessons.map { lesson ->
                LessonEntity(
                    mp3Path = lesson.mp3Path,
                    seriesName = name,
                    indexInSeries = lesson.index,
                    title = lesson.title,
                    saTitle = lesson.saTitle,
                    bibleText = lesson.bibleText,
                    sermonPage = lesson.sermonPage,
                )
            }
        }
        db.catalogSyncDao().replaceCatalog(seriesEntities, lessons)
        db.metaDao().put(MetaEntity(KEY_SYNCED_AT, System.currentTimeMillis().toString()))
        db.metaDao().put(MetaEntity(KEY_LESSON_COUNT, snapshot.lessonCount.toString()))
    }

    companion object {
        const val KEY_SYNCED_AT = "catalog_synced_at"
        const val KEY_LESSON_COUNT = "catalog_lesson_count"
        private const val STALE_MS = 6 * 60 * 60 * 1000L
    }
}
