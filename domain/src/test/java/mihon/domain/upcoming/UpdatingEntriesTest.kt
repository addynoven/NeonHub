package mihon.domain.upcoming

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_HAS_UNVIEWED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_OUTSIDE_RELEASE_PERIOD

class UpdatingEntriesTest {

    private fun candidate(
        id: Long,
        category: Long = 0L,
        alwaysUpdate: Boolean = true,
        unviewed: Long = 0L,
        nextUpdate: Long = 200L,
    ) = UpdatingCandidate(
        entryId = id,
        categoryId = category,
        alwaysUpdate = alwaysUpdate,
        completed = false,
        unviewedCount = unviewed,
        totalCount = 10L,
        started = true,
        nextUpdate = nextUpdate,
    )

    @Test
    fun `restrictions drop entries the update would skip`() {
        val ids = updatingEntryIds(
            candidates = listOf(
                candidate(1),
                candidate(2, alwaysUpdate = false),
                candidate(3, unviewed = 1),
                candidate(4, nextUpdate = 50),
            ),
            includedCategories = emptySet(),
            excludedCategories = emptySet(),
            restrictions = setOf(ENTRY_HAS_UNVIEWED, ENTRY_OUTSIDE_RELEASE_PERIOD),
            todayStart = 100L,
        )

        assertEquals(setOf(1L), ids)
    }

    @Test
    fun `an excluded category wins over an included one`() {
        val ids = updatingEntryIds(
            candidates = listOf(
                candidate(1, category = 1),
                candidate(2, category = 1),
                candidate(2, category = 2),
                candidate(3, category = 3),
            ),
            includedCategories = setOf(1L),
            excludedCategories = setOf(2L),
            restrictions = emptySet(),
            todayStart = 100L,
        )

        assertEquals(setOf(1L), ids)
    }
}
