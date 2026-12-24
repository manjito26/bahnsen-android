package com.bahnseninstitute.android.data.remote

import com.bahnseninstitute.android.BuildConfig
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import kotlinx.serialization.builtins.serializer
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class BahnsenApi(
    private val client: OkHttpClient = defaultClient(),
    private val baseUrl: HttpUrl = BuildConfig.API_BASE_URL.toHttpUrl(),
) {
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

    fun resolvePlayback(mp3Path: String): PlaybackResolution {
        val url = baseUrl.newBuilder()
            .addPathSegment("playback")
            .addQueryParameter("file", mp3Path)
            .build()
        return try {
            val body = execute(Request.Builder().url(url).get().build())
            PlaybackParser.parse(body, mp3Path)
        } catch (notFound: HttpException) {
            if (notFound.code == 404) PlaybackParser.unavailable(mp3Path) else throw notFound
        }
    }

    fun fetchTranscript(mp3Path: String): String {
        val srtPath = mp3Path.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".srt")
        return execute(Request.Builder().url(audioUrl(srtPath)).get().build())
    }

    fun fetchLectureText(mp3Path: String): String {
        val txtPath = mp3Path.replace(Regex("\\.mp3$", RegexOption.IGNORE_CASE), ".txt")
        return try {
            execute(Request.Builder().url(pathUrl("download_txt", txtPath)).get().build())
        } catch (_: Throwable) {
            execute(Request.Builder().url(audioUrl(txtPath)).get().build())
        }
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

    fun listBooks(): BooksListDto =
        CatalogParser.json.decodeFromString(BooksListDto.serializer(), execute(request("books")))

    fun book(bookId: String): BookDetailDto =
        CatalogParser.json.decodeFromString(
            BookDetailDto.serializer(),
            execute(Request.Builder().url(pathUrl("books", bookId)).get().build()),
        )

    fun bookChapter(bookId: String, chapter: Int): BookChapterDto {
        val url = pathUrl("books", "$bookId/chapter/$chapter")
        return CatalogParser.json.decodeFromString(
            BookChapterDto.serializer(),
            execute(Request.Builder().url(url).get().build()),
        )
    }

    fun ttsStatus(): TtsStatusDto =
        CatalogParser.json.decodeFromString(TtsStatusDto.serializer(), execute(request("tts", "status")))

    fun ping(): Boolean = try {
        execute(request("ping"))
        true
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

        fun defaultClient(): OkHttpClient =
            OkHttpClient.Builder()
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
                .build()
    }
}

class HttpException(val code: Int, message: String) : IOException("HTTP $code: $message")
