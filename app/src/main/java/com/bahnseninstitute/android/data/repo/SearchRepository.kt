package com.bahnseninstitute.android.data.repo

import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.bahnseninstitute.android.data.remote.SearchResults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SearchRepository(private val api: BahnsenApi) {
    suspend fun search(phrase: String): Result<SearchResults> = withContext(Dispatchers.IO) {
        runCatching { api.search(phrase.trim()) }
    }

    suspend fun suggest(query: String): Result<SearchResults> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext Result.success(SearchResults(emptyList(), emptyList()))
        runCatching { api.suggest(query.trim()) }
    }
}
