package com.bahnseninstitute.android.data.update

import com.bahnseninstitute.android.util.onFailureExceptCancellation
import com.bahnseninstitute.android.util.runCatchingNonCancellation
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.fail
import org.junit.Test

class UpdateCancellationTest {
    @Test
    fun compositionCancellationIsRethrownNotUiError() {
        val thrown = CancellationException("The coroutine scope left the composition")
        try {
            thrown.toUpdateUiError("Unable to check for updates")
            fail("CancellationException must be rethrown, not mapped to an error banner")
        } catch (t: CancellationException) {
            assertThat(t.message).isEqualTo("The coroutine scope left the composition")
        }
    }

    @Test
    fun realFailuresBecomeVisibleUpdateErrors() {
        val error = IllegalStateException("HTTP 500")
        assertThat(error.toUpdateUiError("Unable to check for updates").message).isEqualTo("HTTP 500")
        assertThat(RuntimeException().toUpdateUiError("Download failed").message).isEqualTo("Download failed")
    }

    @Test
    fun cancelledCheckDoesNotEmitVisibleErrorState() = runBlocking {
        val state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
        val job = launch {
            try {
                state.value = UpdateUiState.Checking
                delay(10_000)
                state.value = UpdateUiState.UpToDate
            } catch (t: Throwable) {
                state.value = t.toUpdateUiError("Unable to check for updates")
            }
        }
        yield()
        job.cancelAndJoin()
        assertThat(state.value).isInstanceOf(UpdateUiState.Checking::class.java)
        assertThat(state.value).isNotInstanceOf(UpdateUiState.Error::class.java)
    }

    @Test
    fun viewModelFailureHandlerDoesNotSurfaceCancellation() = runBlocking {
        var visibleError: String? = null
        val job = launch {
            Result.failure<Unit>(CancellationException("The coroutine scope left the composition"))
                .onFailureExceptCancellation { visibleError = it.message }
        }
        job.join()
        assertThat(job.isCancelled).isTrue()
        assertThat(visibleError).isNull()
    }

    @Test
    fun runCatchingNonCancellationRethrowsAndKeepsRealErrors() {
        val cancelled = runCatching {
            runCatchingNonCancellation<Unit> {
                throw CancellationException("The coroutine scope left the composition")
            }
        }.exceptionOrNull()
        assertThat(cancelled).isInstanceOf(CancellationException::class.java)
        assertThat(cancelled?.message).isEqualTo("The coroutine scope left the composition")

        val failed = runCatchingNonCancellation<Unit> { throw IllegalStateException("network") }
        assertThat(failed.exceptionOrNull()?.message).isEqualTo("network")
    }

    @Test
    fun leavingSettingsScopeMustNotTurnCancellationIntoBanner() = runBlocking {
        val state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
        val work = async {
            try {
                state.value = UpdateUiState.Checking
                delay(10_000)
            } catch (t: Throwable) {
                state.value = t.toUpdateUiError("Unable to check for updates")
            }
        }
        yield()
        // Same cancellation Compose emits when rememberCoroutineScope() leaves composition.
        work.cancel(CancellationException("The coroutine scope left the composition"))
        try {
            work.await()
        } catch (_: CancellationException) {
        }
        val value = state.value
        assertThat(value).isNotInstanceOf(UpdateUiState.Error::class.java)
        if (value is UpdateUiState.Error) {
            fail("visible UI error: ${value.message}")
        }
    }
}
