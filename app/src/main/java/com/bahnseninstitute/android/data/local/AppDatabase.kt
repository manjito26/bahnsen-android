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

@Database(
    entities = [
        SeriesEntity::class,
        LessonEntity::class,
        PlaybackProgressEntity::class,
        TranscriptCacheEntity::class,
        MetaEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun seriesDao(): SeriesDao
    abstract fun lessonDao(): LessonDao
    abstract fun progressDao(): ProgressDao
    abstract fun transcriptDao(): TranscriptDao
    abstract fun metaDao(): MetaDao
    abstract fun catalogSyncDao(): CatalogSyncDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "bahnsen.db")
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
