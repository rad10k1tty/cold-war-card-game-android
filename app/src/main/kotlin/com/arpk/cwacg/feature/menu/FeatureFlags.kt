package com.arpk.cwacg.feature.menu

/**
 * Product switches. Turning a flag off only hides the entry points in the UI; the underlying code
 * (engine, persistence, screens) stays in place and is still covered by tests.
 */
object FeatureFlags {
    /**
     * Hotseat (two players on one device). Off: "New game" starts directly with the AI difficulty step,
     * the mode step, the hotseat privacy setting and the hotseat achievement are hidden.
     * Matches already saved in hotseat mode can still be continued.
     */
    const val HOTSEAT_ENABLED = false

    /** Sound / music. Off until licensed audio assets are added: the Settings "Sound" section is hidden. */
    const val AUDIO_ENABLED = false
}
