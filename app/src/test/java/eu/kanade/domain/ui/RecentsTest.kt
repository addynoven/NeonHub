package eu.kanade.domain.ui

import eu.kanade.domain.ui.model.ContentVisibility
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.RecentsMedium
import eu.kanade.domain.ui.model.RecentsPage
import eu.kanade.domain.ui.model.RecentsRequest
import eu.kanade.domain.ui.model.RecentsSection
import eu.kanade.domain.ui.model.barTabs
import eu.kanade.domain.ui.model.movedToMore
import eu.kanade.domain.ui.model.recentsPage
import eu.kanade.domain.ui.model.recentsPages
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference

class RecentsTest {

    @Test
    fun `updates and history are combined unless the user chose`() {
        assertTrue(UiPreferences(InMemoryPreferenceStore()).combinedRecentsTab.get())
    }

    @Test
    fun `a choice made with the old power user switch is kept`() {
        listOf(true, false).forEach { chosen ->
            val store = InMemoryPreferenceStore(
                sequenceOf(InMemoryPreference("power_combined_recents_tab", chosen, false)),
            )
            assertEquals(chosen, UiPreferences(store).combinedRecentsTab.get())
        }
    }

    @Test
    fun `every content type gives four tabs`() {
        assertEquals(RecentsPage.entries, recentsPages(ContentVisibility()))
    }

    @Test
    fun `a hidden content type removes its tabs`() {
        assertEquals(
            listOf(RecentsPage.UPDATES_READ, RecentsPage.HISTORY_READ),
            recentsPages(ContentVisibility(anime = false)),
        )
        assertEquals(
            listOf(RecentsPage.UPDATES_WATCH, RecentsPage.HISTORY_WATCH),
            recentsPages(ContentVisibility(manga = false, novels = false)),
        )
    }

    @Test
    fun `manga or novels alone keep the read tabs`() {
        assertEquals(RecentsPage.entries, recentsPages(ContentVisibility(manga = false)))
        assertEquals(RecentsPage.entries, recentsPages(ContentVisibility(novels = false)))
    }

    @Test
    fun `live TV alone keeps all four`() {
        val visibility = ContentVisibility(manga = false, novels = false, anime = false, live = true)
        assertEquals(RecentsPage.entries, recentsPages(visibility))
    }

    @Test
    fun `a request picks its section and otherwise keeps the last medium`() {
        val pages = RecentsPage.entries
        assertEquals(
            RecentsPage.HISTORY_READ,
            recentsPage(pages, RecentsPage.UPDATES_READ, RecentsRequest(RecentsSection.HISTORY)),
        )
        assertEquals(
            RecentsPage.UPDATES_WATCH,
            recentsPage(pages, RecentsPage.HISTORY_READ, RecentsRequest(RecentsSection.UPDATES, RecentsMedium.WATCH)),
        )
        assertEquals(RecentsPage.HISTORY_WATCH, recentsPage(pages, RecentsPage.HISTORY_WATCH))
    }

    @Test
    fun `a page whose content type is hidden falls back within its section`() {
        val watchOnly = recentsPages(ContentVisibility(manga = false, novels = false))
        assertEquals(RecentsPage.HISTORY_WATCH, recentsPage(watchOnly, RecentsPage.HISTORY_READ))
    }

    @Test
    fun `combined, the bar has one recents tab third and no history`() {
        listOf(NavStyle.MOVE_HISTORY_TO_MORE, NavStyle.MOVE_UPDATES_TO_MORE).forEach { style ->
            val bar = style.barTabs(combined = true).filterNot { it == TopLevelRoute.Home }
            assertEquals(TopLevelRoute.Updates, bar[2])
            assertFalse(TopLevelRoute.History in bar)
            assertNull(style.movedToMore(combined = true))
        }
    }

    @Test
    fun `combined, other tabs can still move to More`() {
        val bar = NavStyle.MOVE_BROWSE_TO_MORE.barTabs(combined = true)
        assertFalse(TopLevelRoute.Browse in bar)
        assertTrue(TopLevelRoute.Updates in bar)
        assertEquals(TopLevelRoute.Browse, NavStyle.MOVE_BROWSE_TO_MORE.movedToMore(combined = true))
    }

    @Test
    fun `split, the bar styles are unchanged`() {
        NavStyle.entries.forEach {
            assertEquals(it.tabs, it.barTabs(combined = false))
            assertEquals(it.moreTab, it.movedToMore(combined = false))
        }
    }
}
