package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.local.AppDatabase
import com.bahnseninstitute.android.data.local.TranscriptCacheEntity
import com.bahnseninstitute.android.data.local.TranscriptDao
import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.HttpException
import com.bahnseninstitute.android.data.srt.SrtCue
import com.bahnseninstitute.android.data.srt.SrtParser
import com.bahnseninstitute.android.util.rethrowIfCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TranscriptRepository(
    private val transcriptDao: TranscriptDao,
    private val api: BahnsenApi,
    private val offlineRepository: OfflineRepository? = null,
) {
    constructor(
        db: AppDatabase,
        api: BahnsenApi,
        offlineRepository: OfflineRepository? = null,
    ) : this(db.transcriptDao(), api, offlineRepository)

    suspend fun cuesFor(
        mp3Path: String,
        fallbackUrls: List<String> = emptyList(),
        force: Boolean = false,
    ): Result<List<SrtCue>> =
        withContext(Dispatchers.IO) {
            val preferred = TranscriptCachePolicy.preferredUrl(fallbackUrls)
            val cached = transcriptDao.get(mp3Path)
            if (TranscriptCachePolicy.isFresh(cached, preferred, force)) {
                return@withContext Result.success(SrtParser.parse(cached!!.srtText))
            }
            try {
                val fetched = api.fetchTranscriptWithSource(mp3Path, fallbackUrls)
                transcriptDao.upsert(
                    TranscriptCacheEntity(
                        mp3Path = mp3Path,
                        srtText = fetched.srtText,
                        fetchedAt = System.currentTimeMillis(),
                        sourceUrl = fetched.actualUrl,
                    ),
                )
                Result.success(SrtParser.parse(fetched.srtText))
            } catch (e: HttpException) {
                staleCues(mp3Path, cached)
                    ?: if (e.code == 404) Result.success(emptyList()) else Result.failure(e)
            } catch (t: Throwable) {
                t.rethrowIfCancellation()
                staleCues(mp3Path, cached) ?: Result.failure(t)
            }
        }

    private suspend fun staleCues(
        mp3Path: String,
        cached: TranscriptCacheEntity?,
    ): Result<List<SrtCue>>? {
        val disk = offlineRepository?.localSrtText(mp3Path)
        val text = disk?.takeIf { it.isNotBlank() } ?: cached?.srtText?.takeIf { it.isNotBlank() }
        return text?.let { Result.success(SrtParser.parse(it)) }
    }
}
