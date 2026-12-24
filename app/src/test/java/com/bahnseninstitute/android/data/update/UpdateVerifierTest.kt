package com.bahnseninstitute.android.data.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class UpdateVerifierTest {
    private val sample = LatestRelease(
        versionCode = 2,
        versionName = "1.1.0",
        apkUrl = "https://github.com/manjito26/bahnsen-android/releases/download/v1.1.0/bahnsen-android-direct-v1.1.0.apk",
        sha256 = "a".repeat(64),
        sizeBytes = 12,
        minSdk = 26,
        releaseNotes = "Fixes HLS resume",
    )

    @Test
    fun parseLatestJson() {
        val json = """
            {"versionCode":3,"versionName":"1.2.0","apkUrl":"https://example.com/app.apk",
             "sha256":"${"b".repeat(64)}","sizeBytes":99,"minSdk":26,"releaseNotes":"notes"}
        """.trimIndent()
        val parsed = UpdateVerifier.parseLatestJson(json)
        assertThat(parsed.versionCode).isEqualTo(3)
        assertThat(parsed.apkUrl).endsWith("app.apk")
        assertThat(parsed.releaseNotes).isEqualTo("notes")
    }

    @Test
    fun versionComparison() {
        assertThat(UpdateVerifier.isNewer(2, 1)).isTrue()
        assertThat(UpdateVerifier.isNewer(1, 1)).isFalse()
        assertThat(UpdateVerifier.isNewer(1, 2)).isFalse()
    }

    @Test
    fun decideAvailableSkippedAndIncompatible() {
        assertThat(UpdateVerifier.decide(sample, 1, 34, skippedVersionCode = null))
            .isInstanceOf(UpdateDecision.Available::class.java)
        assertThat(UpdateVerifier.decide(sample, 2, 34, null)).isEqualTo(UpdateDecision.UpToDate)
        assertThat(UpdateVerifier.decide(sample, 1, 34, skippedVersionCode = 2)).isEqualTo(UpdateDecision.Skipped)
        val oldDevice = UpdateVerifier.decide(sample.copy(minSdk = 35), 1, 34, null)
        assertThat(oldDevice).isInstanceOf(UpdateDecision.Incompatible::class.java)
    }

    @Test
    fun sha256MatchesAndRejectsMismatch() {
        val dir = createTempDirectory("apk").toFile()
        val file = File(dir, "app.apk")
        val bytes = "bahnsen-update".toByteArray()
        file.writeBytes(bytes)
        val digest = UpdateVerifier.sha256Hex(bytes)
        assertThat(digest).hasLength(64)
        assertThat(UpdateVerifier.matchesSha256(file, digest)).isTrue()
        assertThat(UpdateVerifier.matchesSha256(file, "sha256:$digest")).isTrue()
        assertThat(UpdateVerifier.matchesSha256(file, "0".repeat(64))).isFalse()
        assertThat(UpdateVerifier.matchesSha256(file, "not-a-hash")).isFalse()
        file.delete()
        dir.delete()
    }
}
