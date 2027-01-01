package com.bahnseninstitute.android.data.brand

import com.bahnseninstitute.android.data.remote.BahnsenApi
import com.google.common.truth.Truth.assertThat
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Base64
import java.util.concurrent.TimeUnit

class BrandRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var api: BahnsenApi
    private lateinit var cacheDir: File

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = BahnsenApi(
            client = OkHttpClient.Builder()
                .connectTimeout(2, TimeUnit.SECONDS)
                .readTimeout(2, TimeUnit.SECONDS)
                .build(),
            baseUrl = server.url("/collection/"),
        )
        cacheDir = File.createTempFile("brand-cache", "").apply {
            delete()
            mkdirs()
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
        cacheDir.deleteRecursively()
    }

    @Test
    fun refreshDownloadsLogoOncePerVersion() {
        val jsonUrl = server.url("/preview/brand/brand.json").toString()
        val pngUrl = server.url("/preview/brand/logo-512.png").toString()
        server.enqueue(jsonResponse("v1", pngUrl))
        server.enqueue(pngResponse())
        val repo = BrandRepository(api, cacheDir, jsonUrl)
        repo.refresh()
        val first = repo.brand.value
        assertThat(first.version).isEqualTo("v1")
        assertThat(first.logoHeightDp).isEqualTo(46)
        assertThat(first.logoGapDp).isEqualTo(11)
        assertThat(first.logoFile!!.exists()).isTrue()
        assertThat(first.logoFile!!.length()).isGreaterThan(0)

        server.enqueue(jsonResponse("v1", pngUrl))
        repo.refresh()
        assertThat(server.requestCount).isEqualTo(3)
        assertThat(server.takeRequest().path).contains("brand.json")
        assertThat(server.takeRequest().path).contains("logo-512.png")
        assertThat(server.takeRequest().path).contains("brand.json")
        assertThat(repo.brand.value.version).isEqualTo("v1")
    }

    @Test
    fun refreshRedownloadsWhenVersionChanges() {
        val jsonUrl = server.url("/preview/brand/brand.json").toString()
        val pngUrl = server.url("/preview/brand/logo-512.png").toString()
        server.enqueue(jsonResponse("aaa", pngUrl))
        server.enqueue(pngResponse())
        server.enqueue(jsonResponse("bbb", pngUrl))
        server.enqueue(pngResponse())
        val repo = BrandRepository(api, cacheDir, jsonUrl)
        repo.refresh()
        repo.refresh()
        assertThat(repo.brand.value.version).isEqualTo("bbb")
        assertThat(File(cacheDir, "logo-aaa.png").exists()).isFalse()
        assertThat(File(cacheDir, "logo-bbb.png").exists()).isTrue()
    }

    @Test
    fun failedLogoDownloadKeepsCachedFile() {
        val jsonUrl = server.url("/preview/brand/brand.json").toString()
        val pngUrl = server.url("/preview/brand/logo-512.png").toString()
        server.enqueue(jsonResponse("old", pngUrl))
        server.enqueue(pngResponse())
        val repo = BrandRepository(api, cacheDir, jsonUrl)
        repo.refresh()
        val cached = repo.brand.value.logoFile!!
        val bytes = cached.readBytes()

        server.enqueue(jsonResponse("new", pngUrl))
        server.enqueue(MockResponse().setResponseCode(500).setBody("nope"))
        repo.refresh()
        assertThat(repo.brand.value.version).isEqualTo("old")
        assertThat(repo.brand.value.logoFile!!.readBytes()).isEqualTo(bytes)
    }

    @Test
    fun fetchBrandSendsNoCacheHeader() {
        val jsonUrl = server.url("/preview/brand/brand.json").toString()
        server.enqueue(jsonResponse("v1", "https://example/logo.png"))
        api.fetchBrand(jsonUrl)
        val recorded = server.takeRequest()
        assertThat(recorded.getHeader("Cache-Control")).isEqualTo("no-cache")
    }

    private fun jsonResponse(version: String, pngUrl: String): MockResponse {
        val body = """
            {"logo_versioned":{"png_512":"$pngUrl"},"logo_height":46,"logo_gap":11,"version":"$version"}
        """.trimIndent()
        return MockResponse().setResponseCode(200).setBody(body)
    }

    private fun pngResponse(): MockResponse =
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "image/png")
            .setBody(Buffer().write(TINY_PNG))

    companion object {
        private val TINY_PNG: ByteArray = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==",
        )
    }
}
