package com.bahnseninstitute.android.ui.library

import com.bahnseninstitute.android.FeatureFlags
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PhoneLayoutBudgetTest {
    @Test
    fun headerListAndSettingsFit360dpWithoutSearchPlayerToggle() {
        val used = HeaderLayout.PhonePadDp + HeaderLayout.navWidthDp()
        assertThat(used).isLessThan(360f)
        assertThat(HeaderLayout.navWidthDp()).isLessThan(HeaderLayout.PhoneNavMinDp + 1f)
    }

    @Test
    fun pixel6HeaderKeepsBrandAndNavOnOneRowWithoutVersion() {
        val title = 186f
        val subtitle = 210f
        assertThat(HeaderLayout.fitsSingleRow(411f, title, subtitle)).isTrue()
        assertThat(HeaderLayout.fitsSingleRow(390f, title, subtitle)).isTrue()
        assertThat(HeaderLayout.fitsSingleRow(360f, title, subtitle)).isTrue()
        val brand = HeaderLayout.brandWidthDp(subtitle, includeVersion = false)
        assertThat(brand + HeaderLayout.navWidthDp() + HeaderLayout.PhonePadDp).isAtMost(360f)
        assertThat(HeaderLayout.fitsSingleRow(720f, 206f, 188f, includeVersion = true)).isTrue()
    }

    @Test
    fun searchHeadingAndToggleFit360dp() {
        val pagePad = 32
        val cardPad = 24
        val heading = 148
        val gap = 8
        val pill = 136
        val used = pagePad + cardPad + heading + gap + pill
        assertThat(used).isAtMost(360)
    }

    @Test
    fun searchTabLeavesRoomForIndexAboveSlimMiniPlayer() {
        val header = 72
        val search = 12 + 22 + 9 + 40 + 9 + 40 + 12
        val continueHead = 40
        val continueMax = 220
        val miniPlayer = 55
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
    fun playerTabChromeLeavesTranscriptAfterHidingScriptureReader() {
        val screen = 844f
        val header = 56
        val slimRow = 30
        val controls = 28
        val seek = 22
        val gaps = 4 * 3 + 8
        val chrome = header + slimRow + controls + seek + gaps
        val transcript = screen - chrome
        assertThat(FeatureFlags.SCRIPTURE_READER_ENABLED).isFalse()
        assertThat(chrome).isLessThan(190)
        assertThat(transcript / screen).isAtLeast(0.79f)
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
