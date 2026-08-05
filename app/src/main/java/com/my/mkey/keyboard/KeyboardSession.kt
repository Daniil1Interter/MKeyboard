package com.my.mkey.keyboard

import android.text.InputType
import java.util.Locale

class KeyboardSession(initialLanguage: KeyboardLanguage) {
    var language: KeyboardLanguage = initialLanguage
        private set

    var layer: KeyboardLayer = KeyboardLayer.LETTERS
        private set

    var caseMode: CaseMode = CaseMode.LOWER
        private set

    private var automaticShift = false

    fun startInput(inputType: Int) {
        caseMode = CaseMode.LOWER
        automaticShift = false
        layer = when (inputType and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_NUMBER,
            InputType.TYPE_CLASS_PHONE,
            InputType.TYPE_CLASS_DATETIME,
            -> KeyboardLayer.NUMBERS

            else -> KeyboardLayer.LETTERS
        }
    }

    fun toggleLanguage(): KeyboardLanguage {
        language = if (language == KeyboardLanguage.EN) KeyboardLanguage.RU else KeyboardLanguage.EN
        return language
    }

    fun toggleLayer() {
        layer = if (layer == KeyboardLayer.LETTERS) KeyboardLayer.NUMBERS else KeyboardLayer.LETTERS
    }

    fun shiftUp() {
        automaticShift = false
        caseMode = when (caseMode) {
            CaseMode.LOWER -> CaseMode.SHIFT_ONCE
            CaseMode.SHIFT_ONCE -> CaseMode.CAPS_LOCK
            CaseMode.CAPS_LOCK -> CaseMode.CAPS_LOCK
        }
    }

    fun lowercase() {
        caseMode = CaseMode.LOWER
        automaticShift = false
    }

    fun syncAutomaticShift(textBeforeCursor: CharSequence?): Boolean {
        if (textBeforeCursor == null) return false

        val isSentenceBoundary = textBeforeCursor.let { text ->
            text.length >= 2 &&
                text[text.length - 1] == ' ' &&
                text[text.length - 2] in ".!?"
        }

        return updateAutomaticShift(isSentenceBoundary)
    }

    fun syncAutomaticShiftAfterSpace(textBeforeSpace: CharSequence?): Boolean {
        if (textBeforeSpace == null) return false
        val characterBeforeSpace = textBeforeSpace.lastOrNull()
        return updateAutomaticShift(characterBeforeSpace != null && characterBeforeSpace in ".!?")
    }

    private fun updateAutomaticShift(isSentenceBoundary: Boolean): Boolean {
        val previousCaseMode = caseMode

        if (isSentenceBoundary) {
            if (caseMode == CaseMode.LOWER) {
                caseMode = CaseMode.SHIFT_ONCE
                automaticShift = true
            }
        } else if (automaticShift) {
            caseMode = CaseMode.LOWER
            automaticShift = false
        }

        return caseMode != previousCaseMode
    }

    fun transformAndConsume(action: KeyAction): String {
        require(action.type == KeyActionType.TEXT)
        val output = if (action.isLetter && caseMode != CaseMode.LOWER) {
            action.value.uppercase(localeForLanguage())
        } else {
            action.value
        }
        if (action.isLetter && caseMode == CaseMode.SHIFT_ONCE) {
            caseMode = CaseMode.LOWER
            automaticShift = false
        }
        return output
    }

    private fun localeForLanguage(): Locale = when (language) {
        KeyboardLanguage.EN -> Locale.ENGLISH
        KeyboardLanguage.RU -> Locale.forLanguageTag("ru")
    }
}
