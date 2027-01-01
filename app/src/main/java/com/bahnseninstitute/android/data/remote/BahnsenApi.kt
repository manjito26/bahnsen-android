package com.bahnseninstitute.android.data.remote

import com.bahnseninstitute.android.BuildConfig
import com.bahnseninstitute.android.data.brand.BrandMedia
import com.bahnseninstitute.android.data.offline.ConnectivityTracker
import com.bahnseninstitute.android.util.rethrowIfCancellation
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import kotlinx.serialization.builtins.serializer
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class BahnsenApi(
    private val client: OkHttpClient = defaultClient(),
    private val baseUrl: HttpUrl = BuildConfig.API_BASE_URL.toHttpUrl(),
) {
    @Volatile
    private var lastPlayback: PlaybackResolution? = null

    private val redirectlessClient by lazy {
        client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    fun fetchCatalog(): CatalogSnapshot {
        val body = execute(request("catalog"))
        return CatalogParser.parse(body)
    }

    fun fetchCatalogSummary(): CatalogSnapshot {
        val url = baseUrl.newBuilder()
            .addPathSegment("catalog")
            .addQueryParameter("summary", "1")
            .build()
        return CatalogParser.parse(execute(Request.Builder().url(url).get().build()))
    }

    fun fetchSeries(name: String): SeriesDetailDto {
        val url = baseUrl.newBuilder()
            .addPathSegment("catalog")
            .addPathSegment("series")
            .addQueryParameter("name", name)
            .build()
        return CatalogParser.json.decodeFromString(
            SeriesDetailDto.serializer(),
            execute(Request.Builder().url(url).get().build()),
        )
    }

    fun resolvePlayback(mp3Path: String, lang: String = MediaLang.EN): PlaybackResolution {
        val mediaLang = MediaLang.normalize(lang)
        val url = baseUrl.newBuilder()
            .addPathSegment("playback")
            .addQueryParameter("file", mp3Path)
            .build()
        return try {
            val body = execute(Request.Builder().url(url).get().build())
            val filled = PlaybackFallback.completeLibraryMedia(
                PlaybackParser.parse(body, mp3Path),
                baseUrl.toString(),
                lang = mediaLang,
            )
            val resolved = if (MediaLang.isSpanish(mediaLang)) {
                PlaybackFallback.applySpanishMedia(filled, probeSpanishAudio(mp3Path))
            } else {
                filled
            }
            resolved.also { lastPlayback = it }
        } catch (notFound: HttpException) {
            if (notFound.code == 404) {
                PlaybackParser.unavailable(mp3Path).also { lastPlayback = it }
            } else {
                throw notFound
            }
        }
    }

    /**
     * GET `/collection/audio/<path>.mp3?lang=es` without following the 302.
     * Spanish voice is present only when Location contains
     * `/bahnsen-institute-media/es/`.
     */
    fun probeSpanishAudio(mp3Path: String): SpanishAudioProbe {
        val url = audioUrl(mp3Path).newBuilder()
            .setQueryParameter("lang", MediaLang.ES)
            .build()
        return try {
            redirectlessClient.newCall(
                Request.Builder()
                    .url(url)
                    .get()
                    .header("Range", "bytes=0-0")
                    .build(),
            ).execute().use { response ->
                SpanishAudioProbe.fromLocation(response.header("Location"))
            }
        } catch (t: Throwable) {
            t.rethrowIfCancellation()
            SpanishAudioProbe.UNREACHABLE
        }
    }

    fun fetchTranscript(mp3Path: String, fallbackUrls: List<String> = emptyList()): String =
        fetchTranscriptWithSource(mp3Path, fallbackUrls).srtText

    /**
     * Walks [fallbackUrls] in order and returns the SRT plus the exact URL that
     * actually returned HTTP 200 with a non-empty body — never the preferred URL
     * when that preferred URL 404'd.
     */
    fun fetchTranscriptWithSource(
        mp3Path: String,
        fallbackUrls: List<String> = emptyList(),
    ): FetchedTranscript {
        val urls = transcriptUrlsFor(mp3Path, fallbackUrls)
        val fetched = fetchFirstSuccessfulWithSource(urls)
        return FetchedTranscript(
            srtText = fetched.body,
            actualUrl = fetched.url,
            servedLang = fetched.servedLang,
            isFallback = fetched.transcriptFallbackHeader == true,
        )
    }

    fun fetchLectureText(mp3Path: String): String {
        val txtPath = mp3Path.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".txt")
        val downloadTxt = pathUrl("download_txt", txtPath).toString()
        val portalTxt = audioUrl(txtPath).toString()
        val playback = lastPlayback?.takeIf { it.mp3Path == mp3Path }
            ?: runCatching { resolvePlayback(mp3Path) }.getOrNull()
        val urls = if (playback != null) {
            PlaybackFallback.txtChain(playback, downloadTxt, portalTxt)
        } else {
            listOf(downloadTxt, portalTxt)
        }
        return fetchFirstSuccessful(urls)
    }

    fun downloadTxtWebUrl(mp3Path: String): String {
        val txtPath = mp3Path.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".txt")
        return pathUrl("download_txt", txtPath).toString()
    }

    fun search(phrase: String): SearchResults {
        val url = baseUrl.newBuilder().addPathSegment("search").addPathSegment("v2").build()
        val body = FormBody.Builder().add("phrase", phrase).build()
        return SearchParser.parse(execute(Request.Builder().url(url).post(body).build()))
    }

    fun suggest(query: String, limit: Int = 20): SearchResults {
        val url = baseUrl.newBuilder()
            .addPathSegment("suggest")
            .addPathSegment("v2")
            .addQueryParameter("q", query)
            .addQueryParameter("limit", limit.toString())
            .build()
        return SearchParser.parse(execute(Request.Builder().url(url).get().build()))
    }

    fun audioUrl(relativePath: String): HttpUrl = pathUrl("audio", relativePath)

    fun streamUrl(mp3Path: String, startSeconds: Double, enhance: String?): HttpUrl {
        val builder = pathUrl("stream", mp3Path).newBuilder()
        builder.setQueryParameter("t", "%.3f".format(startSeconds.coerceAtLeast(0.0)))
        if (!enhance.isNullOrBlank()) builder.setQueryParameter("enhance", enhance)
        return builder.build()
    }

    fun enhanceStatus(): EnhanceStatus =
        EnhanceParser.parseStatus(execute(request("enhance", "status")))

    fun enhanceLatency(mode: String = "e3", recalibrate: Boolean = false): Double {
        val url = baseUrl.newBuilder()
            .addPathSegment("enhance")
            .addPathSegment("latency")
            .addQueryParameter("mode", mode)
            .apply { if (recalibrate) addQueryParameter("recalibrate", "1") }
            .build()
        return EnhanceParser.parseLatencySec(execute(Request.Builder().url(url).get().build()))
    }

    fun fetchKjv(
        book: String,
        chapter: Int,
        translation: String,
        verse: Int? = null,
        end: Int? = null,
    ): PassageDto {
        val url = baseUrl.newBuilder()
            .addPathSegment("kjv")
            .addQueryParameter("book", book)
            .addQueryParameter("chapter", chapter.toString())
            .addQueryParameter("translation", translation)
            .apply {
                if (verse != null) addQueryParameter("verse", verse.toString())
                if (end != null) addQueryParameter("end", end.toString())
            }
            .build()
        return PassageParser.parsePassage(execute(Request.Builder().url(url).get().build()))
    }

    fun parseKjv(text: String, translation: String, book: String? = null, chapter: Int? = null): ParsePassageDto {
        val payload = buildString {
            append("""{"text":${jsonString(text)},"translation":${jsonString(translation)}""")
            if (!book.isNullOrBlank()) append(""","book":${jsonString(book)}""")
            if (chapter != null) append(""","chapter":$chapter""")
            append("}")
        }
        return PassageParser.parseParseResponse(postJson(pathUrl("kjv", "parse"), payload))
    }

    fun sermonMeta(mp3Path: String): SermonMetaDto {
        val url = baseUrl.newBuilder()
            .addPathSegment("sermon_meta")
            .addQueryParameter("path", mp3Path)
            .build()
        return PassageParser.parseSermonMeta(execute(Request.Builder().url(url).get().build()))
    }

    fun wcfCatalog(): WcfCatalogDto =
        CatalogParser.json.decodeFromString(WcfCatalogDto.serializer(), execute(request("wcf", "catalog")))

    fun fetchWcf(chapter: Int, section: Int, end: Int? = null): PassageDto {
        val url = baseUrl.newBuilder()
            .addPathSegment("wcf")
            .addQueryParameter("chapter", chapter.toString())
            .addQueryParameter("section", section.toString())
            .apply { if (end != null) addQueryParameter("end", end.toString()) }
            .build()
        return PassageParser.parsePassage(execute(Request.Builder().url(url).get().build()))
    }

    fun parseWcf(text: String): ParsePassageDto =
        PassageParser.parseParseResponse(postJson(pathUrl("wcf", "parse"), """{"text":${jsonString(text)}}"""))

    fun institutesVersions(): InstitutesVersionsDto =
        CatalogParser.json.decodeFromString(
            InstitutesVersionsDto.serializer(),
            execute(request("institutes", "versions")),
        )

    fun institutesCatalog(version: String): InstitutesCatalogDto {
        val url = baseUrl.newBuilder()
            .addPathSegment("institutes")
            .addPathSegment("catalog")
            .addQueryParameter("version", version)
            .build()
        return CatalogParser.json.decodeFromString(
            InstitutesCatalogDto.serializer(),
            execute(Request.Builder().url(url).get().build()),
        )
    }

    fun fetchInstitutes(book: Int, chapter: Int, version: String, end: Int? = null, section: Int? = null): PassageDto {
        val url = baseUrl.newBuilder()
            .addPathSegment("institutes")
            .addQueryParameter("book", book.toString())
            .addQueryParameter("chapter", chapter.toString())
            .addQueryParameter("version", version)
            .apply {
                if (end != null) addQueryParameter("end", end.toString())
                if (section != null) addQueryParameter("section", section.toString())
            }
            .build()
        return PassageParser.parsePassage(execute(Request.Builder().url(url).get().build()))
    }

    fun parseInstitutes(text: String, version: String): ParsePassageDto {
        val payload = """{"text":${jsonString(text)},"version":${jsonString(version)}}"""
        return PassageParser.parseParseResponse(postJson(pathUrl("institutes", "parse"), payload))
    }

    fun ttsStatus(): TtsStatusDto =
        CatalogParser.json.decodeFromString(TtsStatusDto.serializer(), execute(request("tts", "status")))

    fun fetchBrand(url: String = BrandMedia.JSON_URL): BrandDto {
        val request = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-cache")
            .get()
            .build()
        return CatalogParser.json.decodeFromString(BrandDto.serializer(), execute(request))
    }

    fun ping(): Boolean = try {
        val pingClient = client.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.SECONDS)
            .callTimeout(4, TimeUnit.SECONDS)
            .build()
        pingClient.newCall(request("ping")).execute().use { it.isSuccessful }
    } catch (_: Throwable) {
        false
    }

    private fun pathUrl(first: String, rest: String): HttpUrl {
        val builder = baseUrl.newBuilder().addPathSegment(first)
        rest.split('/').filter { it.isNotEmpty() }.forEach { builder.addPathSegment(it) }
        return builder.build()
    }

    private fun request(vararg segments: String): Request {
        val builder = baseUrl.newBuilder()
        segments.forEach { builder.addPathSegment(it) }
        return Request.Builder().url(builder.build()).get().build()
    }

    private fun postJson(url: HttpUrl, json: String): String {
        val body = json.toRequestBody(JSON)
        return execute(Request.Builder().url(url).post(body).build())
    }

    internal fun fetchFirstSuccessful(urls: List<String>, requireNonBlank: Boolean = true): String =
        fetchFirstSuccessfulWithSource(urls, requireNonBlank).body

    internal fun fetchFirstSuccessfulWithSource(
        urls: List<String>,
        requireNonBlank: Boolean = true,
    ): FetchedContent {
        var lastError: Throwable? = null
        for (raw in PlaybackFallback.distinctNormalized(urls)) {
            val httpUrl = MediaUrlNormalizer.toHttpUrl(raw) ?: continue
            try {
                client.newCall(Request.Builder().url(httpUrl).get().build()).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw HttpException(response.code, body.take(400))
                    }
                    if (!requireNonBlank || body.isNotBlank()) {
                        val fallbackHeader = response.header("X-Transcript-Fallback")
                        return FetchedContent(
                            body = body,
                            url = httpUrl.toString(),
                            servedLang = response.header("X-Transcript-Lang"),
                            mediaKey = response.header("X-Media-Key"),
                            transcriptFallbackHeader = when {
                                SpanishMedia.isTranscriptFallback(fallbackHeader) -> true
                                fallbackHeader?.trim() == "0" -> false
                                else -> null
                            },
                        )
                    }
                }
            } catch (t: Throwable) {
                t.rethrowIfCancellation()
                lastError = t
            }
        }
        throw lastError ?: IOException("No source returned content")
    }

    /**
     * Walks [urls] in order, streaming the first successful body onto [dest].
     * Writes through a sibling `.part` file and deletes leftovers on every failure
     * so a half-downloaded MP3 is never treated as cached.
     */
    fun downloadFirstSuccessful(
        urls: List<String>,
        dest: File,
        onProgress: ((downloaded: Long, total: Long?) -> Unit)? = null,
    ): MediaDownloadResult {
        var lastError: Throwable? = null
        val part = File(dest.parentFile, dest.name + ".part")
        for (raw in PlaybackFallback.distinctNormalized(urls)) {
            if (PlaybackFallback.isHls(raw)) continue
            val httpUrl = MediaUrlNormalizer.toHttpUrl(raw) ?: continue
            part.delete()
            dest.delete()
            try {
                client.newCall(Request.Builder().url(httpUrl).get().build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw HttpException(response.code, response.body?.string().orEmpty().take(400))
                    }
                    val body = response.body ?: throw IOException("empty body")
                    val total = body.contentLength().takeIf { it > 0 }
                    dest.parentFile?.mkdirs()
                    var downloaded = 0L
                    body.byteStream().use { input ->
                        part.outputStream().use { output ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                output.write(buf, 0, n)
                                downloaded += n
                                onProgress?.invoke(downloaded, total)
                            }
                        }
                    }
                    if (downloaded <= 0L) throw IOException("empty download")
                    if (!part.renameTo(dest)) {
                        part.copyTo(dest, overwrite = true)
                        part.delete()
                    }
                    return MediaDownloadResult(
                        url = httpUrl.toString(),
                        bytes = downloaded,
                        version = PlaybackFallback.audioVersionOf(httpUrl.toString()),
                    )
                }
            } catch (t: Throwable) {
                t.rethrowIfCancellation()
                lastError = t
                part.delete()
                dest.delete()
            }
        }
        part.delete()
        dest.delete()
        throw lastError ?: IOException("No source returned content")
    }

    private fun transcriptUrlsFor(mp3Path: String, fallbackUrls: List<String>): List<String> {
        val srtPath = srtPathFor(mp3Path)
        return fallbackUrls.filter { it.isNotBlank() }.ifEmpty {
            lastPlayback?.takeIf { it.mp3Path == mp3Path }?.let {
                PlaybackFallback.transcriptChain(it, audioUrl(srtPath).toString())
            }.orEmpty()
        }.ifEmpty {
            listOf(audioUrl(srtPath).toString())
        }
    }

    private fun srtPathFor(mp3Path: String): String =
        mp3Path.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".srt")

    private fun execute(request: Request): String {
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw HttpException(response.code, body.take(400))
            }
            return body
        }
    }

    private fun jsonString(value: String): String =
        CatalogParser.json.encodeToString(String.serializer(), value)

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(tracker: ConnectivityTracker? = null): OkHttpClient {
            val builder = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val req = chain.request().newBuilder()
                        .header("User-Agent", "BahnsenAndroid/${BuildConfig.VERSION_NAME}")
                        .header("Accept", "application/json, text/plain, */*")
                        .build()
                    chain.proceed(req)
                }
            if (tracker != null) {
                builder.addInterceptor(tracker.interceptor)
            }
            return builder.build()
        }
    }
}

class HttpException(val code: Int, message: String) : IOException("HTTP $code: $message")

data class MediaDownloadResult(
    val url: String,
    val bytes: Long,
    val version: String,
)

data class FetchedContent(
    val body: String,
    val url: String,
    val servedLang: String? = null,
    val mediaKey: String? = null,
    val transcriptFallbackHeader: Boolean? = null,
)

data class FetchedTranscript(
    val srtText: String,
    val actualUrl: String,
    val servedLang: String? = null,
    val isFallback: Boolean = false,
)
