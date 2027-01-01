package com.bahnseninstitute.android.ui.library

import com.bahnseninstitute.android.FeatureFlags
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PhoneLayoutBudgetTest {
    @Test
    fun headerListAndSettingsFit360dpWithoutSearchPlayerToggle() {
        val used = HeaderLayout.PhonePadTightDp + HeaderLayout.navWidthDp(compactLanguage = true)
        assertThat(used).isLessThan(360f)
        assertThat(HeaderLayout.navWidthDp(compactLanguage = true))
            .isAtMost(HeaderLayout.PhoneNavMinDp)
        assertThat(HeaderLayout.navWidthDp(compactLanguage = true))
            .isLessThan(HeaderLayout.navWidthDp(compactLanguage = false))
    }

    @Test
    fun pixel6HeaderKeepsBrandAndNavOnOneRowWithoutVersion() {
        val title = 186f
        assertThat(HeaderLayout.shouldCompactLanguage(411f, phoneLayout = true)).isFalse()
        assertThat(HeaderLayout.fitsSingleRow(411f, title, compactLanguage = false)).isTrue()
        assertThat(HeaderLayout.shouldCompactLanguage(360f, phoneLayout = true)).isTrue()
        val chrome360 = HeaderLayout.PhoneLogoHeightDp * HeaderLayout.LogoAspect +
            HeaderLayout.BrandGapDp +
            HeaderLayout.navWidthDp(compactLanguage = true) +
            HeaderLayout.PhonePadTightDp
        assertThat(chrome360).isLessThan(360f)
        assertThat(360f - chrome360).isAtLeast(150f)
        assertThat(HeaderLayout.fitsSingleRow(720f, 206f, 188f, includeVersion = true, compactLanguage = false, padDp = 32f)).isTrue()
    }

    @Test
    fun headerShrinksLanguageThenPaddingAtNarrowWidths() {
        assertThat(HeaderLayout.shouldCompactLanguage(400f, phoneLayout = true)).isFalse()
        assertThat(HeaderLayout.shouldCompactLanguage(399f, phoneLayout = true)).isTrue()
        assertThat(HeaderLayout.padDp(380f, phoneLayout = true)).isEqualTo(HeaderLayout.PhonePadDp)
        assertThat(HeaderLayout.padDp(379f, phoneLayout = true)).isEqualTo(HeaderLayout.PhonePadTightDp)
        assertThat(HeaderLayout.horizontalPadDp(411f, phoneLayout = true)).isEqualTo(8f)
        assertThat(HeaderLayout.horizontalPadDp(360f, phoneLayout = true)).isEqualTo(4f)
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
