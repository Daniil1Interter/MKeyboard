package com.my.mkey.keyboard

class LanguageLoopTracker {
    private var reachedCenter = false
    private var returnedToStart = false

    fun reset() {
        reachedCenter = false
        returnedToStart = false
    }

    fun update(isInsideCenter: Boolean, isInsideStart: Boolean) {
        if (!reachedCenter && isInsideCenter) {
            reachedCenter = true
        } else if (reachedCenter && isInsideStart) {
            returnedToStart = true
        }
    }

    fun isComplete(releasedInsideStart: Boolean): Boolean = returnedToStart && releasedInsideStart
}
