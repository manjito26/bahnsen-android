package com.bahnseninstitute.android

/**
 * Compile-time product flags. Keep unused surfaces in the tree so they can be
 * re-enabled without reconstructing the UI.
 */
object FeatureFlags {
    /**
     * Docked Bible / WCF / Institutes reader under the player transcript.
     * When false, skip scripture text fetches only — sermon_meta stays live.
     */
    const val SCRIPTURE_READER_ENABLED = false
}
