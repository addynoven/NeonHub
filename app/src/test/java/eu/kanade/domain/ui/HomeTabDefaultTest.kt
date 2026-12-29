package eu.kanade.domain.ui

import neonhub.screentest.FakePreferenceStore
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HomeTabDefaultTest {

    @Test
    fun `home is on until someone switches it off`() {
        val store = FakePreferenceStore()
        assertTrue(UiPreferences(store).showHomeTab.get())

        UiPreferences(store).showHomeTab.set(false)
        assertFalse(UiPreferences(store).showHomeTab.get())
    }
}
