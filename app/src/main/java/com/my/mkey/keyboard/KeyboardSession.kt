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

    fun startInput(inputType: Int) {
        caseMode = CaseMode.LOWER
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
        caseMode = when (caseMode) {
            CaseMode.LOWER -> CaseMode.SHIFT_ONCE
            CaseMode.SHIFT_ONCE -> CaseMode.CAPS_LOCK
            CaseMode.CAPS_LOCK -> CaseMode.CAPS_LOCK
        }
    }

    fun lowercase() {
        caseMode = CaseMode.LOWER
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
        }
        return output
    }

    private fun localeForLanguage(): Locale = when (language) {
        KeyboardLanguage.EN -> Locale.ENGLISH
        KeyboardLanguage.RU -> Locale.forLanguageTag("ru")
    }
}
