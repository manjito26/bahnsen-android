package com.bahnseninstitute.android.data.update

import com.bahnseninstitute.android.util.rethrowIfCancellation

/** Maps a failure to a visible update error. Cancellation is never a user-facing message. */
fun Throwable.toUpdateUiError(fallback: String): UpdateUiState.Error {
    rethrowIfCancellation()
    return UpdateUiState.Error(message?.takeIf { it.isNotBlank() } ?: fallback)
}
