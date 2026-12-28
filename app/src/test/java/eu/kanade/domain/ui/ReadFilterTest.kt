package eu.kanade.domain.ui

import eu.kanade.domain.ui.model.ContentVisibility
import eu.kanade.domain.ui.model.ReadSubTab
import eu.kanade.domain.ui.model.filterRead
import eu.kanade.domain.ui.model.readFilter
import eu.kanade.tachiyomi.source.novel.LnReaderNovelSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ReadFilterTest {

    private val manga = 1234L
    private val novel = LnReaderNovelSource.sourceIdFor("plugin")
    private val entries = listOf(manga, novel)

    @Test
    fun `the choice keeps its own kind`() {
        assertEquals(entries, entries.filterRead(ReadSubTab.ALL) { it })
        assertEquals(listOf(manga), entries.filterRead(ReadSubTab.MANGA) { it })
        assertEquals(listOf(novel), entries.filterRead(ReadSubTab.NOVELS) { it })
    }

    @Test
    fun `the stored choice applies while both kinds are on`() {
        ReadSubTab.entries.forEach { assertEquals(it, ContentVisibility().readFilter(it)) }
    }

    @Test
    fun `with one kind on, only that kind shows whatever was stored`() {
        ReadSubTab.entries.forEach {
            assertEquals(ReadSubTab.MANGA, ContentVisibility(novels = false).readFilter(it))
            assertEquals(ReadSubTab.NOVELS, ContentVisibility(manga = false).readFilter(it))
        }
    }
}
