package mihon.core.migration.migrations

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.AndroidPreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.updates.model.UpdatesQuickFilter
import tachiyomi.domain.updates.service.UpdatesPreferences

class UpdatesQuickFilterAdoptionTest {

    private val preferences = UpdatesPreferences(AndroidPreferenceStore(MapSharedPreferences(mutableMapOf())))

    @Test
    fun `a stored chip moves into the shared filters`() {
        preferences.animeQuickFilter.set(UpdatesQuickFilter.STARTED)

        preferences.adoptStoredQuickFilters()

        assertEquals(TriState.ENABLED_IS, preferences.animeFilterStarted.get())
        assertEquals(TriState.DISABLED, preferences.filterStarted.get())
        assertFalse(preferences.animeQuickFilter.isSet())
    }

    @Test
    fun `without a stored chip the sheet's filters are left alone`() {
        preferences.filterDownloaded.set(TriState.ENABLED_NOT)

        preferences.adoptStoredQuickFilters()

        assertEquals(TriState.ENABLED_NOT, preferences.filterDownloaded.get())
    }
}
