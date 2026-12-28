package tachiyomi.domain.updates.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState

class UpdatesStateFiltersTest {

    @Test
    fun `no filter lets everything through`() {
        val filters = UpdatesStateFilters()

        assertTrue(filters.matches(seen = true, hasProgress = true, isDownloaded = false))
        assertEquals(0, filters.activeCount)
    }

    @Test
    fun `any chip or sheet filter counts as filtering`() {
        assertFalse(UpdatesStateFilters().isFiltering(moreFilters = 0))
        assertTrue(UpdatesStateFilters().isFiltering(moreFilters = 1))
        assertTrue(UpdatesStateFilters(unread = TriState.ENABLED_NOT).isFiltering(moreFilters = 0))
    }

    @Test
    fun `filters combine`() {
        val filters = UpdatesStateFilters(downloaded = TriState.ENABLED_IS, unread = TriState.ENABLED_IS)

        assertTrue(filters.matches(seen = false, hasProgress = false, isDownloaded = true))
        assertFalse(filters.matches(seen = true, hasProgress = false, isDownloaded = true))
        assertFalse(filters.matches(seen = false, hasProgress = false, isDownloaded = false))
        assertEquals(2, filters.activeCount)
    }

    @Test
    fun `a chip shows the same filters as the sheet`() {
        val filters = UpdatesStateFilters(downloaded = TriState.ENABLED_NOT, unread = TriState.ENABLED_IS)

        assertEquals(TriState.DISABLED, filters.chipState(UpdatesQuickFilter.ALL))
        assertEquals(TriState.ENABLED_IS, filters.chipState(UpdatesQuickFilter.UNSEEN))
        assertEquals(TriState.DISABLED, filters.chipState(UpdatesQuickFilter.STARTED))
        assertEquals(TriState.ENABLED_NOT, filters.chipState(UpdatesQuickFilter.DOWNLOADED))
    }

    @Test
    fun `tapping a chip leaves only that filter on`() {
        UpdatesQuickFilter.entries.forEach { chip ->
            val filters = UpdatesStateFilters.of(chip)

            assertEquals(TriState.ENABLED_IS, filters.chipState(chip))
            assertEquals(if (chip == UpdatesQuickFilter.ALL) 0 else 1, filters.activeCount)
        }
    }

    @Test
    fun `a finished item is neither started nor not started`() {
        val started = UpdatesStateFilters(started = TriState.ENABLED_IS)
        val notStarted = UpdatesStateFilters(started = TriState.ENABLED_NOT)

        assertTrue(started.matches(seen = false, hasProgress = true, isDownloaded = false))
        assertTrue(notStarted.matches(seen = false, hasProgress = false, isDownloaded = false))
        assertFalse(started.matches(seen = true, hasProgress = true, isDownloaded = false))
        assertFalse(notStarted.matches(seen = true, hasProgress = false, isDownloaded = false))
    }
}
