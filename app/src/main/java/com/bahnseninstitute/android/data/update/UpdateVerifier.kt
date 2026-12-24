package com.bahnseninstitute.android.data.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

@Serializable
data class LatestRelease(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long = 0,
    val minSdk: Int = 26,
    val releaseNotes: String = "",
)

sealed class UpdateDecision {
    data object UpToDate : UpdateDecision()
    data object Skipped : UpdateDecision()
    data class Available(val release: LatestRelease) : UpdateDecision()
    data class Incompatible(val release: LatestRelease, val reason: String) : UpdateDecision()
}

object UpdateVerifier {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun parseLatestJson(raw: String): LatestRelease =
        json.decodeFromString(LatestRelease.serializer(), raw)

    fun isNewer(remoteVersionCode: Int, localVersionCode: Int): Boolean =
        remoteVersionCode > localVersionCode

    fun decide(
        release: LatestRelease,
        localVersionCode: Int,
        deviceMinSdk: Int,
        skippedVersionCode: Int?,
    ): UpdateDecision {
        if (!isNewer(release.versionCode, localVersionCode)) return UpdateDecision.UpToDate
        if (deviceMinSdk < release.minSdk) {
            return UpdateDecision.Incompatible(
                release,
                "This update requires Android API ${release.minSdk}.",
            )
        }
        if (skippedVersionCode != null && skippedVersionCode == release.versionCode) {
            return UpdateDecision.Skipped
        }
        return UpdateDecision.Available(release)
    }

    fun sha256Hex(bytes: ByteArray): String = sha256Hex(bytes.inputStream())

    fun sha256Hex(file: File): String = file.inputStream().use { sha256Hex(it) }

    fun sha256Hex(stream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            if (read > 0) digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun matchesSha256(file: File, expectedHex: String): Boolean {
        val expected = expectedHex.trim().lowercase().removePrefix("sha256:")
        if (expected.length != 64 || expected.any { it !in "0123456789abcdef" }) return false
        return sha256Hex(file) == expected
    }
}
