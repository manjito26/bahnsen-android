package com.bahnseninstitute.android.data.offline

import com.google.common.truth.Truth.assertThat
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Test
import java.net.UnknownHostException

class ConnectivityTrackerTest {
    @Test
    fun interceptorSuccessClearsOffline() {
        val tracker = ConnectivityTracker()
        tracker.onRequestFailure(UnknownHostException())
        tracker.onRequestFailure(UnknownHostException())
        assertThat(tracker.phase.value).isEqualTo(ConnectivityPhase.Offline)

        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("ok"))
            val client = OkHttpClient.Builder().addInterceptor(tracker.interceptor).build()
            client.newCall(Request.Builder().url(server.url("/")).build()).execute().close()
        }
        assertThat(tracker.phase.value).isEqualTo(ConnectivityPhase.Online)
    }

    @Test
    fun interceptorHttpErrorIsNotOfflineEvidence() {
        val tracker = ConnectivityTracker()
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(500))
            server.enqueue(MockResponse().setResponseCode(503))
            val client = OkHttpClient.Builder().addInterceptor(tracker.interceptor).build()
            val url = server.url("/")
            client.newCall(Request.Builder().url(url).build()).execute().close()
            client.newCall(Request.Builder().url(url).build()).execute().close()
        }
        assertThat(tracker.phase.value).isEqualTo(ConnectivityPhase.Online)
    }

    @Test
    fun interceptorUnknownHostCountsAsFailure() {
        val tracker = ConnectivityTracker()
        val client = OkHttpClient.Builder()
            .retryOnConnectionFailure(false)
            .dns(object : Dns {
                override fun lookup(hostname: String) = throw UnknownHostException("offline.test")
            })
            .addInterceptor(tracker.interceptor)
            .build()
        val request = Request.Builder().url("http://offline.test/").build()
        runCatching { client.newCall(request).execute() }
        assertThat(tracker.phase.value).isEqualTo(ConnectivityPhase.Suspected)
        runCatching { client.newCall(request).execute() }
        assertThat(tracker.phase.value).isEqualTo(ConnectivityPhase.Offline)
    }

    @Test
    fun interceptorCanceledCallIsIgnored() {
        val tracker = ConnectivityTracker()
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("ok"))
            val client = OkHttpClient.Builder().addInterceptor(tracker.interceptor).build()
            val call = client.newCall(Request.Builder().url(server.url("/")).build())
            call.cancel()
            runCatching { call.execute() }
        }
        assertThat(tracker.phase.value).isEqualTo(ConnectivityPhase.Online)
        assertThat(tracker.phase.value.isOfflineOrSuspected()).isFalse()
    }
}

private fun ConnectivityPhase.isOfflineOrSuspected(): Boolean =
    this == ConnectivityPhase.Offline || this == ConnectivityPhase.Suspected
