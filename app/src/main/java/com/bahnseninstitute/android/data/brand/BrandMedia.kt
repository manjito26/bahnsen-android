package com.bahnseninstitute.android.data.brand

import com.bahnseninstitute.android.data.remote.BrandDto

object BrandMedia {
    const val ORIGIN = "https://www.bahnseninstitute.com"
    const val JSON_URL = "$ORIGIN/preview/brand/brand.json"
    const val DEFAULT_HEIGHT_DP = 46
    const val DEFAULT_GAP_DP = 11
    /** Visible gold shield in logo-512 (303×410 inside the 512 square). */
    const val SHIELD_ASPECT = 303f / 410f

    fun preferredLogoUrl(dto: BrandDto): String? {
        val candidates = listOf(
            dto.logoVersioned.png512,
            dto.logoVersioned.png,
            dto.logoVersioned.png192,
            dto.logoVersioned.svg,
            dto.logo.png512,
            dto.logo.png,
            dto.logo.png192,
            dto.logo.svg,
        )
        return candidates.firstNotNullOfOrNull { absolute(it) }
    }

    fun absolute(path: String?): String? {
        val raw = path?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
        return ORIGIN + if (raw.startsWith("/")) raw else "/$raw"
    }

    fun heightDp(dto: BrandDto): Int =
        (dto.logoHeight.takeIf { it > 0 } ?: DEFAULT_HEIGHT_DP).coerceAtMost(DEFAULT_HEIGHT_DP)

    fun gapDp(dto: BrandDto): Int =
        dto.logoGap.takeIf { it > 0 } ?: DEFAULT_GAP_DP
}
