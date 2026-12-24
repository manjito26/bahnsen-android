package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.local.AppDatabase
import com.bahnseninstitute.android.data.local.ContinueItem
import com.bahnseninstitute.android.data.local.PlaybackProgressEntity
import kotlinx.coroutines.flow.Flow

class ProgressRepository(private val db: AppDatabase) {
    fun observeContinue(): Flow<List<ContinueItem>> = db.progressDao().observeContinue()
    fun observeRecent(): Flow<List<ContinueItem>> = db.progressDao().observeRecent()
    fun observe(mp3Path: String): Flow<PlaybackProgressEntity?> = db.progressDao().observe(mp3Path)

    suspend fun get(mp3Path: String): PlaybackProgressEntity? = db.progressDao().get(mp3Path)

    suspend fun save(mp3Path: String, positionMs: Long, durationMs: Long, completed: Boolean) {
        db.progressDao().upsert(
            PlaybackProgressEntity(
                mp3Path = mp3Path,
                positionMs = positionMs.coerceAtLeast(0),
                durationMs = durationMs.coerceAtLeast(0),
                completed = completed || isCompleted(positionMs, durationMs),
                lastPlayedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun remove(mp3Path: String) {
        db.progressDao().delete(mp3Path)
    }

    suspend fun clear() {
        db.progressDao().deleteAll()
    }

    suspend fun saveFrequent(mp3Path: String, positionMs: Long, durationMs: Long) {
        val existing = db.progressDao().get(mp3Path)
        db.progressDao().upsert(
            PlaybackProgressEntity(
                mp3Path = mp3Path,
                positionMs = positionMs.coerceAtLeast(0),
                durationMs = durationMs.coerceAtLeast(existing?.durationMs ?: 0),
                completed = existing?.completed == true || isCompleted(positionMs, durationMs),
                lastPlayedAt = existing?.lastPlayedAt ?: System.currentTimeMillis(),
            ),
        )
    }

    companion object {
        fun isCompleted(positionMs: Long, durationMs: Long): Boolean {
            if (durationMs < 30_000) return false
            val remaining = durationMs - positionMs
            return remaining <= 10_000 || positionMs.toDouble() / durationMs.toDouble() >= 0.95
        }
    }
}
