package com.bahnseninstitute.android.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.bahnseninstitute.android.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.data.update.AppUpdater
import com.bahnseninstitute.android.data.update.UpdateUiState
import com.bahnseninstitute.android.ui.library.LibraryTags
import com.bahnseninstitute.android.ui.library.PortalButton
import com.bahnseninstitute.android.ui.theme.DmSansFamily
import com.bahnseninstitute.android.ui.theme.Portal

@Composable
fun UpdateBanner(updater: AppUpdater) {
    if (!updater.supported) return
    val state by updater.state.collectAsStateWithLifecycle(UpdateUiState.Idle)
    when (val s = state) {
        is UpdateUiState.Available -> SlimUpdateBar(
            label = stringResource(R.string.update_banner_available, s.release.versionName),
            primary = stringResource(R.string.update_now),
            primaryTag = LibraryTags.UPDATE_NOW,
            onPrimary = { updater.downloadAsync() },
            dismiss = stringResource(R.string.no_thanks),
            onDismiss = { updater.later() },
        )
        is UpdateUiState.Downloading -> SlimProgressBar(
            label = localizedBannerDownloadLabel(s.downloaded, s.total),
            progress = progressFraction(s.downloaded, s.total),
        )
        is UpdateUiState.Verifying -> SlimProgressBar(
            label = stringResource(R.string.update_verifying),
            progress = null,
        )
        is UpdateUiState.ReadyToInstall -> SlimUpdateBar(
            label = stringResource(R.string.update_banner_ready, s.release.versionName),
            primary = stringResource(R.string.install),
            primaryTag = LibraryTags.UPDATE_NOW,
            onPrimary = { updater.install() },
            dismiss = stringResource(R.string.no_thanks),
            onDismiss = { updater.later() },
        )
        is UpdateUiState.NeedsInstallPermission -> SlimUpdateBar(
            label = stringResource(R.string.allow_unknown_apps),
            primary = stringResource(R.string.allow),
            primaryTag = LibraryTags.UPDATE_NOW,
            onPrimary = { updater.install() },
            dismiss = stringResource(R.string.no_thanks),
            onDismiss = { updater.later() },
        )
        is UpdateUiState.Error -> SlimUpdateBar(
            label = s.message,
            primary = null,
            primaryTag = LibraryTags.UPDATE_NOW,
            onPrimary = {},
            dismiss = stringResource(R.string.dismiss),
            onDismiss = { updater.dismissMessage() },
        )
        else -> Unit
    }
}

@Composable
private fun SlimUpdateBar(
    label: String,
    primary: String?,
    primaryTag: String,
    onPrimary: () -> Unit,
    dismiss: String,
    onDismiss: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .testTag(LibraryTags.UPDATE_BANNER)
            .background(Color.White)
            .border(1.dp, Portal.Line)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .height(32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = Portal.Ink,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (primary != null) {
            PortalButton(
                primary,
                onPrimary,
                background = Portal.Crimson,
                height = 28.dp,
                radius = 999.dp,
                fontSize = 11.sp,
                minWidth = 88.dp,
                testTag = primaryTag,
            )
        }
        Text(
            dismiss,
            color = Portal.Muted,
            fontFamily = DmSansFamily,
            fontSize = 12.sp,
            maxLines = 1,
            modifier = Modifier
                .testTag(LibraryTags.UPDATE_DISMISS)
                .clickable(role = Role.Button, onClickLabel = dismiss, onClick = onDismiss)
                .padding(horizontal = 4.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SlimProgressBar(label: String, progress: Float?) {
    Row(
        Modifier
            .fillMaxWidth()
            .testTag(LibraryTags.UPDATE_BANNER)
            .background(Color.White)
            .border(1.dp, Portal.Line)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .height(32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            label,
            color = Portal.Ink,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            maxLines = 1,
            modifier = Modifier.widthIn(max = 150.dp),
        )
        Box(Modifier.weight(1f).testTag(LibraryTags.UPDATE_PROGRESS)) {
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
                    color = Portal.Crimson,
                    trackColor = Portal.Line,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
                    color = Portal.Crimson,
                    trackColor = Portal.Line,
                )
            }
        }
    }
}

@Composable
private fun localizedBannerDownloadLabel(downloaded: Long, total: Long): String {
    val percent = progressPercent(downloaded, total)
    return if (percent != null) {
        stringResource(R.string.update_downloading_percent, percent)
    } else {
        stringResource(R.string.update_downloading)
    }
}

internal fun downloadLabel(downloaded: Long, total: Long): String {
    val percent = progressPercent(downloaded, total)
    return if (percent != null) "Downloading $percent%" else "Downloading…"
}

internal fun progressPercent(downloaded: Long, total: Long): Int? =
    if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 100) else null

internal fun progressFraction(downloaded: Long, total: Long): Float? =
    if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else null
