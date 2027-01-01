package com.bahnseninstitute.android.data.remote

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

object FlexStringSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String? {
        val json = decoder as? JsonDecoder ?: return decoder.decodeString()
        return when (val el = json.decodeJsonElement()) {
            is JsonNull -> null
            is JsonPrimitive -> el.content
            else -> el.toString()
        }
    }

    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }
}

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
    @SerialName("media_backend") val mediaBackend: String? = null,
    @SerialName("b2_base_url") val b2BaseUrl: String? = null,
    @SerialName("audio_source") val audioSource: String? = null,
    @SerialName("audio_versions") val audioVersions: List<String> = emptyList(),
    @SerialName("v2_audio") val v2Audio: Boolean = false,
    @SerialName("rendered_audio") val renderedAudio: Boolean = false,
    @SerialName("audio_url") val audioUrl: String? = null,
    @SerialName("v1_audio_url") val v1AudioUrl: String? = null,
    @SerialName("v2_audio_url") val v2AudioUrl: String? = null,
    @SerialName("rendered_audio_url") val renderedAudioUrl: String? = null,
    @SerialName("local_audio_url") val localAudioUrl: String? = null,
    @SerialName("portal_audio_url") val portalAudioUrl: String? = null,
    @SerialName("hls_url") val hlsUrl: String? = null,
    @SerialName("srt_path") val srtPath: String? = null,
    @SerialName("transcript_source") val transcriptSource: String? = null,
    @SerialName("v2_transcript") val v2Transcript: Boolean = false,
    @SerialName("srt_url") val srtUrl: String? = null,
    @SerialName("v2_srt_url") val v2SrtUrl: String? = null,
    @SerialName("v1_srt_url") val v1SrtUrl: String? = null,
    @SerialName("local_srt_url") val localSrtUrl: String? = null,
    @SerialName("portal_srt_url") val portalSrtUrl: String? = null,
    @SerialName("rendered_srt_url") val renderedSrtUrl: String? = null,
    @SerialName("v2_audio_srt_url") val v2AudioSrtUrl: String? = null,
    @SerialName("audio_fallback") val audioFallback: List<String> = emptyList(),
    @SerialName("rendered_audio_fallback") val renderedAudioFallback: List<String> = emptyList(),
    @SerialName("transcript_fallback") val transcriptFallback: List<String> = emptyList(),
    @SerialName("es_v1_audio_url") val esV1AudioUrl: String? = null,
    @SerialName("es_v1_srt_url") val esV1SrtUrl: String? = null,
    @SerialName("es_v2_srt_url") val esV2SrtUrl: String? = null,
    val lang: String? = null,
    @SerialName("transcript_lang") val transcriptLang: String? = null,
    @SerialName("audio_lang") val audioLang: String? = null,
)

@Serializable
data class SearchResponseDto(
    val categories: List<SearchCategoryDto> = emptyList(),
    val phrase: String? = null,
    @SerialName("original_phrase") val originalPhrase: String? = null,
    @SerialName("corrected_phrase") val correctedPhrase: String? = null,
    @SerialName("index_matches") val indexMatches: List<SearchItemDto> = emptyList(),
    @SerialName("book_name_matches") val bookNameMatches: List<SearchItemDto> = emptyList(),
    @SerialName("book_matches") val bookMatches: List<SearchItemDto> = emptyList(),
    @SerialName("reference_matches") val referenceMatches: List<SearchItemDto> = emptyList(),
    val matches: List<SearchItemDto> = emptyList(),
    @SerialName("search_reference") val searchReference: SearchReferenceDto? = null,
    val suggestions: List<SearchItemDto> = emptyList(),
    val error: String? = null,
)

@Serializable
data class SearchReferenceDto(
    val label: String? = null,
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
    @SerialName("match_kind") val matchKind: String? = null,
    val name: String? = null,
    val title: String? = null,
    val text: String? = null,
    val series: String? = null,
    @SerialName("mp3_path") val mp3Path: String? = null,
    @SerialName("bible_text") val bibleText: String? = null,
    val count: Int? = null,
    val timestamp: Double? = null,
    val highlight: String? = null,
    @SerialName("highlight_html") val highlightHtml: String? = null,
    @SerialName("sermon_page") val sermonPage: String? = null,
    @SerialName("file_path") val filePath: String? = null,
    @SerialName("book_id") val bookId: String? = null,
    @SerialName("book_title") val bookTitle: String? = null,
    val chapter: Int? = null,
    @SerialName("reference_label") val referenceLabel: String? = null,
    val source: String? = null,
    val category: String? = null,
    val author: String? = null,
    @SerialName("chapter_count") val chapterCount: Int? = null,
)

@Serializable
data class EnhanceModeDto(
    val available: Boolean = false,
    val id: String? = null,
    val name: String? = null,
    @SerialName("latency_sec") val latencySec: Double = 0.0,
    @SerialName("latency_ms") val latencyMs: Double? = null,
    @SerialName("latency_method") val latencyMethod: String? = null,
)

@Serializable
data class EnhanceStatusDto(
    val e1: EnhanceModeDto? = null,
    val e2: EnhanceModeDto? = null,
    val e3: EnhanceModeDto? = null,
)

@Serializable
data class EnhanceLatencyDto(
    @SerialName("latency_sec") val latencySec: Double? = null,
    @SerialName("latency_ms") val latencyMs: Double? = null,
    val available: Boolean? = null,
)

@Serializable
data class PassageVerseDto(
    val verse: Int = 0,
    val section: Int? = null,
    val text: String = "",
    val chapter: Int? = null,
    @SerialName("chapterTitle") val chapterTitle: String? = null,
)

@Serializable
data class PassageDto(
    @Serializable(with = FlexStringSerializer::class)
    val book: String? = null,
    val chapter: Int? = null,
    val verse: Int? = null,
    val endVerse: Int? = null,
    val endChapter: Int? = null,
    val section: Int? = null,
    val endSection: Int? = null,
    val label: String? = null,
    val translation: String? = null,
    val fallbackFrom: String? = null,
    val kind: String? = null,
    val version: String? = null,
    val verses: List<PassageVerseDto> = emptyList(),
)

@Serializable
data class ParsePassageDto(
    val passage: PassageDto? = null,
    val refs: List<PassageRefDto> = emptyList(),
)

@Serializable
data class PassageRefDto(
    @Serializable(with = FlexStringSerializer::class)
    val book: String? = null,
    val chapter: Int? = null,
    val verse: Int? = null,
    val endVerse: Int? = null,
    val section: Int? = null,
    val raw: String? = null,
    val label: String? = null,
    val hasVerse: Boolean? = null,
)

@Serializable
data class SermonMetaDto(
    val found: Boolean = false,
    val panel: String? = null,
    val title: String? = null,
    val series: String? = null,
    @SerialName("Series") val seriesAlt: String? = null,
    @SerialName("bible_text") val bibleText: String? = null,
    @SerialName("sermon_page") val sermonPage: String? = null,
    @SerialName("sermon_id") val sermonId: String? = null,
    val passage: PassageDto? = null,
    val refs: List<PassageRefDto> = emptyList(),
    @SerialName("institutes_refs") val institutesRefs: List<PassageRefDto> = emptyList(),
    @SerialName("institutes_passage") val institutesPassage: PassageDto? = null,
    @SerialName("wcf_refs") val wcfRefs: List<PassageRefDto> = emptyList(),
    @SerialName("wcf_passage") val wcfPassage: PassageDto? = null,
)

@Serializable
data class WcfCatalogDto(
    val chapters: List<WcfChapterDto> = emptyList(),
)

@Serializable
data class WcfChapterDto(
    val chapter: Int,
    val title: String = "",
    val sections: List<Int> = emptyList(),
)

@Serializable
data class InstitutesVersionsDto(
    val default: String? = null,
    val versions: List<InstitutesVersionDto> = emptyList(),
)

@Serializable
data class InstitutesVersionDto(
    val id: String,
    val label: String = "",
    val translator: String? = null,
)

@Serializable
data class InstitutesCatalogDto(
    val version: String? = null,
    val books: List<InstitutesBookDto> = emptyList(),
)

@Serializable
data class InstitutesBookDto(
    val book: Int = 0,
    val title: String = "",
    val chapters: List<Int> = emptyList(),
)

@Serializable
data class TtsStatusDto(
    val enabled: Boolean = false,
    @SerialName("piper_available") val piperAvailable: Boolean = false,
    @SerialName("default_voice") val defaultVoice: String? = null,
    val voices: List<TtsVoiceDto> = emptyList(),
)

@Serializable
data class TtsVoiceDto(
    val id: String? = null,
    val available: Boolean = false,
)

enum class PlaybackMode { MP3, HLS, STREAM, UNAVAILABLE }

data class PlaybackResolution(
    val mode: PlaybackMode,
    val mp3Path: String,
    val mediaPath: String?,
    val mediaBackend: String? = null,
    val b2BaseUrl: String? = null,
    val audioSource: String? = null,
    val audioVersions: List<String> = emptyList(),
    val v2Audio: Boolean = false,
    val renderedAudio: Boolean = false,
    val audioUrl: String? = null,
    val v1AudioUrl: String? = null,
    val v2AudioUrl: String? = null,
    val renderedAudioUrl: String? = null,
    val localAudioUrl: String? = null,
    val portalAudioUrl: String? = null,
    val hlsUrl: String? = null,
    val srtPath: String? = null,
    val transcriptSource: String? = null,
    val v2Transcript: Boolean = false,
    val srtUrl: String? = null,
    val v2SrtUrl: String? = null,
    val v1SrtUrl: String? = null,
    val localSrtUrl: String? = null,
    val portalSrtUrl: String? = null,
    val renderedSrtUrl: String? = null,
    val v2AudioSrtUrl: String? = null,
    val audioFallback: List<String> = emptyList(),
    val renderedAudioFallback: List<String> = emptyList(),
    val transcriptFallback: List<String> = emptyList(),
    val esV1AudioUrl: String? = null,
    val esV1SrtUrl: String? = null,
    val esV2SrtUrl: String? = null,
    val mediaLang: String = MediaLang.EN,
    val spanishVoice: Boolean = false,
) {
    val hasRenderedAudio: Boolean get() = v2Audio || renderedAudio

    val hasAudio: Boolean
        get() = mode != PlaybackMode.UNAVAILABLE && (
            !mediaPath.isNullOrBlank() ||
                audioFallback.isNotEmpty() ||
                renderedAudioFallback.isNotEmpty() ||
                !audioUrl.isNullOrBlank() ||
                !v1AudioUrl.isNullOrBlank() ||
                !v2AudioUrl.isNullOrBlank() ||
                !hlsUrl.isNullOrBlank()
            )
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
    val timestampSec: Double? = null,
    val highlightHtml: String? = null,
    val text: String? = null,
    val sermonPage: String? = null,
    val bookId: String? = null,
    val source: String? = null,
)

data class SearchResults(
    val series: List<SearchHit>,
    val lessons: List<SearchHit>,
    val keywords: List<SearchHit> = emptyList(),
    val scripture: List<SearchHit> = emptyList(),
    val phrase: String = "",
    val correctedPhrase: String? = null,
    val scriptureLabel: String? = null,
    val error: String? = null,
) {
    fun isEmpty(): Boolean =
        series.isEmpty() && lessons.isEmpty() && keywords.isEmpty() && scripture.isEmpty()

    fun summaryLine(): String {
        if (isEmpty()) return "No matches"
        val parts = mutableListOf<String>()
        if (series.isNotEmpty()) parts += "${series.size} series"
        if (lessons.isNotEmpty()) parts += "${lessons.size} lessons"
        if (scripture.isNotEmpty()) {
            parts += if (!scriptureLabel.isNullOrBlank()) scriptureLabel else "${scripture.size} scripture"
        }
        if (keywords.isNotEmpty()) parts += "${keywords.size} keywords"
        return parts.joinToString(" · ")
    }
}

data class EnhanceStatus(
    val e3Available: Boolean,
    val e3LatencySec: Double,
    val e3Name: String,
    val pending: Boolean,
)

enum class StudyPanel { Bible, Wcf, Institutes }

enum class KjvMode { Auto, Manual, Hide }

@Serializable
data class BrandLogoUrls(
    val svg: String? = null,
    val png: String? = null,
    @SerialName("png_512") val png512: String? = null,
    @SerialName("png_192") val png192: String? = null,
    @SerialName("favicon_32") val favicon32: String? = null,
    @SerialName("apple_touch_icon") val appleTouchIcon: String? = null,
)

@Serializable
data class BrandDto(
    @SerialName("site_name") val siteName: String? = null,
    val subtitle: String? = null,
    val logo: BrandLogoUrls = BrandLogoUrls(),
    @SerialName("logo_versioned") val logoVersioned: BrandLogoUrls = BrandLogoUrls(),
    @SerialName("logo_height") val logoHeight: Int = 46,
    @SerialName("logo_gap") val logoGap: Int = 11,
    val version: String = "",
    @SerialName("updated_at") val updatedAt: String? = null,
)
