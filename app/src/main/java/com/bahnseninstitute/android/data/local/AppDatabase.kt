package com.bahnseninstitute.android.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SeriesEntity::class,
        LessonEntity::class,
        PlaybackProgressEntity::class,
        TranscriptCacheEntity::class,
        MetaEntity::class,
        OfflineMediaEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun seriesDao(): SeriesDao
    abstract fun lessonDao(): LessonDao
    abstract fun progressDao(): ProgressDao
    abstract fun transcriptDao(): TranscriptDao
    abstract fun metaDao(): MetaDao
    abstract fun catalogSyncDao(): CatalogSyncDao
    abstract fun offlineMediaDao(): OfflineMediaDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS offline_media (
                        mp3Path TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        seriesName TEXT NOT NULL,
                        pinned INTEGER NOT NULL,
                        cachedAt INTEGER NOT NULL,
                        expiresAt INTEGER,
                        sizeBytes INTEGER NOT NULL,
                        audioPath TEXT NOT NULL,
                        srtPath TEXT,
                        audioVersion TEXT NOT NULL,
                        pending INTEGER NOT NULL,
                        downloadPercent INTEGER NOT NULL,
                        lastAccessAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE transcript_cache ADD COLUMN sourceUrl TEXT NOT NULL DEFAULT ''",
                )
            }
        }

        /**
         * v0.5.2: drop poisoned transcript rows that stored a preferred
         * `v2/audio/...srt` URL even when that URL 404'd and the body came from
         * `v2/transcripts`. Network cache only — progress and offline downloads stay.
         */
        const val TRANSCRIPT_CACHE_INVALIDATION_SQL = "DELETE FROM transcript_cache"

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(TRANSCRIPT_CACHE_INVALIDATION_SQL)
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS transcript_cache_new (
                        mp3Path TEXT NOT NULL,
                        srtText TEXT NOT NULL,
                        fetchedAt INTEGER NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        language TEXT NOT NULL,
                        isFallback INTEGER NOT NULL,
                        PRIMARY KEY(mp3Path, language)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO transcript_cache_new (mp3Path, srtText, fetchedAt, sourceUrl, language, isFallback)
                    SELECT mp3Path, srtText, fetchedAt, sourceUrl, 'en', 0 FROM transcript_cache
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE transcript_cache")
                db.execSQL("ALTER TABLE transcript_cache_new RENAME TO transcript_cache")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS offline_media_new (
                        mp3Path TEXT NOT NULL,
                        title TEXT NOT NULL,
                        seriesName TEXT NOT NULL,
                        pinned INTEGER NOT NULL,
                        cachedAt INTEGER NOT NULL,
                        expiresAt INTEGER,
                        sizeBytes INTEGER NOT NULL,
                        audioPath TEXT NOT NULL,
                        srtPath TEXT,
                        audioVersion TEXT NOT NULL,
                        pending INTEGER NOT NULL,
                        downloadPercent INTEGER NOT NULL,
                        lastAccessAt INTEGER NOT NULL,
                        language TEXT NOT NULL,
                        PRIMARY KEY(mp3Path, language)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO offline_media_new (
                        mp3Path, title, seriesName, pinned, cachedAt, expiresAt, sizeBytes,
                        audioPath, srtPath, audioVersion, pending, downloadPercent, lastAccessAt, language
                    )
                    SELECT mp3Path, title, seriesName, pinned, cachedAt, expiresAt, sizeBytes,
                        audioPath, srtPath, audioVersion, pending, downloadPercent, lastAccessAt, 'en'
                    FROM offline_media
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE offline_media")
                db.execSQL("ALTER TABLE offline_media_new RENAME TO offline_media")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "bahnsen.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .fallbackToDestructiveMigration()
                .build()
    }
}

@Dao
interface CatalogSyncDao {
    @Query("DELETE FROM lessons")
    suspend fun deleteLessons()

    @Query("DELETE FROM series")
    suspend fun deleteSeries()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeries(items: List<SeriesEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(items: List<LessonEntity>)

    @Query("DELETE FROM lessons WHERE seriesName = :seriesName")
    suspend fun deleteLessonsForSeries(seriesName: String)

    @Transaction
    suspend fun replaceCatalog(series: List<SeriesEntity>, lessons: List<LessonEntity>) {
        deleteLessons()
        deleteSeries()
        insertSeries(series)
        insertLessons(lessons)
    }

    @Transaction
    suspend fun upsertSeriesLessons(series: SeriesEntity, lessons: List<LessonEntity>) {
        insertSeries(listOf(series))
        deleteLessonsForSeries(series.name)
        insertLessons(lessons)
    }
}
