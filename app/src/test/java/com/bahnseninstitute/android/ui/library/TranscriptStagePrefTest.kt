package com.bahnseninstitute.android.ui.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TranscriptStagePrefTest {
    @Test
    fun libraryUiStateDefaultsToReadMode() {
        assertThat(LibraryUiState().readMode).isTrue()
        assertThat(TranscriptStagePref.DEFAULT).isEqualTo(TranscriptStagePref.READ)
    }

    @Test
    fun missingOrReadPrefIsReadMode() {
        assertThat(TranscriptStagePref.isReadMode(null)).isTrue()
        assertThat(TranscriptStagePref.isReadMode(TranscriptStagePref.READ)).isTrue()
        assertThat(TranscriptStagePref.isReadMode(TranscriptStagePref.DEFAULT)).isTrue()
    }

    @Test
    fun viewPrefIsCaptionStreamMode() {
        assertThat(TranscriptStagePref.isReadMode(TranscriptStagePref.VIEW)).isFalse()
    }

    @Test
    fun persistValueRoundTripsReadAndView() {
        assertThat(TranscriptStagePref.persistValue(true)).isEqualTo(TranscriptStagePref.READ)
        assertThat(TranscriptStagePref.persistValue(false)).isEqualTo(TranscriptStagePref.VIEW)
        assertThat(TranscriptStagePref.isReadMode(TranscriptStagePref.persistValue(true))).isTrue()
        assertThat(TranscriptStagePref.isReadMode(TranscriptStagePref.persistValue(false))).isFalse()
    }
}
