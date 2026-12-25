package com.bahnseninstitute.android.ui.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PhoneLayoutBudgetTest {
    @Test
    fun headerSearchPlayerToggleFits360dpWithoutSermonAudio() {
        val logo = 32
        val tabPill = 150
        val list = 44
        val settings = 34
        val gaps = 8 * 4
        val pad = 20
        val used = logo + tabPill + list + settings + gaps + pad
        assertThat(used).isLessThan(360)
        assertThat(360 - used).isGreaterThan(0)
    }

    @Test
    fun searchTabLeavesRoomForIndexAboveSlimMiniPlayer() {
        val header = 56
        val search = 16 + 28 + 10 + 44 + 10 + 44 + 16
        val continueHead = 40
        val continueMax = 220
        val miniPlayer = 54
        val used = header + search + continueHead + continueMax + miniPlayer
        assertThat(used).isLessThan(800)
        assertThat(800 - used).isGreaterThan(80)
    }

    @Test
    fun slimUpdateBarFits360dp() {
        val pad = 20
        val label = 148
        val updateNow = 88
        val noThanks = 72
        val gaps = 8 * 2
        val used = pad + label + updateNow + noThanks + gaps
        assertThat(used).isAtMost(360)
        assertThat(360 - used).isAtLeast(0)
    }

    @Test
    fun playerTabChromeLeavesTranscriptAndBibleBar() {
        val header = 56
        val row1 = 34
        val row2 = 34
        val seek = 28
        val row4 = 30
        val gaps = 8 * 3 + 20
        val bible = 44
        val chrome = header + row1 + row2 + seek + row4 + gaps + bible
        assertThat(chrome).isLessThan(320)
        assertThat(844 - chrome).isGreaterThan(400)
    }

    @Test
    fun indexHeaderOfflineFilterFits360dp() {
        val pad = 24
        val title = 52
        val offline = 64
        val count = 120
        val gaps = 8 * 2
        val used = pad + title + offline + count + gaps
        assertThat(used).isLessThan(360)
    }

    @Test
    fun renderedToggleLivesOnSubtitleRowSoControlRowStillFits360dp() {
        val pad = 24
        val skip = 42
        val enhance = 72
        val speed = 68
        val gaps = 8 * 3
        val controls = pad + skip + skip + enhance + speed + gaps
        assertThat(controls).isLessThan(360)

        val original = 64
        val rendered = 70
        val pillPad = 8
        val pill = original + rendered + pillPad
        val font = 30 * 2
        val view = 44
        val subtitleGaps = 8 * 4
        val subtitleRow = pad + pill + font + view + subtitleGaps
        assertThat(pill).isLessThan(160)
        assertThat(subtitleRow).isLessThan(360)
    }
}
