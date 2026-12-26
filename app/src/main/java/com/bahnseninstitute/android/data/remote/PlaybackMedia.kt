package com.bahnseninstitute.android.data.remote

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.ByteArrayOutputStream

/**
 * Percent-encodes unsafe characters in URL path segments without double-encoding
 * already-escaped sequences. Needed because `/playback` (and some portal pages)
 * may emit B2 URLs with raw spaces such as `v1/1 Peter/file.mp3`.
 */
object MediaUrlNormalizer {
    fun normalize(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val schemeSep = trimmed.indexOf("://")
        if (schemeSep < 0) {
            return encodeSpaces(trimmed)
        }
        val afterScheme = schemeSep + 3
        val pathStart = trimmed.indexOf('/', afterScheme)
        if (pathStart < 0) return encodeSpaces(trimmed)
        val origin = trimmed.substring(0, pathStart)
        val rest = trimmed.substring(pathStart)
        val queryStart = rest.indexOf('?')
        val fragmentStart = rest.indexOf('#')
        val pathEnd = when {
            queryStart >= 0 && (fragmentStart < 0 || queryStart < fragmentStart) -> queryStart
            fragmentStart >= 0 -> fragmentStart
            else -> rest.length
        }
        val path = rest.substring(0, pathEnd)
        val suffix = encodeSpaces(rest.substring(pathEnd))
        val encodedPath = path.split('/').joinToString("/") { segment ->
            if (segment.isEmpty()) segment else encodePathSegment(segment)
        }
        val assembled = origin + encodedPath + suffix
        return assembled.toHttpUrlOrNull()?.toString() ?: assembled
    }

    fun toHttpUrl(raw: String?): HttpUrl? = normalize(raw)?.toHttpUrlOrNull()

    internal fun encodePathSegment(segment: String): String {
        val decoded = decodePercent(segment)
        val out = StringBuilder(decoded.length + 8)
        for (byte in decoded.toByteArray(Charsets.UTF_8)) {
            val c = byte.toInt() and 0xFF
            if (isUnreservedPathByte(c)) {
                out.append(c.toChar())
            } else {
                out.append('%')
                out.append(HEX[c ushr 4])
                out.append(HEX[c and 0x0F])
            }
        }
        return out.toString()
    }

    internal fun decodePercent(input: String): String {
        if ('%' !in input) return input
        val bytes = ByteArrayOutputStream(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == '%' && i + 2 < input.length) {
                val value = input.substring(i + 1, i + 3).toIntOrNull(16)
                if (value != null) {
                    bytes.write(value)
                    i += 3
                    continue
                }
            }
            val encoded = ch.toString().toByteArray(Charsets.UTF_8)
            bytes.write(encoded, 0, encoded.size)
            i++
        }
        return bytes.toString(Charsets.UTF_8.name())
    }

    private fun encodeSpaces(value: String): String = value.replace(" ", "%20")

    private fun isUnreservedPathByte(c: Int): Boolean =
        c in 'A'.code..'Z'.code ||
            c in 'a'.code..'z'.code ||
            c in '0'.code..'9'.code ||
            c == '-'.code ||
            c == '.'.code ||
            c == '_'.code ||
            c == '~'.code

    private val HEX = "0123456789ABCDEF".toCharArray()
}

object PlaybackFallback {
    const val DEFAULT_B2_BASE_URL = "https://f005.backblazeb2.com/file/bahnsen-institute-media/"

    /**
     * Collection `/playback` currently returns `mode: stream` + `media_backend: b2`
     * without `audio_fallback` / `rendered_audio_fallback` / `transcript_fallback`.
     * Fill the same B2-then-library URL lists the portal used to emit so rendered
     * vs original audio and transcripts keep working.
     */
    fun completeLibraryMedia(
        resolution: PlaybackResolution,
        libraryBaseUrl: String? = null,
    ): PlaybackResolution {
        if (resolution.mode == PlaybackMode.UNAVAILABLE) return resolution
        val mp3Path = resolution.mp3Path
        if (mp3Path.isBlank()) return resolution
        val mp3Segments = splitPath(mp3Path)
        if (mp3Segments.isEmpty()) return resolution
        val srtPath = resolution.srtPath?.takeIf { it.isNotBlank() } ?: srtPathFor(mp3Path)
        val srtSegments = splitPath(srtPath)
        val libraryBase = libraryBaseUrl?.let { MediaUrlNormalizer.normalize(it) }

        val inferredB2 = inferB2Base(
            listOf(
                resolution.b2BaseUrl,
                resolution.renderedSrtUrl,
                resolution.v2AudioSrtUrl,
                resolution.v2AudioUrl,
                resolution.renderedAudioUrl,
                resolution.v1AudioUrl,
                resolution.audioUrl,
                resolution.v2SrtUrl,
                resolution.srtUrl,
                resolution.v1SrtUrl,
            ) + resolution.audioFallback + resolution.renderedAudioFallback + resolution.transcriptFallback,
        )
        val useB2 = resolution.mediaBackend.equals("b2", ignoreCase = true) || inferredB2 != null
        val b2Base = when {
            !useB2 -> null
            else -> inferredB2 ?: DEFAULT_B2_BASE_URL
        }

        val v1Audio = firstUrl(
            resolution.v1AudioUrl,
            b2Base?.let { appendSegments(it, listOf("v1") + mp3Segments) },
        )
        val v2Audio = if (resolution.hasRenderedAudio) {
            firstUrl(
                resolution.v2AudioUrl,
                resolution.renderedAudioUrl,
                b2Base?.let { appendSegments(it, listOf("v2", "audio") + mp3Segments) },
            )
        } else {
            firstUrl(resolution.v2AudioUrl, resolution.renderedAudioUrl)
        }
        val portalAudio = firstUrl(
            resolution.portalAudioUrl,
            libraryBase?.let { appendSegments(it, listOf("audio") + mp3Segments) },
        )
        val audioUrl = firstUrl(resolution.audioUrl, v1Audio, portalAudio)
        val localAudio = firstUrl(
            resolution.localAudioUrl,
            portalAudio?.let { if ('?' in it) it else "$it?source=local" },
        )
        val hlsUrl = firstUrl(
            resolution.hlsUrl,
            libraryBase?.let { appendSegments(it, listOf("audio") + hlsSegments(mp3Path)) },
        )
        val v1Srt = firstUrl(
            resolution.v1SrtUrl,
            b2Base?.let { appendSegments(it, listOf("v1") + srtSegments) },
        )
        val v2Srt = firstUrl(
            resolution.v2SrtUrl,
            resolution.srtUrl,
            b2Base?.takeIf { resolution.v2Transcript }?.let {
                appendSegments(it, listOf("v2", "transcripts") + srtSegments)
            },
        )
        val renderedSrt = firstUrl(
            resolution.renderedSrtUrl,
            resolution.v2AudioSrtUrl,
            b2Base?.takeIf { resolution.hasRenderedAudio }?.let {
                appendSegments(it, listOf("v2", "audio") + srtSegments)
            },
        )
        val portalSrt = firstUrl(
            resolution.portalSrtUrl,
            libraryBase?.let { appendSegments(it, listOf("audio") + srtSegments) },
        )
        val localSrt = firstUrl(
            resolution.localSrtUrl,
            portalSrt?.let { if ('?' in it) it else "$it?source=local" },
        )

        val filled = resolution.copy(
            b2BaseUrl = firstUrl(resolution.b2BaseUrl, b2Base),
            audioUrl = audioUrl,
            v1AudioUrl = v1Audio,
            v2AudioUrl = v2Audio,
            renderedAudioUrl = firstUrl(resolution.renderedAudioUrl, v2Audio),
            localAudioUrl = localAudio,
            portalAudioUrl = portalAudio,
            hlsUrl = hlsUrl,
            srtPath = srtPath,
            srtUrl = firstUrl(resolution.srtUrl, v2Srt, v1Srt, portalSrt),
            v2SrtUrl = v2Srt,
            v1SrtUrl = v1Srt,
            localSrtUrl = localSrt,
            portalSrtUrl = portalSrt,
            renderedSrtUrl = renderedSrt,
            v2AudioSrtUrl = firstUrl(resolution.v2AudioSrtUrl, renderedSrt),
        )

        val audioFallback = filled.audioFallback.ifEmpty {
            distinctNormalized(listOfNotNull(filled.v1AudioUrl, filled.audioUrl, filled.portalAudioUrl))
        }
        val renderedAudioFallback = filled.renderedAudioFallback.ifEmpty {
            if (filled.hasRenderedAudio) {
                distinctNormalized(
                    listOfNotNull(filled.v2AudioUrl, filled.renderedAudioUrl, filled.v1AudioUrl, filled.portalAudioUrl),
                )
            } else {
                audioFallback
            }
        }
        val transcriptFallback = filled.transcriptFallback.ifEmpty {
            distinctNormalized(
                listOfNotNull(filled.v2SrtUrl, filled.srtUrl, filled.v1SrtUrl, filled.portalSrtUrl),
            )
        }
        return filled.copy(
            audioFallback = audioFallback,
            renderedAudioFallback = renderedAudioFallback,
            transcriptFallback = transcriptFallback,
        )
    }

    fun audioChain(
        resolution: PlaybackResolution,
        preferRendered: Boolean,
        portalMediaUrl: String? = null,
    ): List<String> {
        val useRendered = preferRendered && resolution.hasRenderedAudio
        val listed = if (useRendered) {
            resolution.renderedAudioFallback.ifEmpty {
                listOfNotNull(
                    resolution.v2AudioUrl,
                    resolution.renderedAudioUrl,
                    resolution.v1AudioUrl,
                    resolution.audioUrl,
                    resolution.portalAudioUrl,
                )
            }
        } else {
            resolution.audioFallback.ifEmpty {
                listOfNotNull(
                    resolution.v1AudioUrl,
                    resolution.audioUrl,
                    resolution.portalAudioUrl,
                )
            }
        }
        val withHls = listed + listOfNotNull(resolution.hlsUrl)
        val normalized = distinctNormalized(withHls)
        if (normalized.isNotEmpty()) return normalized
        return distinctNormalized(listOfNotNull(portalMediaUrl))
    }

    fun transcriptChain(
        resolution: PlaybackResolution,
        portalSrtUrl: String,
        preferRendered: Boolean = false,
    ): List<String> {
        val renderedAligned = if (preferRendered && resolution.hasRenderedAudio) {
            listOfNotNull(
                resolution.renderedSrtUrl,
                resolution.v2AudioSrtUrl,
                resolution.v2AudioUrl?.let { replaceMp3WithSrt(it) },
                resolution.renderedAudioUrl?.let { replaceMp3WithSrt(it) },
            )
        } else {
            emptyList()
        }
        val listed = resolution.transcriptFallback.ifEmpty {
            listOfNotNull(
                resolution.v2SrtUrl,
                resolution.srtUrl,
                resolution.v1SrtUrl,
                resolution.portalSrtUrl,
            )
        }
        val withPortal = if (listed.isEmpty()) listOf(portalSrtUrl) else listed
        return distinctNormalized(renderedAligned + withPortal)
    }

    fun txtChain(
        resolution: PlaybackResolution,
        downloadTxtUrl: String,
        portalTxtUrl: String,
    ): List<String> {
        val fromAudio = listOfNotNull(
            resolution.v2AudioUrl,
            resolution.renderedAudioUrl,
            resolution.v1AudioUrl,
            resolution.audioUrl,
            resolution.portalAudioUrl,
            resolution.localAudioUrl,
        ).mapNotNull { replaceMp3WithTxt(it) }
        return distinctNormalized(listOf(downloadTxtUrl) + fromAudio + portalTxtUrl)
    }

    fun replaceMp3WithTxt(url: String): String? = replaceMp3With(url, ".txt")

    fun replaceMp3WithSrt(url: String): String? = replaceMp3With(url, ".srt")

    fun replaceMp3With(url: String, extension: String): String? {
        val normalized = MediaUrlNormalizer.normalize(url) ?: return null
        val query = normalized.indexOf('?')
        val fragment = normalized.indexOf('#')
        val cut = when {
            query >= 0 && (fragment < 0 || query < fragment) -> query
            fragment >= 0 -> fragment
            else -> normalized.length
        }
        val base = normalized.substring(0, cut)
        if (!base.endsWith(".mp3", ignoreCase = true)) return null
        val ext = if (extension.startsWith(".")) extension else ".$extension"
        return base.dropLast(4) + ext + normalized.substring(cut)
    }

    fun isHls(url: String): Boolean {
        val path = url.substringBefore('#').substringBefore('?')
        return path.endsWith(".m3u8", ignoreCase = true)
    }

    /** MP3-only chain for on-disk downloads — HLS playlists are not cacheable as a single file. */
    fun mp3DownloadChain(
        resolution: PlaybackResolution,
        preferRendered: Boolean,
        portalMediaUrl: String? = null,
    ): List<String> = audioChain(resolution, preferRendered, portalMediaUrl)
        .filterNot { isHls(it) }

    const val AUDIO_RENDERED = "rendered"
    const val AUDIO_ORIGINAL = "original"

    fun audioVersionOf(url: String): String {
        val path = url.substringBefore('#').substringBefore('?').lowercase()
        return if (isRenderedAudioPath(path)) AUDIO_RENDERED else AUDIO_ORIGINAL
    }

    /** Treats legacy `"v2"` rows from older app versions as rendered audio. */
    fun isRenderedVersion(version: String): Boolean {
        val normalized = version.trim().lowercase()
        return normalized == AUDIO_RENDERED || normalized == "v2"
    }

    fun matchesRequestedVersion(storedVersion: String, useRendered: Boolean): Boolean =
        isRenderedVersion(storedVersion) == useRendered

    private fun isRenderedAudioPath(path: String): Boolean {
        if ("/v2/transcripts/" in path) return false
        return "/v2/" in path || "/rendered/" in path
    }

    fun distinctNormalized(urls: List<String?>): List<String> {
        val seen = LinkedHashSet<String>()
        for (raw in urls) {
            val normalized = MediaUrlNormalizer.normalize(raw) ?: continue
            if (normalized.isNotBlank()) seen += normalized
        }
        return seen.toList()
    }

    internal fun inferB2Base(urls: List<String?>): String? {
        for (raw in urls) {
            val normalized = MediaUrlNormalizer.normalize(raw) ?: continue
            for (marker in B2_PATH_MARKERS) {
                val index = normalized.indexOf(marker)
                if (index > 0) {
                    return MediaUrlNormalizer.normalize(normalized.substring(0, index) + "/")
                }
            }
        }
        return null
    }

    internal fun appendSegments(base: String, segments: List<String>): String? {
        val url = MediaUrlNormalizer.normalize(base)?.toHttpUrlOrNull() ?: return null
        val builder = url.newBuilder()
        for (segment in segments) {
            if (segment.isNotEmpty()) builder.addPathSegment(segment)
        }
        return builder.build().toString()
    }

    private fun firstUrl(vararg values: String?): String? =
        values.firstNotNullOfOrNull { MediaUrlNormalizer.normalize(it) }

    private fun splitPath(relative: String): List<String> =
        relative.split('/').filter { it.isNotEmpty() }

    private fun srtPathFor(mp3Path: String): String =
        mp3Path.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".srt")

    private fun hlsSegments(mp3Path: String): List<String> {
        val parts = splitPath(mp3Path).toMutableList()
        if (parts.isEmpty()) return emptyList()
        parts[parts.lastIndex] = parts.last().replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), "")
        parts += "index.m3u8"
        return parts
    }

    private val B2_PATH_MARKERS = listOf("/v2/audio/", "/v2/transcripts/", "/v1/")
}

/** Walks ordered media URLs after a source/HTTP failure, preserving caller-supplied order. */
class SourceFallbackWalker {
    private var urls: List<String> = emptyList()
    var index: Int = 0
        private set

    fun reset(newUrls: List<String>) {
        urls = newUrls
        index = 0
    }

    fun current(): String? = urls.getOrNull(index)

    fun advanceOnFailure(): String? {
        if (index + 1 >= urls.size) return null
        index += 1
        return urls[index]
    }

    val size: Int get() = urls.size
}
