package eu.kanade.domain.ui

import eu.kanade.domain.ui.model.ContentKind
import eu.kanade.domain.ui.model.ContentVisibility
import eu.kanade.domain.ui.model.ReadSubTab
import eu.kanade.domain.ui.model.WatchSubTab
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference
import tachiyomi.core.common.preference.InMemoryPreferenceStore

class ContentVisibilityTest {

    @Test
    fun `missing keys behave like the app did before modes existed`() {
        val prefs = ModePreferences(InMemoryPreferenceStore())
        assertEquals(ContentVisibility(), prefs.visibility())
        assertTrue(prefs.visibility().live)
        assertEquals(listOf(WatchSubTab.VIDEOS, WatchSubTab.LIVE), prefs.visibility().watchSubTabs)
        assertEquals(
            listOf(ReadSubTab.ALL, ReadSubTab.MANGA, ReadSubTab.NOVELS),
            prefs.visibility().readSubTabs,
        )
    }

    @Test
    fun `visibility round trips through preferences`() {
        val prefs = ModePreferences(InMemoryPreferenceStore())
        val chosen = ContentVisibility(manga = true, novels = false, anime = true, live = false)
        prefs.setVisibility(chosen)
        assertEquals(chosen, prefs.visibility())
        assertFalse(prefs.showLive.get())
    }

    @Test
    fun `a stored simple mode from before is ignored`() {
        val store = InMemoryPreferenceStore(
            sequenceOf(
                InMemoryPreference("app_mode", "SIMPLE", "ADVANCED"),
                InMemoryPreference("show_content_novels", false, true),
            ),
        )
        val prefs = ModePreferences(store)
        // Everything stored still applies, and Live TV is no longer masked
        assertEquals(ContentVisibility(novels = false), prefs.visibility())
    }

    @Test
    fun `library tabs follow the ticked types`() {
        val onlyLive = ContentVisibility(manga = false, novels = false, anime = false, live = true)
        assertTrue(onlyLive.showWatchLibraryTab)
        assertFalse(onlyLive.showReadLibraryTab)
        assertEquals(listOf(WatchSubTab.LIVE), onlyLive.watchSubTabs)

        val novelsOnly = ContentVisibility(manga = false, novels = true, anime = false, live = false)
        assertFalse(novelsOnly.showWatchLibraryTab)
        assertEquals(listOf(ReadSubTab.NOVELS), novelsOnly.readSubTabs)

        val mangaOnly = ContentVisibility(manga = true, novels = false, anime = true, live = false)
        assertEquals(listOf(ReadSubTab.MANGA), mangaOnly.readSubTabs)
    }

    @Test
    fun `browse chips follow the ticked types`() {
        val v = ContentVisibility(manga = true, novels = false, anime = false, live = true)
        assertFalse(v.browseWatch)
        assertTrue(v.browseRead)
        assertFalse(v.browseNovels)
    }

    @Test
    fun `the last visible type cannot be hidden`() {
        val single = ContentVisibility(manga = true, novels = false, anime = false, live = false)
        assertFalse(single.canHide(ContentKind.MANGA))
        assertEquals(single, single.toggled(ContentKind.MANGA, false))
        assertTrue(single.canHide(ContentKind.ANIME)) // already hidden, nothing to lose
        assertEquals(single.copy(anime = true), single.toggled(ContentKind.ANIME, true))
        assertTrue(ContentVisibility().canHide(ContentKind.LIVE))
    }

    @Test
    fun `toggling one type leaves the others alone`() {
        val v = ContentVisibility().toggled(ContentKind.LIVE, false)
        assertEquals(ContentVisibility(live = false), v)
    }
}
