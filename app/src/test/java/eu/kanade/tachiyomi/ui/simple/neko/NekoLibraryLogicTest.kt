package eu.kanade.tachiyomi.ui.simple.neko

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.library.manga.model.MangaLibrarySort

class NekoLibraryLogicTest {

    private fun manga(id: Long, title: String = "m$id", unread: Long = 0, read: Long = 0, lastRead: Long = 0, added: Long = 0) =
        NekoLibraryRow(
            kind = NekoLibraryType.MANGA, id = id, title = title,
            mangaCover = MangaCover(id, 1L, true, "url$id", 0L), animeCover = null,
            unread = unread, read = read, total = unread + read, completed = false, hasBookmarks = false,
            categoryName = "", downloads = 0, lastRead = lastRead, dateAdded = added,
        )

    private fun anime(id: Long, title: String = "a$id") =
        NekoLibraryRow(
            kind = NekoLibraryType.ANIME, id = id, title = title,
            mangaCover = null, animeCover = AnimeCover(id, 1L, true, "url$id", 0L),
            unread = 0, read = 0, total = 0, completed = false, hasBookmarks = false,
            categoryName = "", downloads = 0,
        )

    @Test
    fun `several entries with different ids all show`() {
        val rows = listOf(manga(1), manga(2), manga(3), anime(4))
        assertEquals(4, rows.distinctEntries().size)
    }

    @Test
    fun `a manga and an anime sharing an id both show`() {
        val rows = listOf(manga(7), anime(7))
        assertEquals(2, rows.distinctEntries().size)
        assertEquals(2, rows.map { it.gridKey }.toSet().size)
    }

    @Test
    fun `one entry in several categories shows once`() {
        val rows = listOf(manga(1), manga(1).copy(categoryName = "Reading"))
        assertEquals(1, rows.distinctEntries().size)
    }

    @Test
    fun `sort by last read puts the newest first when descending`() {
        val rows = listOf(manga(1, lastRead = 10), manga(2, lastRead = 30), manga(3, lastRead = 20))
        val sorted = rows.sortedForLibrary(MangaLibrarySort(MangaLibrarySort.Type.LastRead, MangaLibrarySort.Direction.Descending), 0)
        assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
    }

    @Test
    fun `sort alphabetical, unread count and date added`() {
        val rows = listOf(manga(1, "b", unread = 5, added = 3), manga(2, "A", unread = 9, added = 1), manga(3, "c", unread = 1, added = 2))
        val asc = MangaLibrarySort.Direction.Ascending
        assertEquals(listOf(2L, 1L, 3L), rows.sortedForLibrary(MangaLibrarySort(MangaLibrarySort.Type.Alphabetical, asc), 0).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), rows.sortedForLibrary(MangaLibrarySort(MangaLibrarySort.Type.UnreadCount, asc), 0).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), rows.sortedForLibrary(MangaLibrarySort(MangaLibrarySort.Type.DateAdded, asc), 0).map { it.id })
    }

    @Test
    fun `sheet filters narrow the list`() {
        val rows = listOf(manga(1, unread = 3, read = 0), manga(2, unread = 0, read = 4), manga(3, unread = 2, read = 2))
        val unread = NekoSheetFilters(unread = TriState.ENABLED_IS)
        assertEquals(listOf(1L, 3L), rows.filter(unread::matches).map { it.id })
        val started = NekoSheetFilters(started = TriState.ENABLED_IS)
        assertEquals(listOf(2L, 3L), rows.filter(started::matches).map { it.id })
        val notUnread = NekoSheetFilters(unread = TriState.ENABLED_NOT)
        assertEquals(listOf(2L), rows.filter(notUnread::matches).map { it.id })
        assertEquals(3, rows.filter(NekoSheetFilters()::matches).size)
    }

    @Test
    fun `a single group has no heading and a blank one is called Library`() {
        assertNull(groupHeading("", 1, "Library"))
        assertNull(groupHeading("Reading", 1, "Library"))
        assertEquals("Library", groupHeading("", 2, "Library"))
        assertEquals("Reading", groupHeading("Reading", 2, "Library"))
    }
}
