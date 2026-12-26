package com.bahnseninstitute.android.ui.settings

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LibraryHostLabelTest {
    @Test
    fun stripsSchemeAndTrailingSlash() {
        assertThat(libraryHostLabel("https://www.bahnseninstitute.com/collection/"))
            .isEqualTo("www.bahnseninstitute.com/collection")
        assertThat(libraryHostLabel("https://www.bahnseninstitute.com/collection"))
            .isEqualTo("www.bahnseninstitute.com/collection")
        assertThat(libraryHostLabel("http://example.com/library/"))
            .isEqualTo("example.com/library")
    }
}
