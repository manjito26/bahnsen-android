package com.bahnseninstitute.android.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CatalogDto(
    @SerialName("lesson_count") val lessonCount: Int = 0,
    val series: List<SeriesSummaryDto> = emptyList(),
    @SerialName("series_by_name") val seriesByName: Map<String, SeriesDetailDto> = emptyMap(),
)

@Serializable
data class SeriesSummaryDto(
    val name: String,
    val count: Int = 0,
    val children: List<SeriesChildDto> = emptyList(),
)

@Serializable
data class SeriesChildDto(
    val name: String,
    val count: Int = 0,
    val index: Int? = null,
    @SerialName("of_total") val ofTotal: Int? = null,
)

@Serializable
data class SeriesDetailDto(
    val name: String? = null,
    val count: Int = 0,
    val lessons: List<LessonDto> = emptyList(),
    val children: List<SeriesChildDto> = emptyList(),
)

@Serializable
data class LessonDto(
    @SerialName("mp3_path") val mp3Path: String,
    val title: String = "",
    @SerialName("sa_title") val saTitle: String? = null,
    @SerialName("bible_text") val bibleText: String? = null,
    @SerialName("sermon_page") val sermonPage: String? = null,
    val index: Int = 0,
)

@Serializable
data class PlaybackDto(
    val mode: String? = null,
    @SerialName("mp3_path") val mp3Path: String? = null,
    val path: String? = null,
)

@Serializable
data class SearchResponseDto(
    val categories: List<SearchCategoryDto> = emptyList(),
)

@Serializable
data class SearchCategoryDto(
    val id: String? = null,
    val label: String? = null,
    val items: List<SearchItemDto> = emptyList(),
)

@Serializable
data class SearchItemDto(
    val kind: String? = null,
    val name: String? = null,
    val title: String? = null,
    val text: String? = null,
    val series: String? = null,
    @SerialName("mp3_path") val mp3Path: String? = null,
    @SerialName("bible_text") val bibleText: String? = null,
    val count: Int? = null,
)

enum class PlaybackMode { MP3, HLS, UNAVAILABLE }

data class PlaybackResolution(
    val mode: PlaybackMode,
    val mp3Path: String,
    val mediaPath: String?,
) {
    val hasAudio: Boolean get() = mode != PlaybackMode.UNAVAILABLE && !mediaPath.isNullOrBlank()
}

data class CatalogSnapshot(
    val lessonCount: Int,
    val series: List<SeriesSummaryDto>,
    val seriesByName: Map<String, SeriesDetailDto>,
)

data class SearchHit(
    val kind: String,
    val title: String,
    val seriesName: String?,
    val mp3Path: String?,
    val bibleText: String?,
    val lessonCount: Int?,
)

data class SearchResults(
    val series: List<SearchHit>,
    val lessons: List<SearchHit>,
)
