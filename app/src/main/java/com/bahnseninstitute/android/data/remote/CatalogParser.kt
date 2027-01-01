package com.bahnseninstitute.android.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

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
            "stream", "ffmpeg" -> PlaybackMode.STREAM
            "none", "unavailable", "missing" -> PlaybackMode.UNAVAILABLE
            else -> PlaybackMode.UNAVAILABLE
        }
        if (mode == PlaybackMode.UNAVAILABLE) {
            return unavailable(mp3Path)
        }
        val mediaPath = dto.path?.takeIf { it.isNotBlank() }
            ?: if (mode == PlaybackMode.MP3 || mode == PlaybackMode.STREAM) mp3Path else null
        val resolution = PlaybackResolution(
            mode = mode,
            mp3Path = mp3Path,
            mediaPath = mediaPath,
            mediaBackend = dto.mediaBackend,
            b2BaseUrl = MediaUrlNormalizer.normalize(dto.b2BaseUrl),
            audioSource = dto.audioSource,
            audioVersions = dto.audioVersions,
            v2Audio = dto.v2Audio,
            renderedAudio = dto.renderedAudio,
            audioUrl = MediaUrlNormalizer.normalize(dto.audioUrl),
            v1AudioUrl = MediaUrlNormalizer.normalize(dto.v1AudioUrl),
            v2AudioUrl = MediaUrlNormalizer.normalize(dto.v2AudioUrl),
            renderedAudioUrl = MediaUrlNormalizer.normalize(dto.renderedAudioUrl),
            localAudioUrl = MediaUrlNormalizer.normalize(dto.localAudioUrl),
            portalAudioUrl = MediaUrlNormalizer.normalize(dto.portalAudioUrl),
            hlsUrl = MediaUrlNormalizer.normalize(dto.hlsUrl),
            srtPath = dto.srtPath,
            transcriptSource = dto.transcriptSource,
            v2Transcript = dto.v2Transcript,
            srtUrl = MediaUrlNormalizer.normalize(dto.srtUrl),
            v2SrtUrl = MediaUrlNormalizer.normalize(dto.v2SrtUrl),
            v1SrtUrl = MediaUrlNormalizer.normalize(dto.v1SrtUrl),
            localSrtUrl = MediaUrlNormalizer.normalize(dto.localSrtUrl),
            portalSrtUrl = MediaUrlNormalizer.normalize(dto.portalSrtUrl),
            renderedSrtUrl = MediaUrlNormalizer.normalize(dto.renderedSrtUrl),
            v2AudioSrtUrl = MediaUrlNormalizer.normalize(dto.v2AudioSrtUrl),
            audioFallback = PlaybackFallback.distinctNormalized(dto.audioFallback),
            renderedAudioFallback = PlaybackFallback.distinctNormalized(dto.renderedAudioFallback),
            transcriptFallback = PlaybackFallback.distinctNormalized(dto.transcriptFallback),
            esV1AudioUrl = MediaUrlNormalizer.normalize(dto.esV1AudioUrl),
            esV1SrtUrl = MediaUrlNormalizer.normalize(dto.esV1SrtUrl),
            esV2SrtUrl = MediaUrlNormalizer.normalize(dto.esV2SrtUrl),
            mediaLang = MediaLang.normalize(dto.lang ?: dto.audioLang ?: dto.transcriptLang),
        )
        if (!resolution.hasAudio) {
            return unavailable(mp3Path)
        }
        return resolution
    }

    fun unavailable(mp3Path: String) =
        PlaybackResolution(PlaybackMode.UNAVAILABLE, mp3Path, null)
}

object SearchParser {
    fun parse(raw: String): SearchResults {
        val root = CatalogParser.json.parseToJsonElement(raw)
        if (root is JsonArray) {
            return fromItems("suggestions", root.map { CatalogParser.json.decodeFromJsonElement(SearchItemDto.serializer(), it) })
        }
        val dto = CatalogParser.json.decodeFromJsonElement(SearchResponseDto.serializer(), root)
        if (!dto.error.isNullOrBlank()) {
            return SearchResults(emptyList(), emptyList(), error = dto.error)
        }
        val series = mutableListOf<SearchHit>()
        val lessons = mutableListOf<SearchHit>()
        val keywords = mutableListOf<SearchHit>()
        val scripture = mutableListOf<SearchHit>()

        fun bucketOf(categoryId: String?, item: SearchItemDto): String {
            val kind = (item.kind ?: item.matchKind ?: item.category ?: item.source ?: categoryId).orEmpty().lowercase()
            return when {
                kind.contains("series") -> "series"
                kind.contains("keyword") || kind == "word" -> "keywords"
                kind.contains("scripture") || kind.contains("reference") -> "scripture"
                kind.contains("book") -> "skip"
                kind.contains("lesson") -> "lessons"
                !item.mp3Path.isNullOrBlank() && item.timestamp != null -> "keywords"
                !item.mp3Path.isNullOrBlank() -> "lessons"
                else -> categoryId?.lowercase() ?: "lessons"
            }
        }

        fun add(categoryId: String?, item: SearchItemDto) {
            val hit = toHit(item, categoryId)
            if (hit.title.isBlank() && hit.mp3Path.isNullOrBlank()) return
            when (bucketOf(categoryId, item)) {
                "series" -> series += hit
                "keywords" -> keywords += hit
                "scripture" -> scripture += hit
                "skip", "books" -> Unit
                else -> lessons += hit
            }
        }

        if (dto.categories.isNotEmpty()) {
            for (category in dto.categories) {
                val id = category.id?.lowercase().orEmpty()
                for (item in category.items) add(id, item)
            }
        } else {
            dto.indexMatches.forEach { item ->
                add(if (item.kind == "lesson" || !item.mp3Path.isNullOrBlank()) "lessons" else "series", item)
            }
            dto.referenceMatches.forEach { add("scripture", it) }
            dto.matches.forEach { add("keywords", it) }
            dto.suggestions.forEach { add(it.category ?: it.kind, it) }
        }

        return SearchResults(
            series = series.distinctBy { it.seriesName ?: it.title },
            lessons = lessons.distinctBy { it.mp3Path ?: it.title },
            keywords = keywords.distinctBy { "${it.mp3Path}|${it.timestampSec}|${it.text}" },
            scripture = scripture,
            phrase = dto.phrase ?: dto.originalPhrase.orEmpty(),
            correctedPhrase = dto.correctedPhrase,
            scriptureLabel = dto.searchReference?.label,
            error = dto.error,
        )
    }

    private fun fromItems(bucket: String, items: List<SearchItemDto>): SearchResults {
        val fake = SearchResponseDto(categories = listOf(SearchCategoryDto(id = bucket, items = items)))
        return parse(CatalogParser.json.encodeToString(SearchResponseDto.serializer(), fake))
    }

    private fun toHit(item: SearchItemDto, categoryId: String?): SearchHit {
        val kind = item.kind ?: item.matchKind ?: categoryId ?: "lesson"
        return SearchHit(
            kind = kind,
            title = item.title ?: item.name ?: item.bookTitle ?: item.text.orEmpty(),
            seriesName = item.series,
            mp3Path = item.mp3Path,
            bibleText = item.bibleText ?: item.referenceLabel,
            lessonCount = item.count ?: item.chapterCount,
            timestampSec = item.timestamp,
            highlightHtml = item.highlightHtml ?: item.highlight,
            text = item.text,
            sermonPage = item.sermonPage,
            bookId = item.bookId,
            source = item.source,
        )
    }
}

object EnhanceParser {
    fun parseStatus(raw: String): EnhanceStatus {
        val dto = CatalogParser.json.decodeFromString(EnhanceStatusDto.serializer(), raw)
        val e3 = dto.e3
        val method = e3?.latencyMethod.orEmpty()
        val pending = method == "pending" || method == "stale"
        return EnhanceStatus(
            e3Available = e3?.available == true,
            e3LatencySec = e3?.latencySec ?: 0.06,
            e3Name = e3?.name ?: "Enhance",
            pending = pending,
        )
    }

    fun parseLatencySec(raw: String): Double {
        val dto = CatalogParser.json.decodeFromString(EnhanceLatencyDto.serializer(), raw)
        val fromMs = dto.latencyMs?.let { it / 1000.0 }
        return fromMs ?: dto.latencySec ?: 0.06
    }
}

object PassageParser {
    fun parsePassage(raw: String): PassageDto =
        CatalogParser.json.decodeFromString(PassageDto.serializer(), raw)

    fun parseParseResponse(raw: String): ParsePassageDto =
        CatalogParser.json.decodeFromString(ParsePassageDto.serializer(), raw)

    fun parseSermonMeta(raw: String): SermonMetaDto =
        CatalogParser.json.decodeFromString(SermonMetaDto.serializer(), raw)

    fun translations(): List<String> = listOf("nkjv", "kjv", "asv")

    fun nextTranslation(current: String): String {
        val cycle = translations()
        val idx = cycle.indexOf(current.lowercase())
        return cycle[(idx + 1).coerceAtLeast(0) % cycle.size]
    }
}
