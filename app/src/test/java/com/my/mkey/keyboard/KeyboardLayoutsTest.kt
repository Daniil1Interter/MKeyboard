package com.my.mkey.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLayoutsTest {
    @Test
    fun englishLayoutContainsEveryLetterExactlyOnce() {
        val expected = ('a'..'z').map(Char::toString).toSet()
        val actual = letterActions(KeyboardLayouts.english)

        assertEquals(expected, actual.toSet())
        assertEquals(expected.size, actual.size)
    }

    @Test
    fun russianLayoutContainsEveryLetterExactlyOnce() {
        val expected = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя".map(Char::toString).toSet()
        val actual = letterActions(KeyboardLayouts.russian)

        assertEquals(expected, actual.toSet())
        assertEquals(expected.size, actual.size)
    }

    @Test
    fun centerKeyHasAllEightDirectionsInBothLanguages() {
        assertEquals(8, KeyboardLayouts.english.keys[4].directions.size)
        assertEquals(8, KeyboardLayouts.russian.keys[4].directions.size)
    }

    @Test
    fun numericLayoutContainsRequiredSymbols() {
        val expected = setOf(
            "!", "?", "/", "\\", "=", "€", "$", "%", "{", "}", "[", "]",
            "@", "#", "&", "*", "<", ">", "~", "+", "-", "_", "(", ")",
            ",", ".", ":", ";", "'", "\"",
        )
        val actual = KeyboardLayouts.numbers.keys
            .flatMap { key -> listOf(key.center) + key.directions.values }
            .filter { it.type == KeyActionType.TEXT }
            .map(KeyAction::value)
            .toSet()

        assertTrue(actual.containsAll(expected))
    }

    private fun letterActions(layout: LayoutSpec): List<String> {
        return layout.keys
            .flatMap { key -> listOf(key.center) + key.directions.values }
            .filter(KeyAction::isLetter)
            .map(KeyAction::value)
    }
}
