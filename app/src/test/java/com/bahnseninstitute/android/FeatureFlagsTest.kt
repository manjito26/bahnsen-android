package com.bahnseninstitute.android

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FeatureFlagsTest {
    @Test
    fun scriptureReaderDefaultsOff() {
        assertThat(FeatureFlags.SCRIPTURE_READER_ENABLED).isFalse()
    }
}
