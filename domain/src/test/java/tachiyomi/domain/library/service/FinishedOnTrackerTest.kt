package tachiyomi.domain.library.service

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_TRACKER_COMPLETED

class FinishedOnTrackerTest {

    private val on = setOf(ENTRY_TRACKER_COMPLETED)

    @Test
    fun `completed and everything seen is skipped`() {
        assertTrue(isFinishedOnTracker(on, completedOnTracker = true, unviewedCount = 0, totalCount = 12))
    }

    @Test
    fun `completed with something unseen is checked`() {
        assertFalse(isFinishedOnTracker(on, completedOnTracker = true, unviewedCount = 1, totalCount = 12))
    }

    @Test
    fun `an entry with nothing in it is not all seen`() {
        assertFalse(isFinishedOnTracker(on, completedOnTracker = true, unviewedCount = 0, totalCount = 0))
    }

    @Test
    fun `without a tracker saying completed, or with the rule off, it is checked`() {
        assertFalse(isFinishedOnTracker(on, completedOnTracker = false, unviewedCount = 0, totalCount = 12))
        assertFalse(isFinishedOnTracker(emptySet(), completedOnTracker = true, unviewedCount = 0, totalCount = 12))
    }
}
