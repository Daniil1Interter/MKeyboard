package com.my.mkey.keyboard

enum class Direction {
    NORTH,
    NORTH_EAST,
    EAST,
    SOUTH_EAST,
    SOUTH,
    SOUTH_WEST,
    WEST,
    NORTH_WEST,
}

enum class KeyboardLanguage {
    EN,
    RU,
}

enum class KeyboardLayer {
    LETTERS,
    NUMBERS,
}

enum class CaseMode {
    LOWER,
    SHIFT_ONCE,
    CAPS_LOCK,
}

enum class KeyActionType {
    TEXT,
    SHIFT_UP,
    LOWERCASE,
}

data class KeyAction(
    val type: KeyActionType,
    val value: String = "",
) {
    val isLetter: Boolean
        get() = type == KeyActionType.TEXT && value.codePoints().allMatch { Character.isLetter(it) }

    companion object {
        fun text(value: String) = KeyAction(KeyActionType.TEXT, value)
        val ShiftUp = KeyAction(KeyActionType.SHIFT_UP)
        val Lowercase = KeyAction(KeyActionType.LOWERCASE)
    }
}

data class KeySpec(
    val id: String,
    val center: KeyAction,
    val directions: Map<Direction, KeyAction> = emptyMap(),
)

data class LayoutSpec(
    val id: String,
    val keys: List<KeySpec>,
) {
    init {
        require(keys.size >= 9) { "A 3×3 layout requires at least nine keys" }
        require(keys.map(KeySpec::id).distinct().size == keys.size) { "Key ids must be unique" }
    }
}
