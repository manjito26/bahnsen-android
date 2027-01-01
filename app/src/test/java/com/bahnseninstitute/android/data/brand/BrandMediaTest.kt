package com.bahnseninstitute.android.data.brand

import com.bahnseninstitute.android.data.remote.BrandDto
import com.bahnseninstitute.android.data.remote.BrandLogoUrls
import com.bahnseninstitute.android.data.remote.CatalogParser
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BrandMediaTest {
    @Test
    fun prefersVersionedPng512OverSvg() {
        val raw = """
            {
              "site_name": "The Bahnsen Institute",
              "subtitle": "Greg L. Bahnsen Collection",
              "colors": {"header": "#141617", "gold": "#c8a24b"},
              "logo": {
                "svg": "/preview/brand/logo.svg",
                "png": "/preview/brand/logo.png",
                "png_512": "/preview/brand/logo-512.png"
              },
              "logo_versioned": {
                "svg": "/preview/brand/logo.svg?v=afd5ba007de6",
                "png": "/preview/brand/logo.png?v=afd5ba007de6",
                "png_512": "/preview/brand/logo-512.png?v=afd5ba007de6"
              },
              "logo_height": 46,
              "logo_gap": 11,
              "version": "afd5ba007de6"
            }
        """.trimIndent()
        val dto = CatalogParser.json.decodeFromString(BrandDto.serializer(), raw)
        assertThat(BrandMedia.preferredLogoUrl(dto)).isEqualTo(
            "https://www.bahnseninstitute.com/preview/brand/logo-512.png?v=afd5ba007de6",
        )
        assertThat(BrandMedia.heightDp(dto)).isEqualTo(46)
        assertThat(BrandMedia.gapDp(dto)).isEqualTo(11)
        assertThat(dto.version).isEqualTo("afd5ba007de6")
    }

    @Test
    fun fallsBackToUnversionedThenSvg() {
        val dto = BrandDto(
            logo = BrandLogoUrls(svg = "/preview/brand/logo.svg", png512 = "/preview/brand/logo-512.png"),
        )
        assertThat(BrandMedia.preferredLogoUrl(dto)).isEqualTo(
            "https://www.bahnseninstitute.com/preview/brand/logo-512.png",
        )
        val svgOnly = BrandDto(logoVersioned = BrandLogoUrls(svg = "https://cdn.example/logo.svg?v=1"))
        assertThat(BrandMedia.preferredLogoUrl(svgOnly)).isEqualTo("https://cdn.example/logo.svg?v=1")
    }

    @Test
    fun ignoresNonPositiveHeightAndGap() {
        val dto = BrandDto(logoHeight = 0, logoGap = -3)
        assertThat(BrandMedia.heightDp(dto)).isEqualTo(BrandMedia.DEFAULT_HEIGHT_DP)
        assertThat(BrandMedia.gapDp(dto)).isEqualTo(BrandMedia.DEFAULT_GAP_DP)
    }

    @Test
    fun capsHeightAtDefaultEvenIfRemoteIsLarger() {
        val dto = BrandDto(logoHeight = 80, logoGap = 11)
        assertThat(BrandMedia.heightDp(dto)).isEqualTo(BrandMedia.DEFAULT_HEIGHT_DP)
    }
}
