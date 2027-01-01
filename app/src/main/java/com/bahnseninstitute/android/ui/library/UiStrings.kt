package com.bahnseninstitute.android.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.bahnseninstitute.android.R
import com.bahnseninstitute.android.data.remote.SearchResults

@Composable
fun lectureCountLabel(n: Int): String = pluralStringResource(R.plurals.lecture_count, n, n)

@Composable
fun seriesCountLabel(n: Int): String = pluralStringResource(R.plurals.series_count, n, n)

@Composable
fun lessonCountLabel(n: Int): String = pluralStringResource(R.plurals.lesson_count, n, n)

@Composable
fun keywordCountLabel(n: Int): String = pluralStringResource(R.plurals.keyword_count, n, n)

@Composable
fun scriptureCountLabel(n: Int): String = pluralStringResource(R.plurals.scripture_count, n, n)

@Composable
fun SearchResults.localizedSummary(): String {
    if (isEmpty()) return stringResource(R.string.no_matches)
    val parts = mutableListOf<String>()
    if (series.isNotEmpty()) parts += seriesCountLabel(series.size)
    if (lessons.isNotEmpty()) parts += lessonCountLabel(lessons.size)
    if (scripture.isNotEmpty()) {
        parts += if (!scriptureLabel.isNullOrBlank()) scriptureLabel else scriptureCountLabel(scripture.size)
    }
    if (keywords.isNotEmpty()) parts += keywordCountLabel(keywords.size)
    return parts.joinToString(" · ")
}
