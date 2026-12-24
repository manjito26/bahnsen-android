package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.local.AppDatabase
import com.bahnseninstitute.android.data.local.TranscriptCacheEntity
import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.HttpException
import com.bahnseninstitute.android.data.srt.SrtCue
import com.bahnseninstitute.android.data.srt.SrtParser
import com.bahnseninstitute.android.util.rethrowIfCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TranscriptRepository(
    private val db: AppDatabase,
    private val api: BahnsenApi,
    private val offlineRepository: OfflineRepository? = null,
) {
    suspend fun cuesFor(
        mp3Path: String,
        fallbackUrls: List<String> = emptyList(),
        force: Boolean = false,
    ): Result<List<SrtCue>> =
        withContext(Dispatchers.IO) {
            try {
                val disk = if (!force) offlineRepository?.localSrtText(mp3Path) else null
                val cached = db.transcriptDao().get(mp3Path)
                val srt = when {
                    !disk.isNullOrBlank() -> {
                        db.transcriptDao().upsert(
                            TranscriptCacheEntity(mp3Path, disk, System.currentTimeMillis()),
                        )
                        disk
                    }
                    !force && cached != null && cached.srtText.isNotBlank() -> cached.srtText
                    else -> {
                        val fetched = api.fetchTranscript(mp3Path, fallbackUrls)
                        db.transcriptDao().upsert(
                            TranscriptCacheEntity(mp3Path, fetched, System.currentTimeMillis()),
                        )
                        fetched
                    }
                }
                Result.success(SrtParser.parse(srt))
            } catch (e: HttpException) {
                if (e.code == 404) Result.success(emptyList()) else Result.failure(e)
            } catch (t: Throwable) {
                t.rethrowIfCancellation()
                Result.failure(t)
            }
        }
}
