package com.my.mkey.future

/**
 * Architectural placeholders only. These features deliberately have no visible controls in MVP.
 */
enum class FutureFeature {
    AUTOCORRECTION,
    DICTIONARY,
    EMOJI,
    VOICE_INPUT,
    CLIPBOARD_HISTORY,
}

object FutureFeatureRegistry {
    fun isAvailable(feature: FutureFeature): Boolean = false
}
