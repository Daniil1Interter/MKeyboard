package com.my.mkey.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardSessionTest {
    @Test
    fun firstUpGestureEnablesOneShotShiftAndSecondEnablesCapsLock() {
        val session = KeyboardSession(KeyboardLanguage.EN)

        session.shiftUp()
        assertEquals(CaseMode.SHIFT_ONCE, session.caseMode)

        session.shiftUp()
        assertEquals(CaseMode.CAPS_LOCK, session.caseMode)
    }

    @Test
    fun oneShotShiftIsConsumedOnlyByLetter() {
        val session = KeyboardSession(KeyboardLanguage.EN)
        session.shiftUp()

        assertEquals(".", session.transformAndConsume(KeyAction.text(".")))
        assertEquals(CaseMode.SHIFT_ONCE, session.caseMode)
        assertEquals("A", session.transformAndConsume(KeyAction.text("a")))
        assertEquals(CaseMode.LOWER, session.caseMode)
    }

    @Test
    fun downGestureAlwaysReturnsToLowercase() {
        val session = KeyboardSession(KeyboardLanguage.RU)
        session.shiftUp()
        session.shiftUp()
        session.lowercase()

        assertEquals(CaseMode.LOWER, session.caseMode)
    }

    @Test
    fun sentenceEndingAndSpaceBeforeCursorEnableOneShotShift() {
        listOf("Text. ", "Wow! ", "Really? ").forEach { textBeforeCursor ->
            val session = KeyboardSession(KeyboardLanguage.EN)

            session.syncAutomaticShift(textBeforeCursor)

            assertEquals(CaseMode.SHIFT_ONCE, session.caseMode)
            assertEquals("A", session.transformAndConsume(KeyAction.text("a")))
            assertEquals(CaseMode.LOWER, session.caseMode)
        }
    }

    @Test
    fun spaceUsesTextCapturedBeforeItWasCommitted() {
        listOf("Text.", "Wow!", "Really?").forEach { textBeforeSpace ->
            val session = KeyboardSession(KeyboardLanguage.EN)

            session.syncAutomaticShiftAfterSpace(textBeforeSpace)

            assertEquals(CaseMode.SHIFT_ONCE, session.caseMode)
        }
    }

    @Test
    fun unavailableEditorTextDoesNotClearAutomaticShift() {
        val session = KeyboardSession(KeyboardLanguage.EN)
        session.syncAutomaticShift("Text. ")

        session.syncAutomaticShift(null)

        assertEquals(CaseMode.SHIFT_ONCE, session.caseMode)
    }

    @Test
    fun automaticShiftIsRemovedWhenCursorLeavesSentenceBoundary() {
        val session = KeyboardSession(KeyboardLanguage.EN)
        session.syncAutomaticShift("Text. ")

        session.syncAutomaticShift("Text")

        assertEquals(CaseMode.LOWER, session.caseMode)
    }

    @Test
    fun automaticDetectionDoesNotPromoteManualShiftToCapsLock() {
        val session = KeyboardSession(KeyboardLanguage.EN)
        session.shiftUp()

        session.syncAutomaticShift("Text. ")
        session.syncAutomaticShift("Text")

        assertEquals(CaseMode.SHIFT_ONCE, session.caseMode)
    }

    @Test
    fun automaticDetectionDoesNotOverrideCapsLock() {
        val session = KeyboardSession(KeyboardLanguage.EN)
        session.shiftUp()
        session.shiftUp()

        session.syncAutomaticShift("Text. ")
        session.syncAutomaticShift("Text")

        assertEquals(CaseMode.CAPS_LOCK, session.caseMode)
    }

    @Test
    fun languageLoopTogglesBothWays() {
        val session = KeyboardSession(KeyboardLanguage.RU)

        assertEquals(KeyboardLanguage.EN, session.toggleLanguage())
        assertEquals(KeyboardLanguage.RU, session.toggleLanguage())
    }
}
