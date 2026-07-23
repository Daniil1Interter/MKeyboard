package com.my.mkey.keyboard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageLoopTrackerTest {
    @Test
    fun completeLoopSwitchesOnlyWhenReleasedBackOnStart() {
        val tracker = LanguageLoopTracker()

        tracker.update(isInsideCenter = true, isInsideStart = false)
        tracker.update(isInsideCenter = false, isInsideStart = true)

        assertTrue(tracker.isComplete(releasedInsideStart = true))
        assertFalse(tracker.isComplete(releasedInsideStart = false))
    }

    @Test
    fun returningWithoutVisitingCenterIsNotComplete() {
        val tracker = LanguageLoopTracker()

        tracker.update(isInsideCenter = false, isInsideStart = true)

        assertFalse(tracker.isComplete(releasedInsideStart = true))
    }

    @Test
    fun resetCancelsPreviouslyCompletedLoop() {
        val tracker = LanguageLoopTracker()
        tracker.update(isInsideCenter = true, isInsideStart = false)
        tracker.update(isInsideCenter = false, isInsideStart = true)

        tracker.reset()

        assertFalse(tracker.isComplete(releasedInsideStart = true))
    }
}
