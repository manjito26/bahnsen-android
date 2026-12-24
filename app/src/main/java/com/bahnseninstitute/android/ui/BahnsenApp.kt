package com.bahnseninstitute.android.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bahnseninstitute.android.AppContainer
import com.bahnseninstitute.android.ui.library.LibraryScreen
import com.bahnseninstitute.android.ui.theme.Portal

@Composable
fun BahnsenRoot(
    container: AppContainer,
    openNowPlaying: Boolean,
    onNowPlayingConsumed: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val userMessage by container.playerController.userMessage.collectAsStateWithLifecycle()
    LaunchedEffect(userMessage) {
        val msg = userMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        container.playerController.clearMessage()
    }
    Surface(Modifier.fillMaxSize(), color = Portal.Paper) {
        LibraryScreen(
            expandStage = openNowPlaying,
            onExpandConsumed = onNowPlayingConsumed,
        )
        SnackbarHost(snackbar)
    }
}
