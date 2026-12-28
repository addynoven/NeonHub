package eu.kanade.domain.ui

import eu.kanade.domain.ui.model.ContentVisibility
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.RecentsChip
import eu.kanade.domain.ui.model.RecentsKind
import eu.kanade.domain.ui.model.RecentsMedium
import eu.kanade.domain.ui.model.barTabs
import eu.kanade.domain.ui.model.movedToMore
import eu.kanade.domain.ui.model.recentsChipFor
import eu.kanade.domain.ui.model.recentsChips
import eu.kanade.domain.ui.model.recentsKinds
import eu.kanade.domain.ui.model.recentsShown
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
    fun `every content type gets a chip, after All`() {
        assertEquals(RecentsChip.entries, recentsChips(recentsKinds(ContentVisibility())))
    }

    @Test
    fun `a hidden content type loses its chip and its entries`() {
        val kinds = recentsKinds(ContentVisibility(novels = false))
        assertEquals(listOf(RecentsChip.ALL, RecentsChip.ANIME, RecentsChip.MANGA), recentsChips(kinds))
        assertEquals(setOf(RecentsKind.ANIME, RecentsKind.MANGA), recentsShown(kinds, RecentsChip.ALL))
    }

    @Test
    fun `one content type has no chips`() {
        val kinds = recentsKinds(ContentVisibility(manga = false, novels = false))
        assertEquals(emptyList<RecentsChip>(), recentsChips(kinds))
        assertEquals(setOf(RecentsKind.ANIME), recentsShown(kinds, RecentsChip.ALL))
    }

    @Test
    fun `a stored chip of a hidden kind shows what is left`() {
        val kinds = recentsKinds(ContentVisibility(anime = false))
        assertEquals(setOf(RecentsKind.MANGA, RecentsKind.NOVEL), recentsShown(kinds, RecentsChip.ANIME))
    }

    @Test
    fun `live TV alone keeps every kind`() {
        val visibility = ContentVisibility(manga = false, novels = false, anime = false, live = true)
        assertEquals(RecentsKind.entries, recentsKinds(visibility))
    }

    @Test
    fun `a chip that would hide what was asked for gives way to All`() {
        assertEquals(RecentsChip.ALL, recentsChipFor(RecentsChip.MANGA, RecentsMedium.WATCH))
        assertEquals(RecentsChip.ALL, recentsChipFor(RecentsChip.ANIME, RecentsMedium.READ))
        assertEquals(RecentsChip.NOVELS, recentsChipFor(RecentsChip.NOVELS, RecentsMedium.READ))
        assertEquals(RecentsChip.ANIME, recentsChipFor(RecentsChip.ANIME, RecentsMedium.WATCH))
        assertEquals(RecentsChip.MANGA, recentsChipFor(RecentsChip.MANGA, null))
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
