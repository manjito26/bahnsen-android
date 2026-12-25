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
