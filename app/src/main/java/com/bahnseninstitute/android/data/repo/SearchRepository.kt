package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.SearchResults
import com.bahnseninstitute.android.util.runCatchingNonCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SearchRepository(private val api: BahnsenApi) {
    suspend fun search(phrase: String): Result<SearchResults> = withContext(Dispatchers.IO) {
        runCatchingNonCancellation { api.search(phrase.trim()) }
    }

    suspend fun suggest(query: String): Result<SearchResults> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext Result.success(SearchResults(emptyList(), emptyList()))
        runCatchingNonCancellation { api.suggest(query.trim()) }
    }
}
