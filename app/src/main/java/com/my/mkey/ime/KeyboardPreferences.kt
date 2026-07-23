package com.my.mkey.ime

import android.content.Context
import android.graphics.Color
import androidx.core.content.edit
import com.my.mkey.keyboard.KeyboardLanguage

class KeyboardPreferences(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    var hapticEnabled: Boolean
        get() = preferences.getBoolean(KEY_HAPTIC, true)
        set(value) = preferences.edit { putBoolean(KEY_HAPTIC, value) }

    var soundEnabled: Boolean
        get() = preferences.getBoolean(KEY_SOUND, false)
        set(value) = preferences.edit { putBoolean(KEY_SOUND, value) }

    var sensitivity: Int
        get() = preferences.getInt(KEY_SENSITIVITY, 1).coerceIn(0, 2)
        set(value) = preferences.edit { putInt(KEY_SENSITIVITY, value.coerceIn(0, 2)) }

    var language: KeyboardLanguage
        get() = runCatching {
            KeyboardLanguage.valueOf(preferences.getString(KEY_LANGUAGE, null) ?: KeyboardLanguage.RU.name)
        }.getOrDefault(KeyboardLanguage.RU)
        set(value) = preferences.edit { putString(KEY_LANGUAGE, value.name) }

    val keyColor: Int get() = getColor(KEY_KEY_COLOR)
    val primaryColor: Int get() = getColor(KEY_PRIMARY_COLOR)
    val secondaryColor: Int get() = getColor(KEY_SECONDARY_COLOR)
    val traceColor: Int get() = getColor(KEY_TRACE_COLOR)
    val utilityColor: Int get() = DEFAULT_UTILITY_COLOR
    val backgroundColor: Int get() = DEFAULT_BACKGROUND_COLOR

    val gestureThresholdFraction: Float
        get() = when (sensitivity) {
            0 -> 0.24f
            2 -> 0.13f
            else -> 0.18f
        }

    fun getColor(key: String): Int = preferences.getInt(key, defaultColor(key))

    fun cycleColor(key: String, palette: IntArray): Int {
        val current = getColor(key)
        val currentIndex = palette.indexOf(current).takeIf { it >= 0 } ?: 0
        val next = palette[(currentIndex + 1) % palette.size]
        preferences.edit { putInt(key, next) }
        return next
    }

    fun resetAppearance() {
        preferences.edit {
            remove(KEY_KEY_COLOR)
            remove(KEY_PRIMARY_COLOR)
            remove(KEY_SECONDARY_COLOR)
            remove(KEY_TRACE_COLOR)
            remove(KEY_HAPTIC)
            remove(KEY_SOUND)
            remove(KEY_SENSITIVITY)
        }
    }

    private fun defaultColor(key: String): Int = when (key) {
        KEY_KEY_COLOR -> DEFAULT_KEY_COLOR
        KEY_PRIMARY_COLOR -> DEFAULT_PRIMARY_COLOR
        KEY_SECONDARY_COLOR -> DEFAULT_SECONDARY_COLOR
        KEY_TRACE_COLOR -> DEFAULT_TRACE_COLOR
        else -> Color.BLACK
    }

    companion object {
        private const val PREFERENCES_NAME = "mkeyboard_preferences"

        const val KEY_KEY_COLOR = "key_color"
        const val KEY_PRIMARY_COLOR = "primary_color"
        const val KEY_SECONDARY_COLOR = "secondary_color"
        const val KEY_TRACE_COLOR = "trace_color"
        private const val KEY_HAPTIC = "haptic_enabled"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_SENSITIVITY = "gesture_sensitivity"
        private const val KEY_LANGUAGE = "keyboard_language"

        val DEFAULT_KEY_COLOR: Int = Color.rgb(55, 65, 81)
        val DEFAULT_PRIMARY_COLOR: Int = Color.rgb(194, 162, 26)
        val DEFAULT_SECONDARY_COLOR: Int = Color.rgb(238, 239, 230)
        val DEFAULT_TRACE_COLOR: Int = Color.rgb(111, 158, 173)
        val DEFAULT_UTILITY_COLOR: Int = Color.rgb(165, 171, 181)
        val DEFAULT_BACKGROUND_COLOR: Int = Color.rgb(244, 244, 242)

        val KEY_COLOR_PRESETS = intArrayOf(
            DEFAULT_KEY_COLOR,
            Color.rgb(47, 53, 63),
            Color.rgb(67, 77, 91),
        )
        val PRIMARY_COLOR_PRESETS = intArrayOf(
            DEFAULT_PRIMARY_COLOR,
            Color.rgb(211, 177, 39),
            Color.rgb(176, 143, 20),
        )
        val SECONDARY_COLOR_PRESETS = intArrayOf(
            DEFAULT_SECONDARY_COLOR,
            Color.rgb(205, 211, 215),
            Color.rgb(255, 255, 255),
        )
        val TRACE_COLOR_PRESETS = intArrayOf(
            DEFAULT_TRACE_COLOR,
            Color.rgb(93, 139, 157),
            Color.rgb(101, 154, 165),
        )

        fun contrastingTextColor(background: Int): Int {
            val luminance = 0.299 * Color.red(background) +
                0.587 * Color.green(background) +
                0.114 * Color.blue(background)
            return if (luminance > 150) Color.rgb(32, 36, 42) else Color.WHITE
        }
    }
}
