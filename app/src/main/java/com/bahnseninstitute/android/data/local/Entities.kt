package com.bahnseninstitute.android.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "series")
data class SeriesEntity(
    @PrimaryKey val name: String,
    val lessonCount: Int,
    val parentName: String? = null,
    val childIndex: Int? = null,
    val sortIndex: Int = 0,
)

@Entity(
    tableName = "lessons",
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["name"],
            childColumns = ["seriesName"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("seriesName"), Index("title")],
)
data class LessonEntity(
    @PrimaryKey val mp3Path: String,
    val seriesName: String,
    val indexInSeries: Int,
    val title: String,
    val saTitle: String?,
    val bibleText: String?,
    val sermonPage: String?,
)

@Entity(tableName = "playback_progress")
data class PlaybackProgressEntity(
    @PrimaryKey val mp3Path: String,
    val positionMs: Long,
    val durationMs: Long,
    val completed: Boolean,
    val lastPlayedAt: Long,
)

@Entity(
    tableName = "transcript_cache",
    primaryKeys = ["mp3Path", "language"],
)
data class TranscriptCacheEntity(
    val mp3Path: String,
    val srtText: String,
    val fetchedAt: Long,
    val sourceUrl: String = "",
    val language: String = "en",
    val isFallback: Boolean = false,
)

@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)

@Entity(
    tableName = "offline_media",
    primaryKeys = ["mp3Path", "language"],
)
data class OfflineMediaEntity(
    val mp3Path: String,
    val title: String,
    val seriesName: String,
    val pinned: Boolean,
    val cachedAt: Long,
    val expiresAt: Long?,
    val sizeBytes: Long,
    val audioPath: String,
    val srtPath: String?,
    val audioVersion: String,
    val pending: Boolean = false,
    val downloadPercent: Int = 0,
    val lastAccessAt: Long = cachedAt,
    val language: String = "en",
) {
    val playable: Boolean get() = !pending && audioPath.isNotBlank() && downloadPercent >= 100
}

data class LessonWithProgress(
    val mp3Path: String,
    val seriesName: String,
    val indexInSeries: Int,
    val title: String,
    val saTitle: String?,
    val bibleText: String?,
    val sermonPage: String?,
    val positionMs: Long?,
    val durationMs: Long?,
    val completed: Boolean?,
    val lastPlayedAt: Long?,
) {
    val displayTitle: String get() = saTitle?.takeIf { it.isNotBlank() } ?: title
    val progressFraction: Float
        get() {
            val duration = durationMs ?: return 0f
            val position = positionMs ?: return 0f
            if (duration <= 0L) return 0f
            return (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        }
    val inProgress: Boolean get() = (positionMs ?: 0) > 5_000 && completed != true
}

data class ContinueItem(
    val mp3Path: String,
    val seriesName: String,
    val title: String,
    val saTitle: String?,
    val bibleText: String?,
    val positionMs: Long,
    val durationMs: Long,
    val completed: Boolean,
    val lastPlayedAt: Long,
    val indexInSeries: Int = 0,
) {
    val displayTitle: String get() = saTitle?.takeIf { it.isNotBlank() } ?: title
}
