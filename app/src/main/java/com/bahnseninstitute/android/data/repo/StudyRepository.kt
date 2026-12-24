package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.BookChapterDto
import com.bahnseninstitute.android.data.remote.BookDetailDto
import com.bahnseninstitute.android.data.remote.BookSummaryDto
import com.bahnseninstitute.android.data.remote.InstitutesCatalogDto
import com.bahnseninstitute.android.data.remote.InstitutesVersionsDto
import com.bahnseninstitute.android.data.remote.ParsePassageDto
import com.bahnseninstitute.android.data.remote.PassageDto
import com.bahnseninstitute.android.data.remote.SermonMetaDto
import com.bahnseninstitute.android.data.remote.TtsStatusDto
import com.bahnseninstitute.android.data.remote.WcfCatalogDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class StudyRepository(private val api: BahnsenApi) {
    suspend fun sermonMeta(path: String): Result<SermonMetaDto> = io { api.sermonMeta(path) }

    suspend fun kjv(
        book: String,
        chapter: Int,
        translation: String,
        verse: Int? = null,
        end: Int? = null,
    ): Result<PassageDto> = io { api.fetchKjv(book, chapter, translation, verse, end) }

    suspend fun parseKjv(
        text: String,
        translation: String,
        book: String? = null,
        chapter: Int? = null,
    ): Result<ParsePassageDto> = io { api.parseKjv(text, translation, book, chapter) }

    suspend fun wcfCatalog(): Result<WcfCatalogDto> = io { api.wcfCatalog() }

    suspend fun wcf(chapter: Int, section: Int, end: Int? = null): Result<PassageDto> =
        io { api.fetchWcf(chapter, section, end) }

    suspend fun parseWcf(text: String): Result<ParsePassageDto> = io { api.parseWcf(text) }

    suspend fun institutesVersions(): Result<InstitutesVersionsDto> = io { api.institutesVersions() }

    suspend fun institutesCatalog(version: String): Result<InstitutesCatalogDto> =
        io { api.institutesCatalog(version) }

    suspend fun institutes(
        book: Int,
        chapter: Int,
        version: String,
        end: Int? = null,
        section: Int? = null,
    ): Result<PassageDto> = io { api.fetchInstitutes(book, chapter, version, end, section) }

    suspend fun parseInstitutes(text: String, version: String): Result<ParsePassageDto> =
        io { api.parseInstitutes(text, version) }

    suspend fun books(): Result<List<BookSummaryDto>> = io { api.listBooks().books }

    suspend fun book(id: String): Result<BookDetailDto> = io { api.book(id) }

    suspend fun bookChapter(id: String, chapter: Int): Result<BookChapterDto> =
        io { api.bookChapter(id, chapter) }

    suspend fun ttsStatus(): Result<TtsStatusDto> = io { api.ttsStatus() }

    private suspend fun <T> io(block: () -> T): Result<T> = withContext(Dispatchers.IO) {
        runCatching(block)
    }
}
