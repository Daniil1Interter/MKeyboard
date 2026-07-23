package com.my.mkey.keyboard

import com.my.mkey.keyboard.Direction.EAST
import com.my.mkey.keyboard.Direction.NORTH
import com.my.mkey.keyboard.Direction.NORTH_EAST
import com.my.mkey.keyboard.Direction.NORTH_WEST
import com.my.mkey.keyboard.Direction.SOUTH
import com.my.mkey.keyboard.Direction.SOUTH_EAST
import com.my.mkey.keyboard.Direction.SOUTH_WEST
import com.my.mkey.keyboard.Direction.WEST

object KeyboardLayouts {
    private fun text(value: String) = KeyAction.text(value)

    val english = LayoutSpec(
        id = "en",
        keys = listOf(
            KeySpec("a", text("a"), mapOf(SOUTH_EAST to text("v"))),
            KeySpec("n", text("n"), mapOf(SOUTH to text("l"))),
            KeySpec("i", text("i"), mapOf(SOUTH_WEST to text("x"))),
            KeySpec("h", text("h"), mapOf(EAST to text("k"))),
            KeySpec(
                "o",
                text("o"),
                mapOf(
                    NORTH_WEST to text("q"),
                    NORTH to text("u"),
                    NORTH_EAST to text("p"),
                    WEST to text("c"),
                    EAST to text("b"),
                    SOUTH_WEST to text("g"),
                    SOUTH to text("d"),
                    SOUTH_EAST to text("j"),
                ),
            ),
            KeySpec(
                "r",
                text("r"),
                mapOf(NORTH to KeyAction.ShiftUp, WEST to text("m"), SOUTH to KeyAction.Lowercase),
            ),
            KeySpec("t", text("t"), mapOf(NORTH_EAST to text("y"))),
            KeySpec(
                "e",
                text("e"),
                mapOf(
                    NORTH to text("w"),
                    NORTH_EAST to text("'"),
                    EAST to text("z"),
                    SOUTH_WEST to text(","),
                    SOUTH to text("."),
                    SOUTH_EAST to text(":"),
                ),
            ),
            KeySpec("s", text("s"), mapOf(NORTH_WEST to text("f"))),
        ),
    )

    val russian = LayoutSpec(
        id = "ru",
        keys = listOf(
            KeySpec("с", text("с"), mapOf(SOUTH to text("ц"), SOUTH_EAST to text("п"))),
            KeySpec("и", text("и"), mapOf(NORTH to text("й"), SOUTH to text("к"))),
            KeySpec("т", text("т"), mapOf(SOUTH_WEST to text("ь"))),
            KeySpec("в", text("в"), mapOf(NORTH to text("б"), EAST to text("ы"), SOUTH to text("ъ"))),
            KeySpec(
                "о",
                text("о"),
                mapOf(
                    NORTH_WEST to text("ч"),
                    NORTH to text("м"),
                    NORTH_EAST to text("х"),
                    WEST to text("ж"),
                    EAST to text("г"),
                    SOUTH_WEST to text("щ"),
                    SOUTH to text("я"),
                    SOUTH_EAST to text("ш"),
                ),
            ),
            KeySpec(
                "а",
                text("а"),
                mapOf(NORTH to KeyAction.ShiftUp, WEST to text("л"), SOUTH to KeyAction.Lowercase),
            ),
            KeySpec("е", text("е"), mapOf(NORTH to text("ё"), NORTH_EAST to text("д"), EAST to text("э"))),
            KeySpec(
                "р",
                text("р"),
                mapOf(
                    NORTH to text("у"),
                    NORTH_EAST to text("'"),
                    WEST to text("ю"),
                    EAST to text("з"),
                    SOUTH_WEST to text(","),
                    SOUTH to text("."),
                    SOUTH_EAST to text(":"),
                ),
            ),
            KeySpec("н", text("н"), mapOf(NORTH_WEST to text("ф"))),
        ),
    )

    val numbers = LayoutSpec(
        id = "numbers",
        keys = listOf(
            KeySpec("1", text("1"), mapOf(WEST to text("$"), EAST to text("-"))),
            KeySpec(
                "2",
                text("2"),
                mapOf(
                    NORTH to text("^"),
                    WEST to text("+"),
                    EAST to text("!"),
                    SOUTH_WEST to text("/"),
                    SOUTH_EAST to text("\\"),
                ),
            ),
            KeySpec("3", text("3"), mapOf(WEST to text("?"), SOUTH to text("="), EAST to text("€"))),
            KeySpec(
                "4",
                text("4"),
                mapOf(
                    NORTH_WEST to text("{"),
                    WEST to text("("),
                    EAST to text("%"),
                    SOUTH_WEST to text("["),
                    SOUTH_EAST to text("_"),
                ),
            ),
            KeySpec("5", text("5")),
            KeySpec(
                "6",
                text("6"),
                mapOf(NORTH_EAST to text("}"), EAST to text(")"), SOUTH to text("@"), SOUTH_EAST to text("]")),
            ),
            KeySpec("7", text("7"), mapOf(NORTH_WEST to text("~"), WEST to text("<"), EAST to text("*"))),
            KeySpec(
                "8",
                text("8"),
                mapOf(
                    NORTH_WEST to text("\""),
                    NORTH_EAST to text("'"),
                    SOUTH_WEST to text(","),
                    SOUTH to text("."),
                    SOUTH_EAST to text(":"),
                ),
            ),
            KeySpec(
                "9",
                text("9"),
                mapOf(
                    NORTH_WEST to text("&"),
                    NORTH_EAST to text("°"),
                    WEST to text("#"),
                    EAST to text(">"),
                    SOUTH_WEST to text(";"),
                ),
            ),
            KeySpec("0", text("0")),
        ),
    )

    fun letters(language: KeyboardLanguage): LayoutSpec = when (language) {
        KeyboardLanguage.EN -> english
        KeyboardLanguage.RU -> russian
    }
}
