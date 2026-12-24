package com.bahnseninstitute.android.util

import kotlinx.coroutines.CancellationException

fun Throwable.rethrowIfCancellation() {
    if (this is CancellationException) throw this
}

inline fun <T> runCatchingNonCancellation(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

inline fun <T> Result<T>.onFailureExceptCancellation(action: (Throwable) -> Unit): Result<T> {
    exceptionOrNull()?.let {
        it.rethrowIfCancellation()
        action(it)
    }
    return this
}
