package com.bahnseninstitute.android.data.update

import com.bahnseninstitute.android.ui.settings.settingsUpdateStatus
import com.bahnseninstitute.android.ui.update.downloadLabel
import com.bahnseninstitute.android.ui.update.progressPercent
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

class UpdateUiHelpersTest {
    private val release = LatestRelease(
        versionCode = 7,
        versionName = "0.4.3",
        apkUrl = "https://example.com/app.apk",
        sha256 = "a".repeat(64),
        sizeBytes = 100,
    )

    @Test
    fun downloadPercentAndLabel() {
        assertThat(progressPercent(42, 100)).isEqualTo(42)
        assertThat(progressPercent(0, 0)).isNull()
        assertThat(downloadLabel(42, 100)).isEqualTo("Downloading 42%")
        assertThat(downloadLabel(10, 0)).isEqualTo("Downloading…")
    }

    @Test
    fun settingsStatusCoversInstallFlow() {
        assertThat(settingsUpdateStatus(UpdateUiState.Available(release)))
            .isEqualTo("Version 0.4.3 is available")
        assertThat(settingsUpdateStatus(UpdateUiState.Downloading(release, 50, 100)))
            .isEqualTo("Downloading 50%")
        assertThat(settingsUpdateStatus(UpdateUiState.Verifying(release)))
            .isEqualTo("Verifying SHA-256…")
        assertThat(settingsUpdateStatus(UpdateUiState.ReadyToInstall(release, File("app.apk"))))
            .isEqualTo("Ready to install 0.4.3")
        assertThat(settingsUpdateStatus(UpdateUiState.NeedsInstallPermission(release, File("app.apk"))))
            .contains("unknown apps")
    }
}
