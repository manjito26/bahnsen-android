package com.bahnseninstitute.android.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesDao {
    @Query("SELECT * FROM series ORDER BY sortIndex ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM series ORDER BY sortIndex ASC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<SeriesEntity>

    @Query("SELECT * FROM series WHERE name = :name LIMIT 1")
    suspend fun get(name: String): SeriesEntity?

    @Query("SELECT * FROM series WHERE parentName = :parent ORDER BY childIndex ASC, name ASC")
    suspend fun childrenOf(parent: String): List<SeriesEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SeriesEntity>)

    @Query("DELETE FROM series")
    suspend fun deleteAll()
}

@Dao
interface LessonDao {
    @Query(
        """
        SELECT lessons.mp3Path, lessons.seriesName, lessons.indexInSeries, lessons.title,
               lessons.saTitle, lessons.bibleText, lessons.sermonPage,
               playback_progress.positionMs AS positionMs,
               playback_progress.durationMs AS durationMs,
               playback_progress.completed AS completed,
               playback_progress.lastPlayedAt AS lastPlayedAt
        FROM lessons
        LEFT JOIN playback_progress ON playback_progress.mp3Path = lessons.mp3Path
        WHERE lessons.seriesName = :seriesName
        ORDER BY lessons.indexInSeries ASC
        """,
    )
    fun observeForSeries(seriesName: String): Flow<List<LessonWithProgress>>

    @Query("SELECT * FROM lessons WHERE mp3Path = :mp3Path LIMIT 1")
    suspend fun get(mp3Path: String): LessonEntity?

    @Query("SELECT COUNT(*) FROM lessons")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<LessonEntity>)

    @Query("DELETE FROM lessons")
    suspend fun deleteAll()

    @Query("DELETE FROM lessons WHERE seriesName = :seriesName")
    suspend fun deleteForSeries(seriesName: String)
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM playback_progress WHERE mp3Path = :mp3Path LIMIT 1")
    suspend fun get(mp3Path: String): PlaybackProgressEntity?

    @Query("SELECT * FROM playback_progress WHERE mp3Path = :mp3Path LIMIT 1")
    fun observe(mp3Path: String): Flow<PlaybackProgressEntity?>

    @Query(
        """
        SELECT playback_progress.mp3Path AS mp3Path,
               COALESCE(lessons.seriesName, '') AS seriesName,
               COALESCE(lessons.title, playback_progress.mp3Path) AS title,
               lessons.saTitle AS saTitle, lessons.bibleText AS bibleText,
               playback_progress.positionMs AS positionMs, playback_progress.durationMs AS durationMs,
               playback_progress.completed AS completed, playback_progress.lastPlayedAt AS lastPlayedAt,
               COALESCE(lessons.indexInSeries, 0) AS indexInSeries
        FROM playback_progress
        LEFT JOIN lessons ON lessons.mp3Path = playback_progress.mp3Path
        WHERE playback_progress.lastPlayedAt > 0
        ORDER BY playback_progress.lastPlayedAt DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(limit: Int = 40): Flow<List<ContinueItem>>

    @Query(
        """
        SELECT playback_progress.mp3Path AS mp3Path,
               COALESCE(lessons.seriesName, '') AS seriesName,
               COALESCE(lessons.title, playback_progress.mp3Path) AS title,
               lessons.saTitle AS saTitle, lessons.bibleText AS bibleText,
               playback_progress.positionMs AS positionMs, playback_progress.durationMs AS durationMs,
               playback_progress.completed AS completed, playback_progress.lastPlayedAt AS lastPlayedAt,
               COALESCE(lessons.indexInSeries, 0) AS indexInSeries
        FROM playback_progress
        LEFT JOIN lessons ON lessons.mp3Path = playback_progress.mp3Path
        WHERE playback_progress.lastPlayedAt > 0
        ORDER BY playback_progress.lastPlayedAt DESC
        LIMIT :limit
        """,
    )
    fun observeContinue(limit: Int = 40): Flow<List<ContinueItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PlaybackProgressEntity)

    @Query("DELETE FROM playback_progress WHERE mp3Path = :mp3Path")
    suspend fun delete(mp3Path: String)

    @Query("DELETE FROM playback_progress")
    suspend fun deleteAll()
}

@Dao
interface TranscriptDao {
    @Query("SELECT * FROM transcript_cache WHERE mp3Path = :mp3Path AND language = :language LIMIT 1")
    suspend fun get(mp3Path: String, language: String = "en"): TranscriptCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TranscriptCacheEntity)
}

@Dao
interface MetaDao {
    @Query("SELECT value FROM meta WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(item: MetaEntity)
}

@Dao
interface OfflineMediaDao {
    @Query("SELECT * FROM offline_media WHERE mp3Path = :mp3Path AND language = :language LIMIT 1")
    suspend fun get(mp3Path: String, language: String = "en"): OfflineMediaEntity?

    @Query("SELECT * FROM offline_media WHERE mp3Path = :mp3Path")
    suspend fun getAllForLecture(mp3Path: String): List<OfflineMediaEntity>

    @Query("SELECT * FROM offline_media ORDER BY pinned DESC, lastAccessAt DESC")
    suspend fun getAll(): List<OfflineMediaEntity>

    @Query("SELECT * FROM offline_media ORDER BY pinned DESC, lastAccessAt DESC")
    fun observeAll(): Flow<List<OfflineMediaEntity>>

    @Query("SELECT * FROM offline_media WHERE pinned = 0 ORDER BY lastAccessAt ASC")
    suspend fun getUnpinnedOldestFirst(): List<OfflineMediaEntity>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM offline_media")
    suspend fun totalBytes(): Long

    @Query("SELECT COUNT(*) FROM offline_media WHERE pending = 0")
    suspend fun readyCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: OfflineMediaEntity)

    @Query("DELETE FROM offline_media WHERE mp3Path = :mp3Path AND language = :language")
    suspend fun delete(mp3Path: String, language: String = "en")

    @Query("DELETE FROM offline_media WHERE pinned = 0")
    suspend fun deleteUnpinned()

    @Query("DELETE FROM offline_media")
    suspend fun deleteAll()
}

