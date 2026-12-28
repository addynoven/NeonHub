package eu.kanade.tachiyomi.data.library

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ProgressBannerTogglesTest {

    @Test
    fun `switching a banner off hides only its own jobs`() {
        val state = LibraryJobState(syncing = true, restore = RestoreProgress(isSync = false))

        assertEquals(state.copy(restore = null), state.hiding(restoring = true, syncing = false))
        assertEquals(state.copy(syncing = false), state.hiding(restoring = false, syncing = true))
        assertNull(
            state.copy(restore = RestoreProgress(isSync = true)).hiding(restoring = false, syncing = true).restore,
        )
    }
}
