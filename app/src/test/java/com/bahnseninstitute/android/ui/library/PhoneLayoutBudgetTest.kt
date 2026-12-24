package com.bahnseninstitute.android.ui.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PhoneLayoutBudgetTest {
    @Test
    fun headerControlsFit360dpSamsungWidth() {
        val list = 40
        val split = 44
        val sa = 34
        val settings = 34
        val gaps = 6 * 3
        val horizontalPadding = 24
        val controls = list + split + sa + settings + gaps + horizontalPadding
        val logo = 32
        val version = 28
        val brandGaps = 14
        assertThat(controls).isLessThan(220)
        assertThat(360 - controls).isGreaterThan(logo + version + brandGaps)
    }

    @Test
    fun continueCardCapLeavesRoomForIndex() {
        val header = 56
        val searchStacked = 16 + 28 + 10 + 44 + 8 + 44 + 8 + 44 + 16
        val continueHead = 40
        val continueMax = 220
        val stageMini = 0
        val nav = 48
        val used = header + searchStacked + continueHead + continueMax + stageMini + nav
        assertThat(used).isLessThan(800)
        assertThat(800 - used).isGreaterThan(160)
    }
}
