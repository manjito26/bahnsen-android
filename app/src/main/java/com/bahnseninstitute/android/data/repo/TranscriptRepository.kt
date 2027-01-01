package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.local.AppDatabase
import com.bahnseninstitute.android.data.local.TranscriptCacheEntity
import com.bahnseninstitute.android.data.local.TranscriptDao
import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.HttpException
import com.bahnseninstitute.android.data.remote.MediaLang
import com.bahnseninstitute.android.data.srt.SrtCue
import com.bahnseninstitute.android.data.srt.SrtParser
import com.bahnseninstitute.android.util.rethrowIfCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TranscriptLoad(
    val cues: List<SrtCue>,
    val sourceUrl: String = "",
    val isSpanishFallback: Boolean = false,
)

class TranscriptRepository(
    private val transcriptDao: TranscriptDao,
    private val api: BahnsenApi,
    private val offlineRepository: OfflineRepository? = null,
    private val mediaLanguage: () -> String = { MediaLang.EN },
) {
    constructor(
        db: AppDatabase,
        api: BahnsenApi,
        offlineRepository: OfflineRepository? = null,
        mediaLanguage: () -> String = { MediaLang.EN },
    ) : this(db.transcriptDao(), api, offlineRepository, mediaLanguage)

    suspend fun cuesFor(
        mp3Path: String,
        fallbackUrls: List<String> = emptyList(),
        force: Boolean = false,
    ): Result<List<SrtCue>> = load(mp3Path, fallbackUrls, force).map { it.cues }

    suspend fun load(
        mp3Path: String,
        fallbackUrls: List<String> = emptyList(),
        force: Boolean = false,
        language: String = mediaLanguage(),
    ): Result<TranscriptLoad> =
        withContext(Dispatchers.IO) {
            val lang = MediaLang.normalize(language)
            val preferred = TranscriptCachePolicy.preferredUrl(fallbackUrls)
            val cached = transcriptDao.get(mp3Path, lang)
            if (TranscriptCachePolicy.isFresh(cached, preferred, force)) {
                return@withContext Result.success(
                    TranscriptLoad(
                        cues = SrtParser.parse(cached!!.srtText),
                        sourceUrl = cached.sourceUrl,
                        isSpanishFallback = MediaLang.isSpanish(lang) && cached.isFallback,
                    ),
                )
            }
            try {
                val fetched = api.fetchTranscriptWithSource(mp3Path, fallbackUrls)
                transcriptDao.upsert(
                    TranscriptCacheEntity(
                        mp3Path = mp3Path,
                        srtText = fetched.srtText,
                        fetchedAt = System.currentTimeMillis(),
                        sourceUrl = fetched.actualUrl,
                        language = lang,
                        isFallback = fetched.isFallback,
                    ),
                )
                Result.success(
                    TranscriptLoad(
                        cues = SrtParser.parse(fetched.srtText),
                        sourceUrl = fetched.actualUrl,
                        isSpanishFallback = MediaLang.isSpanish(lang) && fetched.isFallback,
                    ),
                )
            } catch (e: HttpException) {
                staleLoad(mp3Path, lang, cached)
                    ?: if (e.code == 404) {
                        Result.success(TranscriptLoad(emptyList(), isSpanishFallback = false))
                    } else {
                        Result.failure(e)
                    }
            } catch (t: Throwable) {
                t.rethrowIfCancellation()
                staleLoad(mp3Path, lang, cached) ?: Result.failure(t)
            }
        }

    private suspend fun staleLoad(
        mp3Path: String,
        language: String,
        cached: TranscriptCacheEntity?,
    ): Result<TranscriptLoad>? {
        val disk = offlineRepository?.localSrtText(mp3Path, language)
        val text = disk?.takeIf { it.isNotBlank() } ?: cached?.srtText?.takeIf { it.isNotBlank() }
        return text?.let {
            Result.success(
                TranscriptLoad(
                    cues = SrtParser.parse(it),
                    sourceUrl = cached?.sourceUrl.orEmpty(),
                    isSpanishFallback = MediaLang.isSpanish(language) && (cached?.isFallback == true),
                ),
            )
        }
    }
}
