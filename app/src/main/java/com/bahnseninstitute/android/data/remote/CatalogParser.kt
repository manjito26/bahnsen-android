package com.bahnseninstitute.android.data.remote

import kotlinx.serialization.json.Json

object CatalogParser {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun parse(raw: String): CatalogSnapshot {
        val dto = json.decodeFromString(CatalogDto.serializer(), raw)
        val seriesByName = dto.seriesByName.mapValues { (name, detail) ->
            detail.copy(name = detail.name ?: name)
        }
        val lessonCount = if (dto.lessonCount > 0) {
            dto.lessonCount
        } else {
            seriesByName.values.sumOf { it.lessons.size }
        }
        val series = dto.series.ifEmpty {
            seriesByName.values
                .filter { it.children.isEmpty() || it.lessons.isNotEmpty() }
                .map { SeriesSummaryDto(name = it.name ?: "", count = it.count) }
                .sortedBy { it.name.lowercase() }
        }
        return CatalogSnapshot(
            lessonCount = lessonCount,
            series = series,
            seriesByName = seriesByName,
        )
    }
}

object PlaybackParser {
    fun parse(raw: String, requestedPath: String): PlaybackResolution {
        val dto = CatalogParser.json.decodeFromString(PlaybackDto.serializer(), raw)
        val mp3Path = dto.mp3Path?.takeIf { it.isNotBlank() } ?: requestedPath
        val mode = when (dto.mode?.lowercase()) {
            "mp3" -> PlaybackMode.MP3
            "hls" -> PlaybackMode.HLS
            else -> PlaybackMode.UNAVAILABLE
        }
        val mediaPath = dto.path?.takeIf { it.isNotBlank() }
            ?: if (mode == PlaybackMode.MP3) mp3Path else null
        if (mediaPath.isNullOrBlank()) {
            return PlaybackResolution(PlaybackMode.UNAVAILABLE, mp3Path, null)
        }
        return PlaybackResolution(mode = mode, mp3Path = mp3Path, mediaPath = mediaPath)
    }

    fun unavailable(mp3Path: String) =
        PlaybackResolution(PlaybackMode.UNAVAILABLE, mp3Path, null)
}

object SearchParser {
    fun parse(raw: String): SearchResults {
        val dto = CatalogParser.json.decodeFromString(SearchResponseDto.serializer(), raw)
        val series = mutableListOf<SearchHit>()
        val lessons = mutableListOf<SearchHit>()
        for (category in dto.categories) {
            val bucket = category.id?.lowercase().orEmpty()
            for (item in category.items) {
                val hit = SearchHit(
                    kind = item.kind ?: if (item.mp3Path.isNullOrBlank()) "series" else "lesson",
                    title = item.title ?: item.name ?: item.text ?: "",
                    seriesName = item.series,
                    mp3Path = item.mp3Path,
                    bibleText = item.bibleText,
                    lessonCount = item.count,
                )
                when {
                    bucket == "series" || hit.kind == "series" -> series += hit
                    else -> lessons += hit
                }
            }
        }
        return SearchResults(series = series, lessons = lessons)
    }
}
