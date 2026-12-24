package com.bahnseninstitute.android.data.remote

import com.bahnseninstitute.android.BuildConfig
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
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
        val srtPath = mp3Path.removeSuffix(".mp3") + ".srt"
        val url = audioUrl(srtPath)
        return execute(Request.Builder().url(url).get().build())
    }

    fun search(phrase: String): SearchResults {
        val url = baseUrl.newBuilder().addPathSegment("search").addPathSegment("v2").build()
        val body = FormBody.Builder().add("phrase", phrase).build()
        val response = execute(Request.Builder().url(url).post(body).build())
        return SearchParser.parse(response)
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

    fun audioUrl(relativePath: String): HttpUrl {
        val builder = baseUrl.newBuilder().addPathSegment("audio")
        relativePath.split('/').filter { it.isNotEmpty() }.forEach { builder.addPathSegment(it) }
        return builder.build()
    }

    private fun request(vararg segments: String): Request {
        val builder = baseUrl.newBuilder()
        segments.forEach { builder.addPathSegment(it) }
        return Request.Builder().url(builder.build()).get().build()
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

    companion object {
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
