package com.bahnseninstitute.android.data.remote

import com.google.common.truth.Truth.assertThat
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Test

class MediaUrlNormalizerTest {
    @Test
    fun encodesSpacesInPathSegments() {
        val raw = "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1 Peter/1_Peter_11_1_of_42.mp3"
        val normalized = MediaUrlNormalizer.normalize(raw)
        assertThat(normalized).isEqualTo(
            "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
        )
        assertThat(MediaUrlNormalizer.toHttpUrl(raw)?.toString()).isEqualTo(normalized)
    }

    @Test
    fun doesNotDoubleEncodePercentSequences() {
        val raw = "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3"
        assertThat(MediaUrlNormalizer.normalize(raw)).isEqualTo(raw)
        assertThat(raw.toHttpUrl().toString()).isEqualTo(raw)
    }

    @Test
    fun preservesQueryAndFragment() {
        val raw = "https://www.bahnseninstitute.com/collection/audio/1 Peter/file.mp3?source=local#cue"
        val normalized = MediaUrlNormalizer.normalize(raw)
        assertThat(normalized).isEqualTo(
            "https://www.bahnseninstitute.com/collection/audio/1%20Peter/file.mp3?source=local#cue",
        )
    }

    @Test
    fun encodesUnsafeCharactersWithoutTouchingUnreserved() {
        val raw = "https://cdn.example.com/v1/Law & Gospel/file.mp3"
        val normalized = MediaUrlNormalizer.normalize(raw)!!
        assertThat(normalized).contains("Law%20%26%20Gospel")
        assertThat(normalized).endsWith("/file.mp3")
        assertThat(MediaUrlNormalizer.toHttpUrl(raw)).isNotNull()
    }

    @Test
    fun blankAndNullAreNull() {
        assertThat(MediaUrlNormalizer.normalize(null)).isNull()
        assertThat(MediaUrlNormalizer.normalize("  ")).isNull()
    }
}

class PlaybackFallbackTest {
    @Test
    fun originalAudioWalksV1ThenPortalThenHls() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V1, "1 Peter/1_Peter_11_1_of_42.mp3")
        val chain = PlaybackFallback.audioChain(resolution, preferRendered = false)
        assertThat(chain).hasSize(3)
        assertThat(chain[0]).contains("/v1/1%20Peter/")
        assertThat(chain[0]).endsWith(".mp3")
        assertThat(chain[1]).isEqualTo("https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3")
        assertThat(chain[2]).endsWith("/index.m3u8")
        assertThat(PlaybackFallback.isHls(chain[2])).isTrue()
        assertThat(chain.distinct()).hasSize(3)
    }

    @Test
    fun renderedPreferenceIsIgnoredWhenV2AudioIsMissing() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V1, "1 Peter/1_Peter_11_1_of_42.mp3")
        val rendered = PlaybackFallback.audioChain(resolution, preferRendered = true)
        val original = PlaybackFallback.audioChain(resolution, preferRendered = false)
        assertThat(rendered).isEqualTo(original)
        assertThat(rendered[0]).contains("/v1/")
        assertThat(rendered.none { it.contains("/v2/1%20Peter/") }).isTrue()
    }

    @Test
    fun renderedAudioWalksV2ThenV1ThenPortalThenHls() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V2, "1 Peter/1_Peter_11_1_of_42.mp3")
        val chain = PlaybackFallback.audioChain(resolution, preferRendered = true)
        assertThat(chain).hasSize(4)
        assertThat(chain[0]).contains("/v2/audio/1%20Peter/")
        assertThat(chain[1]).contains("/v1/1%20Peter/")
        assertThat(chain[2]).contains("/collection/audio/1%20Peter/")
        assertThat(chain[2]).endsWith(".mp3")
        assertThat(chain[3]).endsWith("/index.m3u8")
    }

    @Test
    fun originalChainOnV2LectureSkipsRenderedUrl() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V2, "1 Peter/1_Peter_11_1_of_42.mp3")
        val chain = PlaybackFallback.audioChain(resolution, preferRendered = false)
        assertThat(chain[0]).contains("/v1/")
        assertThat(chain.none { it.contains("/v2/audio/") }).isTrue()
        assertThat(chain.last()).endsWith("/index.m3u8")
    }

    @Test
    fun transcriptWalksV2ThenV1ThenPortal() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V1, "1 Peter/1_Peter_11_1_of_42.mp3")
        val chain = PlaybackFallback.transcriptChain(
            resolution,
            "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt",
        )
        assertThat(chain).hasSize(3)
        assertThat(chain[0]).contains("/v2/transcripts/")
        assertThat(chain[1]).contains("/v1/1%20Peter/")
        assertThat(chain[2]).isEqualTo("https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt")
    }

    @Test
    fun renderedTranscriptPrefersV2AudioAlignedSrtBeforeTranscriptFallback() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V2, "1 Peter/1_Peter_11_1_of_42.mp3")
        val portal = "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt"
        val rendered = PlaybackFallback.transcriptChain(resolution, portal, preferRendered = true)
        val original = PlaybackFallback.transcriptChain(resolution, portal, preferRendered = false)
        assertThat(rendered[0]).contains("/v2/audio/1%20Peter/")
        assertThat(rendered[0]).endsWith(".srt")
        assertThat(rendered[1]).contains("/v2/transcripts/")
        assertThat(rendered[2]).contains("/v1/1%20Peter/")
        assertThat(rendered[3]).isEqualTo(portal)
        assertThat(original[0]).contains("/v2/transcripts/")
        assertThat(original.none { it.contains("/v2/audio/") }).isTrue()
        assertThat(rendered[0]).isNotEqualTo(original[0])
    }

    @Test
    fun renderedSrtUrlAndV2AudioSrtUrlWinWhenPlaybackAddsThem() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V2, "1 Peter/1_Peter_11_1_of_42.mp3").copy(
            renderedSrtUrl = "https://cdn.example/rendered.srt",
            v2AudioSrtUrl = "https://cdn.example/v2-audio.srt",
        )
        val chain = PlaybackFallback.transcriptChain(
            resolution,
            "https://portal.example/file.srt",
            preferRendered = true,
        )
        assertThat(chain[0]).isEqualTo("https://cdn.example/rendered.srt")
        assertThat(chain[1]).isEqualTo("https://cdn.example/v2-audio.srt")
        assertThat(chain[2]).contains("/v2/audio/")
        assertThat(chain[2]).endsWith(".srt")
        assertThat(chain[3]).contains("/v2/transcripts/")
    }

    @Test
    fun legacyPayloadFallsBackToPortalMediaUrl() {
        val resolution = PlaybackParser.parse(
            """{"mode":"hls","mp3_path":"Law/1.mp3","path":"Law/1/index.m3u8"}""",
            "Law/1.mp3",
        )
        val chain = PlaybackFallback.audioChain(
            resolution,
            preferRendered = true,
            portalMediaUrl = "https://www.bahnseninstitute.com/collection/audio/Law/1/index.m3u8",
        )
        assertThat(chain).containsExactly("https://www.bahnseninstitute.com/collection/audio/Law/1/index.m3u8")
    }

    @Test
    fun doesNotDuplicateHlsWhenAlreadyListed() {
        val parsed = PlaybackParser.parse(LIVE_PLAYBACK_V1, "1 Peter/1_Peter_11_1_of_42.mp3")
        val resolution = parsed.copy(audioFallback = parsed.audioFallback + listOfNotNull(parsed.hlsUrl))
        val chain = PlaybackFallback.audioChain(resolution, preferRendered = false)
        assertThat(chain.count { PlaybackFallback.isHls(it) }).isEqualTo(1)
        assertThat(chain.last()).isEqualTo(parsed.hlsUrl)
    }

    @Test
    fun mp3DownloadChainDropsHlsAndKeepsB2ThenPortal() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V2, "1 Peter/1_Peter_11_1_of_42.mp3")
        val chain = PlaybackFallback.mp3DownloadChain(resolution, preferRendered = true)
        assertThat(chain).hasSize(3)
        assertThat(chain[0]).contains("/v2/")
        assertThat(chain[1]).contains("/v1/")
        assertThat(chain[2]).contains("/collection/audio/")
        assertThat(chain.none { PlaybackFallback.isHls(it) }).isTrue()
        assertThat(PlaybackFallback.audioVersionOf(chain[0])).isEqualTo("rendered")
        assertThat(PlaybackFallback.audioVersionOf(chain[1])).isEqualTo("original")
        assertThat(PlaybackFallback.audioVersionOf(chain[2])).isEqualTo("original")
        assertThat(PlaybackFallback.matchesRequestedVersion("rendered", useRendered = true)).isTrue()
        assertThat(PlaybackFallback.matchesRequestedVersion("v2", useRendered = true)).isTrue()
        assertThat(PlaybackFallback.matchesRequestedVersion("original", useRendered = true)).isFalse()
    }

    @Test
    fun walkerAdvancesPastFailedSourceAndStopsAtEnd() {
        val urls = listOf(
            "https://b2.example/v2.mp3",
            "https://b2.example/v1.mp3",
            "https://portal.example/audio.mp3",
        )
        val walker = SourceFallbackWalker()
        walker.reset(urls)
        assertThat(walker.current()).isEqualTo(urls[0])
        assertThat(walker.advanceOnFailure()).isEqualTo(urls[1])
        assertThat(walker.index).isEqualTo(1)
        assertThat(walker.advanceOnFailure()).isEqualTo(urls[2])
        assertThat(walker.advanceOnFailure()).isNull()
        assertThat(walker.current()).isEqualTo(urls[2])
    }

    @Test
    fun txtChainDerivesTxtFromMp3AudioUrls() {
        val resolution = PlaybackParser.parse(LIVE_PLAYBACK_V1, "1 Peter/1_Peter_11_1_of_42.mp3")
        val chain = PlaybackFallback.txtChain(
            resolution,
            downloadTxtUrl = "https://www.bahnseninstitute.com/collection/download_txt/1%20Peter/1_Peter_11_1_of_42.txt",
            portalTxtUrl = "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.txt",
        )
        assertThat(chain.first()).contains("/download_txt/")
        assertThat(chain.any { it.contains("/v1/1%20Peter/") && it.substringBefore('?').endsWith(".txt") }).isTrue()
        assertThat(chain.last().substringBefore('?')).endsWith(".txt")
        assertThat(chain.none { it.substringBefore('?').endsWith(".mp3") }).isTrue()
    }

    @Test
    fun liveCollectionStreamFillsB2ThenLibraryFallbacks() {
        val parsed = PlaybackParser.parse(LIVE_PLAYBACK_COLLECTION_STREAM, "1 Peter/1_Peter_11_1_of_42.mp3")
        val resolution = PlaybackFallback.completeLibraryMedia(
            parsed,
            "https://www.bahnseninstitute.com/collection/",
        )
        assertThat(resolution.mode).isEqualTo(PlaybackMode.STREAM)
        assertThat(resolution.mediaBackend).isEqualTo("b2")
        assertThat(resolution.b2BaseUrl).isEqualTo(PlaybackFallback.DEFAULT_B2_BASE_URL)
        assertThat(resolution.v1AudioUrl).isEqualTo(
            "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
        )
        assertThat(resolution.v2AudioUrl).isEqualTo(
            "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/audio/1%20Peter/1_Peter_11_1_of_42.mp3",
        )
        assertThat(resolution.portalAudioUrl).isEqualTo(
            "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.mp3",
        )
        assertThat(resolution.hlsUrl).isEqualTo(
            "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42/index.m3u8",
        )
        assertThat(resolution.renderedSrtUrl).endsWith("/v2/audio/1%20Peter/1_Peter_11_1_of_42.srt")

        val original = PlaybackFallback.audioChain(resolution, preferRendered = false)
        assertThat(original[0]).contains("/v1/1%20Peter/")
        assertThat(original[1]).isEqualTo(resolution.portalAudioUrl)
        assertThat(original.last()).isEqualTo(resolution.hlsUrl)
        assertThat(original.none { it.contains("/v2/audio/") && it.endsWith(".mp3") }).isTrue()

        val rendered = PlaybackFallback.audioChain(resolution, preferRendered = true)
        assertThat(rendered[0]).contains("/v2/audio/1%20Peter/")
        assertThat(rendered[1]).contains("/v1/1%20Peter/")
        assertThat(rendered[2]).isEqualTo(resolution.portalAudioUrl)
        assertThat(rendered.last()).isEqualTo(resolution.hlsUrl)

        val librarySrt = "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt"
        val renderedSrt = PlaybackFallback.transcriptChain(resolution, librarySrt, preferRendered = true)
        val originalSrt = PlaybackFallback.transcriptChain(resolution, librarySrt, preferRendered = false)
        assertThat(renderedSrt[0]).isEqualTo(resolution.renderedSrtUrl)
        assertThat(renderedSrt).contains(
            "https://f005.backblazeb2.com/file/bahnsen-institute-media/v2/transcripts/1%20Peter/1_Peter_11_1_of_42.srt",
        )
        assertThat(originalSrt[0]).contains("/v2/transcripts/")
        assertThat(originalSrt).contains(librarySrt)
        assertThat(originalSrt.none { it.contains("/v2/audio/") }).isTrue()
    }

    @Test
    fun spanishVoiceFromAudioRouteLocationPlaysEsFileThenEnglishOriginal() {
        val parsed = PlaybackParser.parse(LIVE_PLAYBACK_COLLECTION_STREAM, "1 Peter/1_Peter_11_1_of_42.mp3")
        val filled = PlaybackFallback.completeLibraryMedia(
            parsed,
            "https://www.bahnseninstitute.com/collection/",
            lang = MediaLang.ES,
        )
        val location =
            "https://f005.backblazeb2.com/file/bahnsen-institute-media/es/v1/1%20Peter/1_Peter_11_1_of_42.mp3"
        val resolution = PlaybackFallback.applySpanishMedia(
            filled,
            SpanishAudioProbe.fromLocation(location),
        )
        assertThat(resolution.spanishVoice).isTrue()
        val audio = PlaybackFallback.audioChain(resolution, preferRendered = true)
        assertThat(audio[0]).isEqualTo(location)
        assertThat(PlaybackFallback.audioVersionOf(audio[0])).isEqualTo(MediaLang.AUDIO_ES)
        assertThat(audio.any { it.contains("/v1/1%20Peter/") && "/es/" !in it }).isTrue()
        assertThat(audio.none { it.contains("/v2/audio/") && it.endsWith(".mp3") }).isTrue()

        val srt = PlaybackFallback.transcriptChain(
            resolution,
            "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt",
            preferRendered = true,
        )
        assertThat(srt[0]).contains("/collection/audio/")
        assertThat(srt[0]).contains("lang=es")
        assertThat(srt.none { it.contains("/es/v2/") || it.contains("/es/v1/") }).isTrue()
    }

    @Test
    fun spanishModeWithoutVoiceFallsBackToEnglishOriginalNotRendered() {
        val parsed = PlaybackParser.parse(LIVE_PLAYBACK_COLLECTION_STREAM, "1 Peter/1_Peter_11_1_of_42.mp3")
        val filled = PlaybackFallback.completeLibraryMedia(
            parsed,
            "https://www.bahnseninstitute.com/collection/",
            lang = MediaLang.ES,
        )
        val resolution = PlaybackFallback.applySpanishMedia(
            filled,
            SpanishAudioProbe.fromLocation(
                "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/1_Peter_11_1_of_42.mp3",
            ),
        )
        assertThat(resolution.spanishVoice).isFalse()
        val audio = PlaybackFallback.audioChain(resolution, preferRendered = true)
        assertThat(audio[0]).contains("/v1/1%20Peter/")
        assertThat(audio[0]).doesNotContain("/es/")
        assertThat(audio.none { it.contains("/v2/audio/") && it.endsWith(".mp3") }).isTrue()
        assertThat(audio.none { it.contains("lang=es") }).isTrue()
    }

    @Test
    fun unreachableAudioRouteFallsBackToDirectB2SpanishPaths() {
        val parsed = PlaybackParser.parse(LIVE_PLAYBACK_COLLECTION_STREAM, "1 Peter/1_Peter_11_1_of_42.mp3")
        val filled = PlaybackFallback.completeLibraryMedia(
            parsed,
            "https://www.bahnseninstitute.com/collection/",
            lang = MediaLang.ES,
        )
        val resolution = PlaybackFallback.applySpanishMedia(filled, SpanishAudioProbe.UNREACHABLE)
        val audio = PlaybackFallback.audioChain(resolution, preferRendered = false)
        assertThat(audio[0]).contains("/collection/audio/")
        assertThat(audio[0]).contains("lang=es")
        assertThat(audio[1]).contains("/es/v3/audio/1%20Peter/")
        assertThat(audio[2]).contains("/es/v2/audio/1%20Peter/")
        assertThat(audio[3]).contains("/es/v1/1%20Peter/")
        val srt = PlaybackFallback.transcriptChain(
            resolution,
            "https://www.bahnseninstitute.com/collection/audio/1%20Peter/1_Peter_11_1_of_42.srt",
            preferRendered = false,
        )
        assertThat(srt[0]).contains("lang=es")
        assertThat(srt[1]).contains("/es/v2/transcripts/")
        assertThat(srt[2]).contains("/es/v2/1%20Peter/")
        assertThat(srt[3]).contains("/es/v1/1%20Peter/")
    }

    @Test
    fun spanishVoiceLocationRequiresBahnsenInstituteMediaEsPath() {
        assertThat(
            SpanishMedia.isSpanishVoiceLocation(
                "https://f005.backblazeb2.com/file/bahnsen-institute-media/es/v1/A%20Godly%20Attitude/file.mp3",
            ),
        ).isTrue()
        assertThat(
            SpanishMedia.isSpanishVoiceLocation(
                "https://f005.backblazeb2.com/file/bahnsen-institute-media/v1/1%20Peter/file.mp3",
            ),
        ).isFalse()
        assertThat(SpanishMedia.isTranscriptFallback("1")).isTrue()
        assertThat(SpanishMedia.isTranscriptFallback("0")).isFalse()
        assertThat(SpanishMedia.isTranscriptFallback(null)).isFalse()
    }

    @Test
    fun completeLibraryMediaDoesNotOverwriteProvidedFallbackLists() {
        val parsed = PlaybackParser.parse(LIVE_PLAYBACK_V2, "1 Peter/1_Peter_11_1_of_42.mp3")
        val completed = PlaybackFallback.completeLibraryMedia(
            parsed,
            "https://www.bahnseninstitute.com/collection/",
        )
        assertThat(completed.audioFallback).isEqualTo(parsed.audioFallback)
        assertThat(completed.renderedAudioFallback).isEqualTo(parsed.renderedAudioFallback)
        assertThat(completed.transcriptFallback).isEqualTo(parsed.transcriptFallback)
        assertThat(completed.v2AudioUrl).isEqualTo(parsed.v2AudioUrl)
    }
}
