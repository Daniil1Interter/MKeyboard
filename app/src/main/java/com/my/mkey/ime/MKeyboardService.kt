package com.my.mkey.ime

import android.content.ClipData
import android.content.ClipboardManager
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import com.my.mkey.keyboard.KeyAction
import com.my.mkey.keyboard.KeyActionType
import com.my.mkey.keyboard.KeyboardSession

class MKeyboardService : InputMethodService(), MKeyboardView.Listener {
    private lateinit var preferences: KeyboardPreferences
    private lateinit var session: KeyboardSession
    private var keyboardView: MKeyboardView? = null
    private var imeSwitcherVisible = false

    override fun onCreate() {
        super.onCreate()
        preferences = KeyboardPreferences(this)
        session = KeyboardSession(preferences.language)
    }

    override fun onCreateInputView(): View {
        return MKeyboardView(this).also {
            it.listener = this
            keyboardView = it
            it.setImeSwitcherVisible(imeSwitcherVisible)
            pushStateToView()
        }
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        session.startInput(attribute?.inputType ?: InputType.TYPE_CLASS_TEXT)
        pushStateToView()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        keyboardView?.reloadPreferences()
        keyboardView?.updateEditorAction(editorActionLabel(info))
        syncAutomaticShift()
        pushStateToView()
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(
            oldSelStart,
            oldSelEnd,
            newSelStart,
            newSelEnd,
            candidatesStart,
            candidatesEnd,
        )
        if (syncAutomaticShift()) {
            pushStateToView()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        keyboardView?.cancelActiveInput()
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowHidden() {
        keyboardView?.cancelActiveInput()
        super.onWindowHidden()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCustomImeSwitcherButtonRequestedVisible(visible: Boolean) {
        imeSwitcherVisible = visible
        keyboardView?.setImeSwitcherVisible(visible)
    }

    override fun onKeyAction(action: KeyAction) {
        when (action.type) {
            KeyActionType.TEXT -> {
                val text = session.transformAndConsume(action)
                currentInputConnection?.commitText(text, 1)
                syncAutomaticShift()
            }
            KeyActionType.SHIFT_UP -> session.shiftUp()
            KeyActionType.LOWERCASE -> session.lowercase()
        }
        feedback()
        pushStateToView()
    }

    override fun onToggleLayer() {
        session.toggleLayer()
        feedback()
        pushStateToView()
    }

    override fun onLanguageLoop() {
        preferences.language = session.toggleLanguage()
        feedback()
        pushStateToView()
    }

    override fun onPaste() {
        val clipboard = getSystemService(ClipboardManager::class.java)
        val clip = clipboard.primaryClip ?: return
        if (clip.itemCount == 0) return
        val text = clip.getItemAt(0).coerceToText(this)
        if (text.isNullOrEmpty()) return
        currentInputConnection?.commitText(text, 1) ?: return
        feedback()
    }

    override fun onCopy() {
        val selectedText = currentInputConnection?.getSelectedText(0)
        if (selectedText.isNullOrEmpty()) return
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("Selected text", selectedText))
        feedback()
    }

    override fun onBackspace() {
        val inputConnection = currentInputConnection ?: return
        val selectedText = inputConnection.getSelectedText(0)
        if (!selectedText.isNullOrEmpty()) {
            inputConnection.commitText("", 1)
        } else if (!inputConnection.deleteSurroundingTextInCodePoints(1, 0)) {
            inputConnection.deleteSurroundingText(1, 0)
        }
        syncAutomaticShift()
        feedback()
        pushStateToView()
    }

    override fun onEnter() {
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val noEnterAction = info?.imeOptions?.and(EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            currentInputConnection?.performEditorAction(action)
        } else {
            currentInputConnection?.commitText("\n", 1)
        }
        syncAutomaticShift()
        feedback()
        pushStateToView()
    }

    override fun onSpace() {
        val inputConnection = currentInputConnection ?: return
        val textBeforeSpace = inputConnection.getTextBeforeCursor(1, 0)
        if (!inputConnection.commitText(" ", 1)) return
        session.syncAutomaticShiftAfterSpace(textBeforeSpace)
        feedback()
        pushStateToView()
    }

    override fun onShowImePicker() {
        getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    }

    private fun pushStateToView() {
        keyboardView?.updateState(session.language, session.layer, session.caseMode)
    }

    private fun syncAutomaticShift(): Boolean {
        val textBeforeCursor = currentInputConnection?.getTextBeforeCursor(2, 0)
        return session.syncAutomaticShift(textBeforeCursor)
    }

    private fun feedback() {
        if (preferences.hapticEnabled) {
            keyboardView?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (preferences.soundEnabled) {
            getSystemService(AudioManager::class.java).playSoundEffect(AudioManager.FX_KEY_CLICK, 0.35f)
        }
    }

    private fun editorActionLabel(info: EditorInfo?): String {
        return when (info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)) {
            EditorInfo.IME_ACTION_DONE -> "✓"
            EditorInfo.IME_ACTION_GO -> "→"
            EditorInfo.IME_ACTION_NEXT -> "⇥"
            EditorInfo.IME_ACTION_SEARCH -> "⌕"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_PREVIOUS -> "⇤"
            else -> "↵"
        }
    }
}
